package com.humanfactor.emf.emodel.partitioning;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;
import java.util.TreeSet;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.upgrade.copier.MovePlan;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.eviction.DefaultEvictionManager;
import com.humanfactor.emf.partitioning.strategy.PartitioningStrategy;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The moves of an L2 pass, planned partition by partition at the step's source version and kept in the pass's
 * directory, and their application to the staged model through a Tessera {@link DefaultPartitionManager}: each
 * object is moved under its new parent in memory, and Tessera's save writes the partitions that changed, rewrites
 * the links to a moved object in the partitions its reverse-reference index names and in those the copy found
 * linking to it, which are held resident until the save, and keeps its catalog and indexes in step.
 */
final class TesseraMoves {

	/** The file, in a pass's directory, that holds its planned moves. */
	static final String PLAN = "moves.txt";

	/** The fewest partitions the moves hold resident: a move's own two, and room for the operation's. */
	static final int MIN_BUDGET = 4;

	/** One planned move: an object, by partition file and ID, and where it goes. */
	static final class Move {
		final String objectFile;
		final String objectId;
		/** Whether the target names the new parent ({@code false}) or an object whose container it is. */
		final boolean containerOf;
		final String targetFile;
		final String targetId;
		final String feature;

		Move(String objectFile, String objectId, boolean containerOf, String targetFile, String targetId,
				String feature) {
			this.objectFile = objectFile;
			this.objectId = objectId;
			this.containerOf = containerOf;
			this.targetFile = targetFile;
			this.targetId = targetId;
			this.feature = feature;
		}

		@Override
		public String toString() {
			return objectFile + "#" + objectId + " -> " + (containerOf ? "the container of " : "") + targetFile + "#"
					+ targetId + "." + feature;
		}
	}

	/** What a pass's plan phase found: the moves, the model's roots, and the containments that hold partitions. */
	static final class Schedule {
		final List<Move> moves = new ArrayList<Move>();
		/** The IDs of the partitions no other partition holds: the models' roots. */
		final Set<String> rootIds = new TreeSet<String>();
		/** The containments, as {@code Class.feature}, that hold a child partition somewhere in the model. */
		final Set<String> fragmenting = new TreeSet<String>();
		/**
		 * For each moved object that roots a partition, by ID, what holds it: its parent's partition file and ID, and
		 * the containment. Loaded alone, such an object does not know its container, which the move must leave.
		 */
		final Map<String, String[]> holders = new TreeMap<String, String[]>();
		/**
		 * The objects the moves take, by ID: each moved object and what it holds in its partition, with the IDs of the
		 * moved objects whose moves take it.
		 */
		final Map<String, Set<String>> moved = new TreeMap<String, Set<String>>();

		void moved(String id, String move) {
			moved.computeIfAbsent(id, k -> new TreeSet<String>()).add(move);
		}

		/** Orders the moves by the moved object's ID, as {@link MovePlan#getMoves()} orders them in a whole model. */
		void sort() {
			Collections.sort(moves, Comparator.comparing((Move m) -> m.objectId));
		}

		void write(Path file) throws IOException {
			List<String> lines = new ArrayList<String>();
			for (String root : rootIds) {
				lines.add("root\t" + root);
			}
			for (String feature : fragmenting) {
				lines.add("fragmenting\t" + feature);
			}
			for (Map.Entry<String, String[]> holder : holders.entrySet()) {
				lines.add("holder\t" + holder.getKey() + "\t" + String.join("\t", holder.getValue()));
			}
			for (Map.Entry<String, Set<String>> each : moved.entrySet()) {
				for (String move : each.getValue()) {
					lines.add("moved\t" + each.getKey() + "\t" + move);
				}
			}
			for (Move m : moves) {
				lines.add(String.join("\t", "move", m.objectFile, m.objectId, m.containerOf ? "containerOf" : "parent",
						m.targetFile, m.targetId, m.feature));
			}
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.write(temp, lines, StandardCharsets.UTF_8);
			Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		}

