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
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.strategy.PartitioningStrategy;
import com.humanfactor.emf.partitioning.workload.ExtendedLibraryMetamodel;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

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

	/** Where partition boundaries fall: which containment references Tessera fragments on. */
	public enum Granularity {
		/** Nothing: the whole model is one partition. */
		WHOLE,
		/** {@code Library.branches}: the root library, and one partition per branch. The spike's default. */
		BRANCHES,
		/** {@code Library.branches} and {@code Library.loans}: one partition per branch and one per loan. */
		BRANCHES_AND_LOANS
	}

	/**
	 * Generates an ExtLibrary 1.0.0 model with Tessera's workload generator ({@code scale} branches, about 90
	 * objects each) and partitions it under {@code base}, one partition per branch.
	 */
	public static Generated generate(Path base, long seed, int scale) throws IOException {
		return generate(base, LibraryDataGenerator.Config.scale(seed, scale), Granularity.BRANCHES);
	}

	/** Generates an ExtLibrary 1.0.0 model shaped by {@code config} and partitions it under {@code base}. */
	public static Generated generate(Path base, LibraryDataGenerator.Config config, Granularity granularity)
			throws IOException {
		Files.createDirectories(base);
		Path monolith = Files.createTempFile(base, "source", ".xmi");
		try {
			LibraryDataGenerator.Stats stats = writeMonolith(monolith, config);
			return new Generated(partition(monolith, base, granularity), stats);
		} finally {
			Files.deleteIfExists(monolith);
		}
	}

	/**
	 * Generates an ExtLibrary 1.0.0 model shaped by {@code config} into one XMI file, every object with an ID. The
	 * same file partitioned at different {@link Granularity granularities} gives models with the same IDs.
	 */
	public static LibraryDataGenerator.Stats writeMonolith(Path file, LibraryDataGenerator.Config config)
			throws IOException {
		return writeMonolith(file, config, true);
	}

	/**
	 * As {@link #writeMonolith(Path, LibraryDataGenerator.Config)}, but without IDs when {@code ids} is false: the
	 * file then links objects by path ({@code //@branches.0/@books.3}), as a model never partitioned does.
	 */
	public static LibraryDataGenerator.Stats writeMonolith(Path file, LibraryDataGenerator.Config config, boolean ids)
			throws IOException {
		ExtendedLibraryMetamodel mm = metamodel();
		LibraryDataGenerator.GeneratedModel model = new LibraryDataGenerator(mm).generate(config);
		Resource monolith = new XMIResourceImpl(URI.createFileURI(file.toAbsolutePath().toString())) {
			@Override
			protected boolean useUUIDs() {
				return ids; // every object gets an ID as it is added, as in Tessera's own partitions
			}
		};
		new ResourceSetImpl().getResources().add(monolith);
		monolith.getContents().add(model.system());
		monolith.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		return model.stats();
	}

	/**
	 * Partitions the model in {@code monolith} under {@code base} with Tessera, keeping its IDs, and returns the
	 * root partition's ID.
	 */
	public static String partition(Path monolith, Path base, Granularity granularity) throws IOException {
		Files.createDirectories(base);
		ExtendedLibraryMetamodel mm = metamodel();
		ResourceSet source = new ResourceSetImpl();
		source.getResourceFactoryRegistry().getExtensionToFactoryMap().put(Resource.Factory.Registry.DEFAULT_EXTENSION,
				new XMIResourceFactoryImpl());
		mm.registerIn(source);
		// Deferred: the file refers to many objects before it defines them, and resolving each such IDREF on the
		// spot scans the resource, which is quadratic (94 s for 1,000 branches, against 1 s).
		Resource resource = source.createResource(URI.createFileURI(monolith.toAbsolutePath().toString()));
		resource.load(Collections.singletonMap(XMLResource.OPTION_DEFER_IDREF_RESOLUTION, Boolean.TRUE));
		DefaultPartitionManager manager = new DefaultPartitionManager(
				URI.createFileURI(base.toAbsolutePath().toString()));
		mm.registerIn(manager.resourceSet());
		PartitioningStrategy.Builder strategy = PartitioningStrategy.newBuilder();
		if (granularity != Granularity.WHOLE) {
			strategy.fragmentOn(mm.branches);
		}
		if (granularity == Granularity.BRANCHES_AND_LOANS) {
			strategy.fragmentOn(mm.loans);
		}
		manager.setStrategy(strategy.build());
		// Tessera 1.1.2 names partition files case-safely, so ids that differ only in case - which EMF's UUIDs
		// often do - stay two files on Windows and macOS (Tessera's ADR 0010).
		return manager.partition(resource).id();
	}

	/** Tessera's workload metamodel, which must be Cambium's ExtLibrary 1.0.0 (the classpath trick). */
	private static ExtendedLibraryMetamodel metamodel() {
		// Tessera's metamodel reads /extlibrary.ecore from the classpath: the test classpath's copy, Cambium's 1.0.0.
		ExtendedLibraryMetamodel mm = new ExtendedLibraryMetamodel();
		if (!ExtLibraryEvolution.V1_0_0.equals(mm.pkg.getNsURI())) {
			throw new IllegalStateException("Tessera loaded " + mm.pkg.getNsURI() + ", not Cambium's ExtLibrary "
					+ "1.0.0: the test classpath's extlibrary.ecore must come before Tessera's jar");
		}
		return mm;
	}

	/**
	 * Sets {@code Book.recommendedBy}, a reference typed by the abstract {@code Person}, on about
	 * {@code probability} of the books of a model at 2.0.0 or later, each to a borrower in another partition. EMF
	 * writes such an {@code href} with an {@code xsi:type} naming the borrower's class, and so its version: the
	 * case a migration must translate (the design's §12, <i>Proxy typing in XMI</i>). Edits one partition at a
	 * time, as the driver does. Returns how many it set.
	 */
	public static int recommendAcrossPartitions(Path base, long seed, double probability) throws IOException {
		ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
		List<URI> borrowers = new ArrayList<URI>();
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			URI uri = URI.createFileURI(partition.toAbsolutePath().toString());
			Resource resource = extLibrary.newResourceSet().getResource(uri, true);
			for (TreeIterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
				EObject object = it.next();
				if ("Borrower".equals(object.eClass().getName())) {
					borrowers.add(uri.appendFragment(id(object)));
				}
			}
		}
		java.util.Random random = new java.util.Random(seed);
		int set = 0;
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			URI uri = URI.createFileURI(partition.toAbsolutePath().toString());
			Resource resource = extLibrary.newResourceSet().getResource(uri, true);
			for (TreeIterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
				EObject book = it.next();
				EStructuralFeature recommendedBy = book.eClass().getEStructuralFeature("recommendedBy");
				if (!"Book".equals(book.eClass().getName()) || random.nextDouble() >= probability) {
					continue;
				}
				if (recommendedBy == null) {
					throw new IllegalStateException(book.eClass().getEPackage().getNsURI() + " has no recommendedBy");
				}
				URI borrower = borrowers.get(random.nextInt(borrowers.size()));
				if (borrower.trimFragment().equals(uri)) {
					continue; // only cross-partition ones
				}
				EObject proxy = EcoreUtil.create((org.eclipse.emf.ecore.EClass) book.eClass().getEPackage()
						.getEClassifier("Borrower"));
				((org.eclipse.emf.ecore.InternalEObject) proxy).eSetProxyURI(borrower);
				book.eSet(recommendedBy, proxy);
				set++;
			}
			resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		}
		return set;
	}

	/**
	 * The ExtLibrary chain's partition-by-partition oracle: a loan's {@code bookTitle} is its book's title (1.1.0
	 * on), a book's {@code authorName} its author's name (2.1.0 on), and a loan's {@code durationDays} follows
	 * from its own dates (2.0.0 on).
	 */
	public static PartitionVerifier oracle() {
		final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
		return new PartitionVerifier(extLibrary::newResourceSet)
				.join(new PartitionVerifier.Join("Loan", "item", "bookTitle", "title"))
				.join(new PartitionVerifier.Join("Book", "author", "authorName", "name"))
				.localCheck(object -> {
					EStructuralFeature duration = object.eClass().getEStructuralFeature("durationDays");
					if (!"Loan".equals(object.eClass().getName()) || duration == null) {
						return null;
					}
					long checkout = (Long) object.eGet(object.eClass().getEStructuralFeature("checkoutDate"));
					long due = (Long) object.eGet(object.eClass().getEStructuralFeature("dueDate"));
					int expected = (int) ((due - checkout) / (24L * 60 * 60 * 1000));
					Object actual = object.eGet(duration);
					return Integer.valueOf(expected).equals(actual) ? null
							: "durationDays is " + actual + ", expected " + expected;
				});
	}

	/**
	 * A fingerprint with what the chain changes taken out, so that fingerprints of the same model at any two
	 * versions are equal: {@code Book.pages} is named as its 2.0.0 successor {@code pageCount}, and the values
	 * the chain adds ({@code Loan.bookTitle}, {@code Loan.durationDays}, {@code Book.authorName}) are dropped, the
	 * oracle's joins and local checks having checked them.
	 */
	public static PartitionVerifier.Fingerprint versionIndependent(PartitionVerifier.Fingerprint fingerprint) {
		return fingerprint.renamed("Book.pages", "Book.pageCount").without("Loan.bookTitle", "Loan.durationDays",
				"Book.authorName");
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
	 * Every cross-partition link in each file, as written: {@code <feature href="...">}, with the
	 * {@code xsi:type} EMF writes when the target's class is not the reference's type, sorted. Partition names and
	 * IDs survive migration, so these must too, byte for byte.
	 */
	public static Map<String, List<String>> hrefs(Map<String, byte[]> snapshot) {
		Map<String, List<String>> hrefs = new java.util.TreeMap<String, List<String>>();
		java.util.regex.Pattern href = java.util.regex.Pattern.compile("<\\w+(?: xsi:type=\"[^\"]*\")? href=\"[^\"]*\"");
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
