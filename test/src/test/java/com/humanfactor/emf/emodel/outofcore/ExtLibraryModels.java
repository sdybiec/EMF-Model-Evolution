package com.humanfactor.emf.emodel.outofcore;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;

import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.strategy.PartitioningStrategy;
import com.humanfactor.emf.partitioning.workload.ExtendedLibraryMetamodel;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator;

/** Generating ExtLibrary models with Tessera, and reading and checking them whole (test-sized models only). */
public final class ExtLibraryModels {

	private ExtLibraryModels() {
	}

	/** A generated, partitioned model. */
	public static final class Generated {
		public final String rootPartitionId;
		public final LibraryDataGenerator.Stats stats;
		Generated(String rootPartitionId, LibraryDataGenerator.Stats stats) {
			this.rootPartitionId = rootPartitionId;
			this.stats = stats;
		}
	}

	/**
	 * Generates an ExtLibrary 1.0.0 model with Tessera's workload generator ({@code scale} branches, about 90
	 * objects each) and partitions it under {@code base}, one partition per branch.
	 */
	public static Generated generate(Path base, long seed, int scale) throws IOException {
		Files.createDirectories(base);
		// Tessera's metamodel reads /extlibrary.ecore from the classpath: the test classpath's copy, Cambium's 1.0.0.
		ExtendedLibraryMetamodel mm = new ExtendedLibraryMetamodel();
		if (!ExtLibraryEvolution.V1_0_0.equals(mm.pkg.getNsURI())) {
			throw new IllegalStateException("Tessera loaded " + mm.pkg.getNsURI() + ", not Cambium's ExtLibrary "
					+ "1.0.0: the test classpath's extlibrary.ecore must come before Tessera's jar");
		}
		URI baseUri = URI.createFileURI(base.toAbsolutePath().toString());
		DefaultPartitionManager manager = new DefaultPartitionManager(baseUri);
		mm.registerIn(manager.resourceSet());
		manager.setStrategy(PartitioningStrategy.newBuilder().fragmentOn(mm.branches).build());
		LibraryDataGenerator.GeneratedModel model = new LibraryDataGenerator(mm)
				.generate(LibraryDataGenerator.Config.scale(seed, scale));
		Resource monolithic = manager.resourceSet().createResource(baseUri.appendSegment("source.xmi"));
		monolithic.getContents().add(model.system());
		// Tessera 1.1.2 names partition files case-safely, so ids that differ only in case - which EMF's UUIDs
		// often do - stay two files on Windows and macOS (Tessera's ADR 0010).
		return new Generated(manager.partition(monolithic).id(), model.stats());
	}

