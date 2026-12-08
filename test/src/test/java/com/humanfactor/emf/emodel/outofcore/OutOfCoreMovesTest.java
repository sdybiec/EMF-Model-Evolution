package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSameAsFullDom;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.partitioning.DirectorySwap;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.store.LocalManifestCommit;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator.Config;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * L2 steps out-of-core: ExtLibrary 2.1.0 to 2.2.0 moves each loan of a book in another branch to that branch, so
 * between partitions when the model is partitioned by branch. The driver plans the moves partition by partition,
 * copies every partition in place, and moves the loans through Tessera, which rewrites what refers to them; the
 * result must be the full-DOM engine's, and readable by Tessera and by plain EMF.
 */
public class OutOfCoreMovesTest {

	private static final long SEED = 42;
	private static final int SCALE = 8;

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final PartitionedMigrationDriver driver = extLibrary.driver();

	@Test
	public void anL2StepIsAPassOfItsOwnAndMustPlanItsMoves() throws Exception {
		List<CopierMigrator> chain = extLibrary.chain(ExtLibraryEvolution.V1_0_0, ExtLibraryEvolution.V2_2_0);
		List<List<CopierMigrator>> passes = PartitionedMigrationDriver.planPasses(chain);
		assertEquals(3, passes.size()); // 1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0); 2.0.0 -> 2.1.0 (L1); 2.1.0 -> 2.2.0 (L2)
		assertEquals(Collections.singletonList(chain.get(3)), passes.get(2));
		try {
			PartitionedMigrationDriver.planPasses(Collections.<CopierMigrator>singletonList(new UnplannedMigrator()));
			fail("An L2 step that plans no moves must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("implement MovePlanner"));
		}
	}

	@Test
	public void movesBetweenPartitionsMatchTheFullDomEngine() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));
		Map<String, byte[]> sidecarsBefore = sidecars(base);

		Report report = driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		System.out.println("[moves] " + report);

		assertTrue(report.published);
		assertTrue("the model has loans of books in other branches", report.movesPlanned > 0);
		assertEquals(report.movesPlanned, report.objectsMoved);
		assertEquals(3, report.passes.size());
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertEquals(Collections.emptyList(), ExtLibraryModels.integrityProblems(ExtLibraryModels.loadAll(base),
				ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(base))));
		// The moves changed Tessera's indexes, which were published with the partitions.
		assertFalse(Files.exists(base.resolve(PartitionedMigrationDriver.PARTITIONS)
				.resolve(PartitionedMigrationDriver.STAGED_SIDECARS)));
		assertFalse(Files.exists(base.resolve(DirectorySwap.PREVIOUS)));
		Map<String, byte[]> sidecarsAfter = sidecars(base);
		assertTrue(sidecarsAfter.keySet().containsAll(sidecarsBefore.keySet()));
		assertFalse("the sidecars were published", equal(sidecarsBefore, sidecarsAfter));
		assertEveryLoanIsWithItsBookThroughTessera(base);
	}

	/**
	 * Tessera's reverse-reference index names the links that were on disk when Tessera last saved the model. Here
	 * some loans that the step moves are given a borrower in a third branch, by editing the files without Tessera:
	 * links into the loan's partition that the index does not know of. The move must rewrite them all the same.
	 */
	@Test
	public void movesRewriteLinksTesserasIndexDoesNotKnowOf() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		int reassigned = lendToBorrowersInAThirdBranch(base);
		assertTrue("some moving loans got a borrower in a third branch", reassigned > 0);
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));

		Report report = driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());

		assertTrue(report.objectsMoved > 0);
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertEveryLoanIsWithItsBookThroughTessera(base);
	}

	/**
	 * Gives each loan of a book in another branch, which the 2.2.0 step moves, a borrower in a branch the moves do
	 * not touch, editing the partitions with plain EMF, as an application that bypassed Tessera would: that branch's
	 * loans, and the loans of its books, are deleted first, so nothing moves out of it or into it. Returns how many
	 * loans got such a borrower.
	 */
	private static int lendToBorrowersInAThirdBranch(Path base) throws IOException {
		org.eclipse.emf.ecore.resource.ResourceSet all = ExtLibraryModels.loadAll(base);
		EObject root = ExtLibraryModels.root(all);
		List<EObject> branches = list(root, "branches");
		EObject quiet = null;
		for (EObject branch : branches) {
			if (!list(branch, "borrowers").isEmpty()) {
				quiet = branch;
				break;
			}
		}
		assertNotNull("a branch with borrowers", quiet);
		for (EObject branch : branches) {
			for (EObject loan : new java.util.ArrayList<EObject>(list(branch, "loans"))) {
				if (branch == quiet || item(loan).eContainer() == quiet) {
					org.eclipse.emf.ecore.util.EcoreUtil.delete(loan, true);
				}
			}
		}
		EObject borrower = list(quiet, "borrowers").get(0);
		int reassigned = 0;
		for (EObject branch : branches) {
			for (EObject loan : list(branch, "loans")) {
				if (item(loan).eContainer() != branch) {
					loan.eSet(loan.eClass().getEStructuralFeature("borrower"), borrower);
					reassigned++;
				}
			}
		}
		for (org.eclipse.emf.ecore.resource.Resource resource : all.getResources()) {
			resource.save(java.util.Collections.singletonMap(org.eclipse.emf.ecore.xmi.XMLResource.OPTION_ENCODING,
					"UTF-8"));
		}
		return reassigned;
	}

	private static EObject item(EObject loan) {
		return (EObject) loan.eGet(loan.eClass().getEStructuralFeature("item"));
	}

	@Test
	public void movesWithinOnePartitionMatchTheFullDomEngine() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, Config.scale(SEED, SCALE), ExtLibraryModels.Granularity.WHOLE);
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));

		Report report = driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());

		assertTrue(report.movesPlanned > 0);
		assertEquals(report.movesPlanned, report.objectsMoved);
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
	}

	@Test
	public void movingPartitionRootsMatchesTheFullDomEngine() throws Exception {
		// One partition per loan: a moved loan keeps its partition, and changes the branch that holds it.
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, Config.scale(SEED, 4), ExtLibraryModels.Granularity.BRANCHES_AND_LOANS);
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));
		int partitions = PartitionedMigrationDriver.listPartitions(base).size();

		Report report = driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		System.out.println("[moves, a partition per loan] " + report);

		assertTrue(report.objectsMoved > 0);
		assertEquals(partitions, PartitionedMigrationDriver.listPartitions(base).size());
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertEveryLoanIsWithItsBookThroughTessera(base);
	}

	@Test
	public void aManifestCommitPublishesTheSidecarsWithThePartitions() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		Path store = temp.getRoot().toPath().resolve("store");
		LocalManifestCommit commit = new LocalManifestCommit(store);

		driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.manifestCommit(commit), new Options());

		List<String> published = new ArrayList<String>(commit.enumeratePartitions());
		assertTrue(published.toString(), published.contains("sidecar-format.properties"));
		assertTrue(published.toString(), published.stream().anyMatch(name -> name.startsWith("xref-index")));
		assertEquals(PartitionedMigrationDriver.listPartitions(base).size(),
				published.stream().filter(name -> name.endsWith(".xmi")).count());
	}

	@Test
	public void aRunThatDiesBeforeTheMovesResumesFromItsPlan() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		lendToBorrowersInAThirdBranch(base); // links the resumed moves know of only from what the copies recorded
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));
		Path work = temp.getRoot().toPath().resolve("work");
		int partitions = PartitionedMigrationDriver.listPartitions(base).size();

		Options dies = new Options();
		dies.progress = (pass, partition, migrated) -> {
			if (pass == 2 && migrated == 3 * partitions) {
				throw new IllegalStateException("killed after the last copy of the L2 pass");
			}
		};
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_2_0, work, PartitionedMigrationDriver.directorySwap(base),
					dies);
			fail("The run must die");
		} catch (IllegalStateException expected) {
		}
		assertTrue(Files.exists(work.resolve("pass-2").resolve("moves.txt")));
		assertFalse(Files.exists(work.resolve("pass-2").resolve("moves.started")));
		assertTrue(Files.isDirectory(work.resolve("pass-2").resolve("referrers")));

		Options resume = new Options();
		resume.resume = true;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_2_0, work,
				PartitionedMigrationDriver.directorySwap(base), resume);

		assertEquals(0, report.partitionsMigrated);
		assertEquals(3 * partitions, report.partitionsSkippedOnResume);
		assertTrue(report.objectsMoved > 0);
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
	}

	@Test
	public void aRunThatDiesWhileMovingRunsTheL2PassAgain() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));
		Path work = temp.getRoot().toPath().resolve("work");
		int partitions = PartitionedMigrationDriver.listPartitions(base).size();
		Options dies = new Options();
		dies.progress = (pass, partition, migrated) -> {
			if (pass == 2 && migrated == 3 * partitions) {
				throw new IllegalStateException("killed after the last copy of the L2 pass");
			}
		};
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_2_0, work, PartitionedMigrationDriver.directorySwap(base),
					dies);
			fail("The run must die");
		} catch (IllegalStateException expected) {
		}
		// As if it then died part way through its moves, leaving a partition half written: the earlier passes'
		// work is kept, and the L2 pass runs again from it.
		Path pass = work.resolve("pass-2");
		Files.write(pass.resolve("moves.started"), new byte[0]);
		Path someStaged = PartitionedMigrationDriver.listPartitions(pass).get(0);
		Files.write(someStaged, "not XMI".getBytes("UTF-8"));

		Options resume = new Options();
		resume.resume = true;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_2_0, work,
				PartitionedMigrationDriver.directorySwap(base), resume);

		assertEquals(partitions, report.partitionsMigrated);
		assertEquals(2 * partitions, report.partitionsSkippedOnResume);
		assertTrue(report.objectsMoved > 0);
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
	}

	@Test
	public void aSwapThatDiesBetweenItsRenamesPutsTheSidecarsBack() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		Map<String, byte[]> before = sidecars(base);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
					new DirectorySwap(base) {
						@Override
						protected void betweenRenames() {
							throw new IllegalStateException("killed between the renames");
						}
					}, new Options());
			fail("The publish must die");
		} catch (IllegalStateException expected) {
		}
		assertEquals(DirectorySwap.Recovery.ROLLED_BACK, DirectorySwap.recover(base));
		assertTrue(equal(before, sidecars(base)));
		assertEquals(ExtLibraryEvolution.V1_0_0, rootNamespaceOfAny(base));
	}

	@Test
	public void aSwapThatDiesAfterItsRenamesFinishesPublishingTheSidecars() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, SCALE);
		Path reference = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("reference"));
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_2_0, temp.getRoot().toPath().resolve("work"),
					new DirectorySwap(base) {
						@Override
						protected void afterSwap() {
							throw new IllegalStateException("killed after the renames");
						}
					}, new Options());
			fail("The publish must die");
		} catch (IllegalStateException expected) {
		}
		assertEquals(DirectorySwap.Recovery.COMPLETED, DirectorySwap.recover(base));
		assertFalse(Files.exists(base.resolve(PartitionedMigrationDriver.PARTITIONS)
				.resolve(PartitionedMigrationDriver.STAGED_SIDECARS)));
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_2_0, base);
		assertEveryLoanIsWithItsBookThroughTessera(base);
	}

	/**
	 * Opens the published model with Tessera, at 2.2.0, and checks, branch by branch, that every loan is held by the
	 * branch that holds its book.
	 */
	private void assertEveryLoanIsWithItsBookThroughTessera(Path base) throws IOException {
		DefaultPartitionManager manager = new DefaultPartitionManager(
				URI.createFileURI(base.toAbsolutePath().toString()));
		manager.resourceSet().getPackageRegistry().put(ExtLibraryEvolution.V2_2_0,
				extLibrary.getEPackage(ExtLibraryEvolution.V2_2_0));
		EObject root = manager.attachModel(rootId(base)).resource().getContents().get(0);
		int loans = 0;
		for (EObject branch : list(root, "branches")) {
			for (EObject loan : list(branch, "loans")) {
				EObject book = (EObject) loan.eGet(loan.eClass().getEStructuralFeature("item"));
				assertNotNull(book);
				assertFalse("the loan's book resolves", book.eIsProxy());
				assertTrue("a loan is with its book's branch", book.eContainer() == branch);
				EObject borrower = (EObject) loan.eGet(loan.eClass().getEStructuralFeature("borrower"));
				assertTrue("the borrower's loans name the loan", list(borrower, "loans").contains(loan));
				loans++;
			}
		}
		assertTrue(loans > 0);
	}

	@SuppressWarnings("unchecked")
	private static List<EObject> list(EObject object, String feature) {
		EStructuralFeature f = object.eClass().getEStructuralFeature(feature);
		return (List<EObject>) object.eGet(f);
	}

	/** The root partition's ID: the library no other partition holds. */
	private String rootId(Path base) throws IOException {
		EObject root = ExtLibraryModels.root(ExtLibraryModels.loadAll(base));
		return ((org.eclipse.emf.ecore.xmi.XMLResource) root.eResource()).getID(root);
	}

	private static String rootNamespaceOfAny(Path base) throws IOException {
		Path partition = PartitionedMigrationDriver.listPartitions(base).get(0);
		String xml = new String(Files.readAllBytes(partition), "UTF-8");
		for (String version : Arrays.asList(ExtLibraryEvolution.V1_0_0, ExtLibraryEvolution.V2_2_0)) {
			if (xml.contains("\"" + version + "\"")) {
				return version;
			}
		}
		return null;
	}

	/** Tessera's sidecars beside {@code partitions/}, by name. */
	private static Map<String, byte[]> sidecars(Path base) throws IOException {
		Map<String, byte[]> files = new TreeMap<String, byte[]>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(base, "*.{properties,sxmi}")) {
			for (Path file : stream) {
				files.put(file.getFileName().toString(), Files.readAllBytes(file));
			}
		}
		return files;
	}

	private static boolean equal(Map<String, byte[]> a, Map<String, byte[]> b) {
		if (!a.keySet().equals(b.keySet())) {
			return false;
		}
		for (String name : a.keySet()) {
			if (!Arrays.equals(a.get(name), b.get(name))) {
				return false;
			}
		}
		return true;
	}

	/** An L2 step that does not say what it moves. */
	@MigrationLocality(Locality.L2)
	static final class UnplannedMigrator extends CopierMigrator {
		UnplannedMigrator() {
			super("urn:a", "urn:b");
		}

		@Override
		public VersionCopier createCopier(EModel targetEModel) {
			return null;
		}
	}
}