		static Schedule read(Path file) throws IOException {
			Schedule schedule = new Schedule();
			for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
				String[] f = line.split("\t", -1);
				if (f[0].equals("root") && f.length == 2) {
					schedule.rootIds.add(f[1]);
				} else if (f[0].equals("fragmenting") && f.length == 2) {
					schedule.fragmenting.add(f[1]);
				} else if (f[0].equals("holder") && f.length == 5) {
					schedule.holders.put(f[1], new String[] { f[2], f[3], f[4] });
				} else if (f[0].equals("moved") && f.length == 3) {
					schedule.moved(f[1], f[2]);
				} else if (f[0].equals("move") && f.length == 7) {
					schedule.moves.add(new Move(f[1], f[2], f[3].equals("containerOf"), f[4], f[5], f[6]));
				} else {
					throw new IOException("The plan " + file + " has a line it cannot read: " + line);
				}
			}
			return schedule;
		}
	}

	private TesseraMoves() {
	}

	/**
	 * Applies {@code schedule}'s moves to the model staged at {@code base}, at the step's target version, whose
	 * packages are {@code packages}, holding about {@code budget} partitions resident, and saves it with its
	 * sidecars. {@code referrers} names, for each move by the moved object's ID, the staged partitions that link into
	 * what it moves, each with an object of theirs that holds such a link: they are held resident until the moves are
	 * saved, so Tessera rewrites their links, which its reverse-reference index may not know of.
	 *
	 * @return how many objects moved: a move whose object is under its new parent already moves nothing
	 */
	static long apply(Path base, Collection<EPackage> packages, Schedule schedule,
			Map<String, Map<String, String>> referrers, int budget) throws IOException, ModelEvolutionException {
		URI baseUri = URI.createFileURI(base.toAbsolutePath().toString());
		DefaultPartitionManager manager = new DefaultPartitionManager(baseUri);
		for (EPackage ePackage : packages) {
			manager.resourceSet().getPackageRegistry().put(ePackage.getNsURI(), ePackage);
		}
		manager.setStrategy(strategy(packages, schedule.fragmenting));
		DefaultEvictionManager eviction = new DefaultEvictionManager();
		manager.installEviction(eviction);
		URI partitions = baseUri.appendSegment(PartitionedMigrationDriver.PARTITIONS);
		int resident = Math.max(MIN_BUDGET, budget);
		eviction.setResidentBudget(resident);
		long moved = 0;
		try {
			for (String rootId : schedule.rootIds) {
				manager.attachModel(rootId); // observe the edits below, so the save re-homes what they move
			}
			int next = 0;
			while (next < schedule.moves.size()) {
				// An operation keeps the partitions it changes resident until it closes; so that a move's own two
				// partitions always fit, it closes, and the model is saved, before what it changed fills the budget.
				// The partitions that link into what the moves take are held until the save, which rewrites them.
				Set<Resource> changed = Collections.newSetFromMap(new IdentityHashMap<Resource, Boolean>());
				Set<String> held = new TreeSet<String>();
				List<DefaultEvictionManager.Hold> holds = new ArrayList<DefaultEvictionManager.Hold>();
				try {
					try (DefaultEvictionManager.Operation operation = manager.operation()) {
						while (next < schedule.moves.size()) {
							Move move = schedule.moves.get(next);
							Map<String, String> linking = referrers.getOrDefault(move.objectId,
									Collections.<String, String>emptyMap());
							Set<String> more = new TreeSet<String>(linking.keySet());
							more.removeAll(held);
							boolean first = changed.isEmpty() && held.isEmpty();
							if (!first && changed.size() + held.size() + more.size() + 2 > resident - 1) {
								break; // the first move of an operation is taken whatever it needs
							}
							for (String file : more) {
								EObject referrer = resolve(manager, partitions, file, linking.get(file), move);
								holds.add(manager.hold(referrer));
								held.add(file);
							}
							moved += apply(manager, partitions, move, schedule.holders, changed);
							next++;
						}
					}
					manager.save();
				} finally {
					for (DefaultEvictionManager.Hold hold : holds) {
						hold.close();
					}
				}
			}
		} catch (RuntimeException e) {
			throw new IOException("Moving objects between the partitions in " + base + " through Tessera: " + e, e);
		}
		return moved;
	}

	private static int apply(DefaultPartitionManager manager, URI partitions, Move move, Map<String, String[]> holders,
			Set<Resource> changed) throws ModelEvolutionException {
		EObject object = resolve(manager, partitions, move.objectFile, move.objectId, move);
		// Unchanged until it moves, its partition could be evicted while the target's loads.
		try (DefaultEvictionManager.Hold hold = manager.hold(object)) {
			String[] holder = holders.get(move.objectId);
			if (holder != null && object.eContainer() == null) {
				connect(object, resolve(manager, partitions, holder[0], holder[1], move), holder[2], move);
			}
			EObject target = resolve(manager, partitions, move.targetFile, move.targetId, move);
			EObject parent = move.containerOf ? target.eContainer() : target;
			if (parent == null) {
				throw new ModelEvolutionException("Moving " + move + ": the " + target.eClass().getName() + " "
						+ move.targetId + " has no container to move it into");
			}
			Resource from = object.eResource();
			if (!MovePlan.place(object, parent, move.feature)) {
				return 0;
			}
			changed.add(from);
			changed.add(parent.eResource());
			return 1;
		}
	}

	/**
	 * Resolves {@code parent}'s link, in {@code feature}, to {@code root}, a partition's root loaded before its parent,
	 * so that it knows its container, and the move takes it out of there.
	 */
	@SuppressWarnings("unchecked")
	private static void connect(EObject root, EObject parent, String feature, Move move)
			throws ModelEvolutionException {
		EStructuralFeature containment = parent.eClass().getEStructuralFeature(feature);
		String id = MovePlan.idOf(root);
		Object value = containment == null ? null : parent.eGet(containment, false);
		if (value instanceof InternalEList) {
			List<EObject> held = ((InternalEList<EObject>) value).basicList();
			for (int i = 0; i < held.size(); i++) {
				if (held.get(i) == root || held.get(i).eIsProxy() && id.equals(MovePlan.idOf(held.get(i)))) {
					((List<EObject>) value).get(i); // resolves it, which sets the root's container
					break;
				}
			}
		} else if (value instanceof EObject) {
			parent.eGet(containment, true);
		}
		if (root.eContainer() != parent) {
			throw new ModelEvolutionException("Moving " + move + ": the " + parent.eClass().getName() + " that held it"
					+ " no longer does");
		}
	}

	private static EObject resolve(DefaultPartitionManager manager, URI partitions, String file, String id, Move move)
			throws ModelEvolutionException {
		// Where it was planned: if an earlier move took it elsewhere, Tessera's location index finds it there.
		EObject object = manager.resolve(partitions.appendSegment(file).appendFragment(id));
		if (object == null || object.eIsProxy()) {
			throw new ModelEvolutionException("Moving " + move + ": the object " + id + " is not in the model");
		}
		return object;
	}

	/**
	 * Tessera's strategy for the staged model: the containments the target version marks as fragmenting, and those
	 * the model was found to hold partitions in, so an object moved into one becomes a partition of its own.
	 */
	private static PartitioningStrategy strategy(Collection<EPackage> packages, Set<String> fragmenting) {
		PartitioningStrategy.Builder builder = PartitioningStrategy.newBuilder()
				.includeAnnotated(packages.toArray(new EPackage[0]));
		for (String name : fragmenting) {
			int dot = name.lastIndexOf('.');
			for (EPackage ePackage : packages) {
				EClassifier classifier = ePackage.getEClassifier(name.substring(0, dot));
				if (classifier instanceof EClass) {
					EStructuralFeature feature = ((EClass) classifier).getEStructuralFeature(name.substring(dot + 1));
					if (feature instanceof EReference && ((EReference) feature).isContainment()) {
						builder.fragmentOn((EReference) feature);
					}
				}
			}
		}
		return builder.build();
	}
}
