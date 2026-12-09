package com.humanfactor.emf.emodel.example.library.partitioned;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EObjectContainmentWithInverseEList;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.util.InternalEList;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.data.LibraryGenerator;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_1_0.extlib.ExtLibraryPackage;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_1_0.extlib.Library;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_1_0.extlib.Loan;
import com.humanfactor.emf.emodel.example.library.partitioned.runtime.LibraryBatchUpgradeConfigurer;
import com.humanfactor.emf.emodel.example.library.partitioned.runtime.PartitionedLibrary;
import com.humanfactor.emf.emodel.partitioning.ModelPartitioner;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.emodel.partitioning.PartitionedUpgradeCli;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;

/**
 * The partitioned example, end to end, on generated code: an ExtLibrary model, generated through the generated
 * 1.0.0 API, partitioned per branch on the reference the metamodel marks, migrated to 2.0.0, and through the L2 step
 * to 2.1.0, one partition at a time by type-safe copiers, and compared, object by object and keyed by ID, with the
 * full-DOM migration of the same file.
 */
class PartitionedLibraryExampleTest {

	private static final int BRANCHES = 24;

	private final PartitionedLibrary library = PartitionedLibrary.get();
	private final PartitionedMigrationDriver driver = library.driver();

	@Test
	void outOfCoreOnGeneratedCodeMatchesFullDom(@TempDir Path temp) throws Exception {
		Report report = migrateAndCompare(temp, PartitionedLibrary.V2_0_0);
		assertEquals("[1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0)]", report.passes.toString());
		assertEquals(0, report.objectsMoved);
	}

	/** Through the L2 step too: loans move to their book's branch, a partition of its own, as they do full-DOM. */
	@Test
	void outOfCoreThroughTheMovesMatchesFullDom(@TempDir Path temp) throws Exception {
		Report report = migrateAndCompare(temp, PartitionedLibrary.V2_1_0);
		assertEquals("[1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0), 2.0.0 -> 2.1.0 (L2)]", report.passes.toString());
		assertTrue(report.movesPlanned > 0 && report.objectsMoved == report.movesPlanned, report.toString());
	}