	/** Loads every partition under {@code base} into one resource set and resolves all proxies. */
	public static ResourceSet loadAll(Path base) throws IOException {
		ResourceSet resourceSet = ExtLibraryEvolution.get().newResourceSet();
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			resourceSet.getResource(URI.createFileURI(partition.toAbsolutePath().toString()), true);
		}
		EcoreUtil.resolveAll(resourceSet);
		return resourceSet;
	}

	/** The model's root: the one library with no container. */
	public static EObject root(ResourceSet resourceSet) {
		EObject root = null;
		for (Resource resource : new ArrayList<Resource>(resourceSet.getResources())) {
			for (EObject object : resource.getContents()) {
				if (object.eContainer() == null) {
					if (root != null) {
						throw new IllegalStateException("Two roots: " + root + " and " + object);
					}
					root = object;
				}
			}
		}
		return root;
	}

	/** Every object reachable by containment from {@code roots}, the roots included. */
	public static List<EObject> allObjects(List<EObject> roots) {
		List<EObject> objects = new ArrayList<EObject>();
		for (EObject root : roots) {
			objects.add(root);
			for (TreeIterator<EObject> it = root.eAllContents(); it.hasNext();) {
				objects.add(it.next());
			}
		}
		return objects;
	}

	/** Every object in every resource of {@code resourceSet} (each counted once, in its own resource). */
	public static List<EObject> allObjects(ResourceSet resourceSet) {
		List<EObject> objects = new ArrayList<EObject>();
		for (Resource resource : resourceSet.getResources()) {
			for (TreeIterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
				objects.add(it.next());
			}
		}
		return objects;
	}

	/** Migrates the model under {@code base} with the stock full-DOM engine and returns the migrated root. */
	public static EObject migrateFullDom(Path base, String targetNsURI) throws Exception {
		ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
		EObject root = root(loadAll(base));
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(extLibrary.getEvolution());
		return upgrader.upgrade(root, extLibrary.getEModel(root.eClass().getEPackage().getNsURI()),
				extLibrary.getEModel(targetNsURI), new BasicMonitor());
	}

	/**
	 * A canonical, ID-keyed description of {@code objects}: one line per object, with its class, its set attributes
	 * and, for each set reference, the IDs it holds, in order. Two models with the same dump have the same objects,
	 * the same values and the same links, wherever their partition boundaries fall.
	 */
	public static List<String> dump(List<EObject> objects) {
		List<String> lines = new ArrayList<String>();
		for (EObject object : objects) {
			StringBuilder line = new StringBuilder(id(object)).append(' ').append(object.eClass().getName());
			for (EStructuralFeature feature : object.eClass().getEAllStructuralFeatures()) {
				if (!object.eIsSet(feature)) {
					continue;
				}
				line.append(' ').append(feature.getName()).append('=');
				Object value = object.eGet(feature);
				if (feature instanceof EAttribute) {
					line.append(value);
				} else if (feature.isMany()) {
					List<String> ids = new ArrayList<String>();
					for (Object target : (List<?>) value) {
						ids.add(id((EObject) target));
					}
					line.append(ids);
				} else {
					line.append(id((EObject) value));
				}
			}
			lines.add(line.toString());
		}
		Collections.sort(lines);
		return lines;
	}

	/**
	 * What is wrong with a loaded, resolved model: unresolved proxies, objects without an ID or sharing one, and
	 * references whose opposite does not point back. Empty if nothing.
	 */
	public static List<String> integrityProblems(ResourceSet resourceSet, List<EObject> objects) {
		List<String> problems = new ArrayList<String>();
		Map<EObject, java.util.Collection<EStructuralFeature.Setting>> unresolved = EcoreUtil.UnresolvedProxyCrossReferencer
				.find(resourceSet);
		for (EObject proxy : unresolved.keySet()) {
			problems.add("unresolved proxy " + EcoreUtil.getURI(proxy));
		}
		Set<String> ids = new HashSet<String>();
		for (EObject object : objects) {
			String id = id(object);
			if (id == null || !ids.add(id)) {
				problems.add((id == null ? "no ID: " : "duplicate ID: ") + object);
			}
			for (EReference reference : object.eClass().getEAllReferences()) {
				EReference opposite = reference.getEOpposite();
				if (opposite == null || !object.eIsSet(reference)) {
					continue;
				}
				List<EObject> targets = new ArrayList<EObject>();
				if (reference.isMany()) {
					@SuppressWarnings("unchecked")
					List<EObject> many = (List<EObject>) object.eGet(reference);
					targets.addAll(many);
				} else {
					targets.add((EObject) object.eGet(reference));
				}
				for (EObject target : targets) {
					Object back = target.eGet(opposite);
					boolean ok = opposite.isMany() ? ((List<?>) back).contains(object) : back == object;
					if (!ok) {
						problems.add(object.eClass().getName() + "." + reference.getName() + " of " + id
								+ " is not mirrored by " + opposite.getName() + " of " + id(target));
					}
				}
			}
		}
		return problems;
	}

	/** Counts objects by class name. */
	public static Map<String, Integer> census(List<EObject> objects) {
		Map<String, Integer> counts = new java.util.TreeMap<String, Integer>();
		for (EObject object : objects) {
			counts.merge(object.eClass().getName(), 1, Integer::sum);
		}
		return counts;
	}

	static String id(EObject object) {
		Resource resource = object.eResource();
		return resource instanceof XMLResource ? ((XMLResource) resource).getID(object) : null;
	}

	/** The files under {@code base}'s partitions directory, by name, with their contents. */
	public static Map<String, byte[]> snapshot(Path base) throws IOException {
		Map<String, byte[]> files = new java.util.TreeMap<String, byte[]>(Comparator.naturalOrder());
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			files.put(partition.getFileName().toString(), Files.readAllBytes(partition));
		}
		return files;
	}

	/**
	 * Every cross-partition link in each file, as written: {@code <feature href="...">}, sorted. Partition names and
	 * IDs survive migration, so these must too, byte for byte.
	 */
	public static Map<String, List<String>> hrefs(Map<String, byte[]> snapshot) {
		Map<String, List<String>> hrefs = new java.util.TreeMap<String, List<String>>();
		java.util.regex.Pattern href = java.util.regex.Pattern.compile("<\\w+ href=\"[^\"]*\"");
		for (Map.Entry<String, byte[]> file : snapshot.entrySet()) {
			List<String> links = new ArrayList<String>();
			java.util.regex.Matcher m = href
					.matcher(new String(file.getValue(), java.nio.charset.StandardCharsets.UTF_8));
			while (m.find()) {
				links.add(m.group());
			}
			Collections.sort(links);
			hrefs.put(file.getKey(), links);
		}
		return hrefs;
	}
}
