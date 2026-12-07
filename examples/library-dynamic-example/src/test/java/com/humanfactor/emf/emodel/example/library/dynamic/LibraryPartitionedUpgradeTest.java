package com.humanfactor.emf.emodel.example.library.dynamic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryUpgrade;
import com.humanfactor.emf.emodel.partitioning.ModelPartitioner;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The Library corpus, partitioned: the Gutenberg instance split by Tessera into one partition per writer (on
 * {@code Library.writers}; books and patrons stay in the root), migrated one partition at a time by the
 * {@code emodel-partitioning} driver, and compared, object by object and keyed by ID, with the full-DOM migration
 * of the same instance.
 * <p>
 * Every step of the lineage is L0 under that partitioning but one: 1.0.0 → 1.1.0 de-duplicates writers across the
 * whole model (L3), so it is refused, and the comparison runs over 0.5.0 → 1.0.0 and, from a full-DOM 1.1.0, over
 * 1.1.0 → 2.4.0, seven steps in one pass. The instance is cut to its first {@value #BOOKS} books and their writers,
 * to keep the build quick.
 */
class LibraryPartitionedUpgradeTest {

	private static final int BOOKS = 600;
	private static final String NS = "http://www.humanfactor.com/Library/";

	private static LibraryUpgrade upgrade;
	private static PartitionedMigrationDriver driver;

	@BeforeAll
	static void buildTheEvolution() {
		upgrade = new LibraryUpgrade();
		driver = new PartitionedMigrationDriver(upgrade.getEvolution());
	}

	@Test
	void theStepsBeforeTheGlobalOneRunOutOfCoreAndMatchFullDom(@TempDir Path temp) throws Exception {
		Path source = gutenberg050(temp);
		Path base = partition(source, temp.resolve("model"), "0.5.0");

		Report report = driver.migrate(base, NS + "1.0.0", temp.resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		assertEquals("[0.5.0 -> 0.6.0 (L0) -> 1.0.0 (L0)]", report.passes.toString());
		assertEquals(0, report.verification.problemCount);
		assertTrue(report.partitions > 100, "one partition per writer: " + report.partitions);

		assertSameDump(dump(fullDom(source, "0.5.0", "1.0.0")), dump(loadAll(base)));
	}

	@Test
	void theGlobalStepIsRefused(@TempDir Path temp) throws Exception {
		Path base = partition(gutenberg050(temp), temp.resolve("model"), "0.5.0");
		ModelEvolutionException refused = assertThrows(ModelEvolutionException.class, () -> driver.migrate(base,
				NS + "2.4.0", temp.resolve("work"), PartitionedMigrationDriver.directorySwap(base), new Options()));
		assertTrue(refused.getMessage().contains("LibraryMigratorV1_0_0"), refused.getMessage());
		assertTrue(refused.getMessage().contains("is L3"), refused.getMessage());
	}

	@Test
	void fromAFullDom110TheRestOfTheLineageRunsOutOfCoreAndMatchesFullDom(@TempDir Path temp) throws Exception {
		// Past the global step full-DOM, keeping IDs, then partition the 1.1.0 result.
		Path at110 = temp.resolve("gutenberg-1.1.0.xmi");
		save(fullDom(gutenberg050(temp), "0.5.0", "1.1.0"), at110);
		Path base = partition(at110, temp.resolve("model"), "1.1.0");

		Report report = driver.migrate(base, NS + "2.4.0", temp.resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		assertEquals(1, report.passes.size(), "seven L0 steps, one pass: " + report.passes);
		assertEquals(0, report.verification.problemCount);
		assertTrue(report.idsAssigned > 0, "the patrons 2.0.0 -> 2.1.0 creates were given IDs");

		assertSameDump(dump(fullDom(at110, "1.1.0", "2.4.0")), dump(loadAll(base)));
	}

	/** The Gutenberg 0.5.0 instance, cut to its first {@value #BOOKS} books and their writers, in one file. */
	private static Path gutenberg050(Path temp) throws IOException {
		ResourceSet resourceSet = driver.newResourceSet();
		Resource resource = resourceSet.getResource(
				URI.createFileURI(new File("instances/gutenberg-0.5.0.library").getAbsolutePath()), true);
		EObject library = resource.getContents().get(0);
		List<EObject> books = list(library, "books");
		for (EObject book : new ArrayList<EObject>(books.subList(BOOKS, books.size()))) {
			book.eUnset(book.eClass().getEStructuralFeature("author")); // and so from its writer's books
			books.remove(book);
		}
		List<EObject> writers = list(library, "writers");
		writers.removeIf(writer -> list(writer, "books").isEmpty());
		Path file = temp.resolve("gutenberg-0.5.0.xmi");
		resource.setURI(URI.createFileURI(file.toString()));
		resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		return file;
	}

	/** Partitions {@code file} on {@code Library.writers}, giving every object an ID, written back to the file too. */
	private static Path partition(Path file, Path base, String version) throws IOException {
		ResourceSet resourceSet = driver.newResourceSet();
		Resource resource = resourceSet.getResource(URI.createFileURI(file.toString()), true);
		// Give the IDs in the file first, so the full-DOM migration of the same file has the same ones.
		ModelPartitioner.assignMissingIds(resource);
		resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		EClass library = (EClass) resourceSet.getPackageRegistry().getEPackage(NS + version).getEClassifier("Library");
		ModelPartitioner.partition(resource, base,
				Collections.singletonList((EReference) library.getEStructuralFeature("writers")));
		return base;
	}

	/** The full-DOM migration of the model in {@code file}, from {@code from} to {@code to}. */
	private static EObject fullDom(Path file, String from, String to) throws ModelEvolutionException {
		Resource resource = driver.newResourceSet().getResource(URI.createFileURI(file.toString()), true);
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(upgrade.getEvolution());
		return upgrader.upgrade(resource.getContents().get(0), eModel(from), eModel(to), new BasicMonitor());
	}

	private static EModel eModel(String version) {
		for (EModel eModel : upgrade.getEvolution().getModels()) {
			if ((NS + version).equals(eModel.getRootEPackage().getNsURI())) {
				return eModel;
			}
		}
		throw new IllegalArgumentException(version);
	}

	private static void save(EObject root, Path file) throws IOException {
		Resource resource = root.eResource();
		resource.setURI(URI.createFileURI(file.toString()));
		resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
	}

	/** Every partition of the model under {@code base}, loaded into one resource set, proxies resolved. */
	private static EObject loadAll(Path base) throws IOException {
		ResourceSet resourceSet = driver.newResourceSet();
		EObject root = null;
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			Resource resource = resourceSet.getResource(URI.createFileURI(partition.toString()), true);
			EObject top = resource.getContents().get(0);
			if (top.eContainer() == null && "Library".equals(top.eClass().getName())) {
				root = top;
			}
		}
		EcoreUtil.resolveAll(resourceSet);
		return root;
	}

	/**
	 * Every object reachable by containment from {@code root}, one sorted line each: its ID, class, attribute
	 * values and the IDs its references name (sorted for a list kept by an opposite). The patrons a step creates have
	 * no ID in the full-DOM result, and a new one out-of-core, so a Person is keyed by its values instead.
	 */
	private static List<String> dump(EObject root) {
		List<String> lines = new ArrayList<String>();
		List<EObject> objects = new ArrayList<EObject>();
		objects.add(root);
		for (TreeIterator<EObject> it = root.eAllContents(); it.hasNext();) {
			objects.add(it.next());
		}
		for (EObject object : objects) {
			EClass eClass = object.eClass();
			StringBuilder line = new StringBuilder();
			line.append("Person".equals(eClass.getName()) ? "-" : id(object)).append(' ').append(eClass.getName());
			for (EStructuralFeature feature : eClass.getEAllStructuralFeatures()) {
				if (!object.eIsSet(feature) || feature.isDerived() || feature.isTransient()) {
					continue;
				}
				line.append(' ').append(feature.getName()).append('=');
				if (feature instanceof EAttribute) {
					line.append(object.eGet(feature));
				} else if (!((EReference) feature).isContainment() && !((EReference) feature).isContainer()) {
					Object value = object.eGet(feature);
					if (value instanceof List) {
						List<String> ids = new ArrayList<String>();
						for (Object target : (List<?>) value) {
							ids.add(id((EObject) target));
						}
						if (((EReference) feature).getEOpposite() != null) {
							// A list kept by its opposite can be rebuilt in another order: the full-DOM 2.3.0 step
							// copies books in finalize, after references are linked, so each Writer.books is refilled
							// through Book.author in merge order; out-of-core the writer, in its own partition, keeps
							// its list as it was. Same books, so compare them as a set.
							Collections.sort(ids);
						}
						line.append(ids);
					} else {
						line.append(id((EObject) value));
					}
				}
			}
			lines.add(line.toString());
		}
		Collections.sort(lines);
		return lines;
	}

	/** The two dumps are equal; if not, the message shows the lines only one of them has. */
	private static void assertSameDump(List<String> fullDom, List<String> outOfCore) {
		List<String> onlyFullDom = new ArrayList<String>(fullDom);
		onlyFullDom.removeAll(outOfCore);
		List<String> onlyOutOfCore = new ArrayList<String>(outOfCore);
		onlyOutOfCore.removeAll(fullDom);
		assertTrue(onlyFullDom.isEmpty() && onlyOutOfCore.isEmpty() && fullDom.size() == outOfCore.size(),
				fullDom.size() + " objects full-DOM, " + outOfCore.size() + " out-of-core; only full-DOM: "
						+ onlyFullDom.subList(0, Math.min(5, onlyFullDom.size())) + "; only out-of-core: "
						+ onlyOutOfCore.subList(0, Math.min(5, onlyOutOfCore.size())));
	}

	private static String id(EObject object) {
		Resource resource = object.eResource();
		return resource instanceof XMLResource ? ((XMLResource) resource).getID(object) : null;
	}

	@SuppressWarnings("unchecked")
	private static List<EObject> list(EObject object, String feature) {
		return (List<EObject>) object.eGet(object.eClass().getEStructuralFeature(feature));
	}

	@SuppressWarnings("unused")
	private static Map<String, Object> none() {
		return Collections.emptyMap();
	}
}