	/**
	 * The same comparison through the verifier's fingerprint, with no test code of its own: the full-DOM result,
	 * partitioned, fingerprints the same as the out-of-core one (as the testing guide shows).
	 */
	@Test
	void fingerprintsOfOutOfCoreAndFullDomAgree(@TempDir Path temp) throws Exception {
		Path file = temp.resolve("library-1.0.0.xmi");
		LibraryGenerator.generate(file, BRANCHES, 11);
		Resource resource = driver.newResourceSet().getResource(URI.createFileURI(file.toString()), true);
		ModelPartitioner.assignMissingIds(resource);
		resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));

		Path base = temp.resolve("library");
		library.partition(file, base);
		driver.migrate(base, PartitionedLibrary.V2_1_0, temp.resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());

		Path fullDomFile = temp.resolve("full-dom.xmi");
		// Saved from its own resource, which holds its IDs: moved to another resource, an object loses them.
		Resource out = fullDom(file, PartitionedLibrary.V2_1_0).eResource();
		out.setURI(URI.createFileURI(fullDomFile.toString()));
		out.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));
		Path fullDomBase = temp.resolve("full-dom");
		library.partition(fullDomFile, fullDomBase);

		com.humanfactor.emf.emodel.partitioning.PartitionVerifier verifier = driver.newVerifier();
		List<String> differences = verifier.check(base, temp.resolve("spill")).fingerprint
				.differences(verifier.check(fullDomBase, temp.resolve("spill2")).fingerprint);
		assertTrue(differences.isEmpty(), differences.toString());
	}

	/**
	 * Generates a model with IDs, partitions it, migrates it to {@code target} out-of-core with the example's
	 * verifier, and compares the result, object by object, container included, with the full-DOM migration of the
	 * same file.
	 */
	private Report migrateAndCompare(Path temp, String target) throws Exception {
		Path file = temp.resolve("library-1.0.0.xmi");
		LibraryGenerator.generate(file, BRANCHES, 7);
		// Give the objects IDs in the file itself, so the full-DOM migration of it has the same ones.
		Resource resource = driver.newResourceSet().getResource(URI.createFileURI(file.toString()), true);
		ModelPartitioner.assignMissingIds(resource);
		resource.save(Collections.singletonMap(XMLResource.OPTION_ENCODING, "UTF-8"));

		Path base = temp.resolve("library");
		ModelPartitioner.Result partitioned = library.partition(file, base);
		assertEquals(BRANCHES + 1, partitioned.partitions, "one partition per branch, on the marked reference");

		Options options = new Options();
		options.verifier = library.verifier();
		Report report = driver.migrate(base, target, temp.resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), options);
		assertEquals(1, report.maxResourcesPerPartition, "copying a partition loaded no other");
		assertTrue(report.proxiesTranslated > 0);
		assertTrue(report.neighbourReads > 0, "the L1 step read books in other partitions");
		assertEquals(0, report.verification.problemCount, report.verification.problems.toString());
		assertTrue(report.verification.joinsChecked > 0, "the loans' titles were checked against their books");

		assertEquals(dump(fullDom(file, target)), dump(loadAll(base)));
		return report;
	}

	@Test
	void theMigratedModelIsGeneratedCodeWithResolvingContainment(@TempDir Path temp) throws Exception {
		Report report = PartitionedLibraryExample.run(temp, 6);
		assertTrue(report.published);

		Path base = temp.resolve("library");
		ResourceSet resourceSet = driver.newResourceSet();
		Library system = null;
		int branches = 0;
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			EObject root = resourceSet.getResource(URI.createFileURI(partition.toString()), true).getContents().get(0);
			assertTrue(root instanceof Library, "the generated 2.1.0 Library, not a dynamic object: " + root.getClass());
			Library loaded = (Library) root;
			if ("Central System".equals(loaded.getName())) {
				system = loaded;
			} else {
				branches++;
				for (Loan loan : loaded.getLoans()) {
					assertTrue(loan.getBookTitle() != null && loan.getDurationDays() > 0, "the steps' new values");
					assertTrue(loan.getItem().eContainer() == loaded, "the loan is in its book's branch");
				}
			}
		}
		assertTrue(system != null);
		assertEquals(6, branches);
		// containmentProxies="true": the generated list resolves, and holds each branch as a proxy until touched.
		Object list = system.eGet(ExtLibraryPackage.Literals.LIBRARY__BRANCHES, false);
		assertTrue(list instanceof EObjectContainmentWithInverseEList.Resolving, list.getClass().getName());
		@SuppressWarnings("unchecked")
		List<EObject> proxies = ((InternalEList<EObject>) list).basicList();
		assertEquals(6, proxies.size());
		assertTrue(proxies.stream().allMatch(EObject::eIsProxy), "each branch is a proxy into its partition");
		assertTrue(system.getBranches().get(0).getName().startsWith("Branch "), "and resolves when touched");
	}

	@Test
	void theCommandLinePartitionsAndMigratesIt(@TempDir Path temp) throws Exception {
		Path file = temp.resolve("library-1.0.0.xmi");
		LibraryGenerator.generate(file, 5, 3);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		int exit = PartitionedUpgradeCli.execute(new String[] { "--configurer",
				LibraryBatchUpgradeConfigurer.class.getName(), "--model", temp.resolve("library").toString(),
				"--partition", file.toString() }, new PrintStream(out, true));
		String output = new String(out.toByteArray(), StandardCharsets.UTF_8);
		assertEquals(PartitionedUpgradeCli.EXIT_OK, exit, output);
		assertTrue(output.contains("6 partitions"), output);
		assertTrue(output.contains("from 1.0.0 to 2.0.0"), output);
		assertTrue(output.contains("Published."), output);
	}

	private EObject fullDom(Path file, String target) throws Exception {
		Resource resource = driver.newResourceSet().getResource(URI.createFileURI(file.toString()), true);
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(library.getEvolution());
		return upgrader.upgrade(resource.getContents().get(0), eModel(PartitionedLibrary.V1_0_0),
				eModel(target), new BasicMonitor());
	}

	private EModel eModel(String nsURI) {
		for (EModel eModel : library.getEvolution().getModels()) {
			if (nsURI.equals(eModel.getRootEPackage().getNsURI())) {
				return eModel;
			}
		}
		throw new IllegalArgumentException(nsURI);
	}

	private EObject loadAll(Path base) throws IOException {
		ResourceSet resourceSet = driver.newResourceSet();
		EObject root = null;
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			EObject top = resourceSet.getResource(URI.createFileURI(partition.toString()), true).getContents().get(0);
			if ("Central System".equals(top.eGet(top.eClass().getEStructuralFeature("name")))) { // any version
				root = top;
			}
		}
		EcoreUtil.resolveAll(resourceSet);
		return root;
	}

	/** One sorted line per object: ID, class, container's ID, attribute values, and the IDs its references name. */
	private static List<String> dump(EObject root) {
		List<String> lines = new ArrayList<String>();
		List<EObject> objects = new ArrayList<EObject>(Collections.singletonList(root));
		for (TreeIterator<EObject> it = root.eAllContents(); it.hasNext();) {
			objects.add(it.next());
		}
		for (EObject object : objects) {
			StringBuilder line = new StringBuilder(id(object)).append(' ').append(object.eClass().getName());
			if (object.eContainer() != null) {
				line.append(" in ").append(id(object.eContainer()));
			}
			for (EStructuralFeature feature : object.eClass().getEAllStructuralFeatures()) {
				if (!object.eIsSet(feature)) {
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

	private static String id(EObject object) {
		Resource resource = object.eResource();
		return resource instanceof XMLResource ? ((XMLResource) resource).getID(object) : null;
	}
}
