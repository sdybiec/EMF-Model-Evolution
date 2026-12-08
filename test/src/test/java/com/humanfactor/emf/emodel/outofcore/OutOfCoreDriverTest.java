package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSnapshotsEqual;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.outofcore.migrator.ExtLibraryMigratorV2_0_0;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.upgrade.MigrationCancelledException;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.ResourceBudget;

/**
 * The driver's own behaviour, beyond migrating correctly: what it refuses (the design's §10, item 4), and its
 * options. Each refusal leaves the model byte for byte as it was.
 */
public class OutOfCoreDriverTest {

	private static final long SEED = 7;
	private static final int SCALE = 6;

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final PartitionedMigrationDriver driver = extLibrary.driver();
	private Path base;
	private Path work;
	private Map<String, byte[]> before;

	@Before
	public void generate() throws Exception {
		base = temp.getRoot().toPath().resolve("model");
		work = temp.getRoot().toPath().resolve("work");
		ExtLibraryModels.generate(base, SEED, SCALE);
		before = ExtLibraryModels.snapshot(base);
	}

	@Test
	public void anL2StepIsRefused() {
		try {
			PartitionedMigrationDriver.planPasses(Collections.<CopierMigrator>singletonList(new MovingMigrator()));
			fail("An L2 step must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("is L2"));
			assertTrue(expected.getMessage(), expected.getMessage().contains(MovingMigrator.class.getName()));
			assertEquals(MovingMigrator.class.getName(), expected.getMigratorName());
		}
	}

	@Test
	public void theChainComesFromTheEvolution() throws Exception {
		List<CopierMigrator> chain = driver.chain(eModel(ExtLibraryEvolution.V1_0_0), eModel(ExtLibraryEvolution.V2_1_0));
		assertEquals(3, chain.size());
		assertEquals(ExtLibraryEvolution.V2_1_0, chain.get(2).getTargetEModelPackageURI());
		assertNotNull("each step knows its next version", chain.get(0).getNextEModel());
		assertTrue(driver.chain(eModel(ExtLibraryEvolution.V2_0_0), eModel(ExtLibraryEvolution.V2_0_0)).isEmpty());
	}

	@Test
	public void aDowngradeIsRefused() throws Exception {
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		Map<String, byte[]> migrated = ExtLibraryModels.snapshot(base);
		try {
			driver.migrate(base, ExtLibraryEvolution.V1_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A downgrade must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("does not downgrade"));
		}
		assertSnapshotsEqual(migrated, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void withoutATargetTheModelGoesToTheMostRecentVersion() throws Exception {
		Report report = driver.migrate(base, work, PartitionedMigrationDriver.directorySwap(base), new Options());
		assertEquals("1.0.0", report.sourceVersion);
		assertEquals("2.2.0", report.targetVersion);
		assertEquals(3, report.passes.size()); // the last an L2 pass, which moves loans between branches
		assertTrue(report.objectsMoved > 0);
		assertTrue(report.published);
		assertNotNull(report.verification);
		assertEquals(0, report.verification.problemCount);
		assertNotNull(report.largestPartition);
		assertTrue(report.largestPartitionBytes > 0);
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			assertTrue(partition.getFileName().toString(), read(partition).contains(ExtLibraryEvolution.V2_2_0));
		}
		assertFalse(Files.exists(work));
	}

	@Test
	public void mixedVersionsAreRefused() throws Exception {
		Path older = OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve("older"));
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		// One partition put back at 1.0.0.
		Path partition = PartitionedMigrationDriver.listPartitions(base).get(0);
		Files.copy(older.resolve("partitions").resolve(partition.getFileName().toString()), partition,
				java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		Map<String, byte[]> mixed = ExtLibraryModels.snapshot(base);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A model at two versions must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("at 2 versions"));
			assertTrue(expected.getMessage(), expected.getMessage().contains(ExtLibraryEvolution.V1_0_0));
		}
		assertSnapshotsEqual(mixed, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aPartitionRootWithoutAnIdIsRefused() throws Exception {
		Path partition = PartitionedMigrationDriver.listPartitions(base).get(1);
		String xml = read(partition);
		Matcher root = Pattern.compile("<extlib:Library [^>]*?(xmi:id=\"[^\"]*\")").matcher(xml);
		assertTrue("no root id in " + partition.getFileName(), root.find());
		Files.write(partition, (xml.substring(0, root.start(1)) + xml.substring(root.end(1)))
				.getBytes(StandardCharsets.UTF_8));
		Map<String, byte[]> damaged = ExtLibraryModels.snapshot(base);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A partition root without an ID must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains(partition.getFileName().toString()));
			assertTrue(expected.getMessage(), expected.getMessage().contains("has no ID"));
		}
		assertSnapshotsEqual(damaged, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aStepThatLosesAnIdFailsNamingTheObject() throws Exception {
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		Map<String, byte[]> at200 = ExtLibraryModels.snapshot(base);
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V2_0_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, new IdLosingMigrator());
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A step that loses an ID must fail");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("lost its ID"));
			assertTrue(expected.getMessage(), expected.getMessage().contains("the Book with ID "));
			assertStep(expected, IdLosingMigrator.class);
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, registered);
		}
		assertSnapshotsEqual(at200, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aPartitionOverTheBudgetIsRefused() throws Exception {
		Options options = new Options();
		options.budget = ResourceBudget.of(ResourceBudget.Policy.REFUSE, 1024);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					options);
			fail("A partition over the budget must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("over the budget"));
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aPartitionOverAWarningBudgetIsReported() throws Exception {
		Options options = new Options();
		options.budget = ResourceBudget.of(ResourceBudget.Policy.WARN, 1024);
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, work,
				PartitionedMigrationDriver.directorySwap(base), options);
		assertTrue(report.published);
		assertEquals(report.partitions, report.warnings.size());
	}

	@Test
	public void aCancelledRunStopsAndResumes() throws Exception {
		Monitor monitor = new BasicMonitor();
		Options options = new Options();
		options.monitor = monitor;
		options.progress = (pass, partition, migrated) -> {
			if (migrated == 2) {
				monitor.setCanceled(true);
			}
		};
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					options);
			fail("A cancelled run must stop");
		} catch (MigrationCancelledException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("after 2 partitions"));
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
		Options resume = new Options();
		resume.resume = true;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, work,
				PartitionedMigrationDriver.directorySwap(base), resume);
		assertEquals(2, report.partitionsSkippedOnResume);
		assertEquals(report.partitions - 2, report.partitionsMigrated);
	}

	@Test
	public void aDryRunPublishesNothing() throws Exception {
		Options options = new Options();
		options.dryRun = true;
		options.measurePeakHeap = true;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_1_0, work,
				PartitionedMigrationDriver.directorySwap(base), options);
		assertTrue(report.dryRun);
		assertFalse(report.published);
		assertEquals(2 * report.partitions, report.partitionsMigrated);
		assertNotNull(report.verification);
		assertTrue(report.peakHeapBytes > 0);
		assertFalse(Files.exists(work));
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void everyPassCarriesTheStoresSidecars() throws Exception {
		// A pass reads the previous pass's output, through Tessera for an L1 step, so each pass directory needs the
		// store's catalog and indexes: .properties shards in Tessera 1.x, .sxmi shards and a marker in 2.0.
		Map<String, byte[]> sidecars = sidecars(base);
		assertFalse("the generated store has sidecars", sidecars.isEmpty());
		Options options = new Options();
		options.verifier = driver.newVerifier().localCheck(object -> "keep the staged passes");
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
					options);
			fail("verification is set to fail, so the passes stay staged");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("failed verification"));
		}
		List<Path> passes = new java.util.ArrayList<Path>();
		try (java.nio.file.DirectoryStream<Path> dirs = Files.newDirectoryStream(work, "pass-*")) {
			dirs.forEach(passes::add);
		}
		assertTrue("more than one pass: " + passes, passes.size() > 1);
		for (Path pass : passes) {
			Map<String, byte[]> carried = sidecars(pass);
			assertEquals(pass.toString(), sidecars.keySet(), carried.keySet());
			for (Map.Entry<String, byte[]> sidecar : sidecars.entrySet()) {
				org.junit.Assert.assertArrayEquals(pass + "/" + sidecar.getKey(), sidecar.getValue(),
						carried.get(sidecar.getKey()));
			}
		}
	}

	/** The store's sidecar files: every file beside {@code partitions/}, by name. */
	private static Map<String, byte[]> sidecars(Path store) throws IOException {
		Map<String, byte[]> files = new java.util.TreeMap<String, byte[]>();
		try (java.nio.file.DirectoryStream<Path> entries = Files.newDirectoryStream(store)) {
			for (Path entry : entries) {
				if (Files.isRegularFile(entry) && !entry.getFileName().toString().equals("journal.txt")) {
					files.put(entry.getFileName().toString(), Files.readAllBytes(entry));
				}
			}
		}
		return files;
	}

	@Test
	public void aModelThatFailsVerificationIsNotPublished() throws Exception {
		Options options = new Options();
		options.verifier = driver.newVerifier().localCheck(object -> "Book".equals(object.eClass().getName())
				&& object.eClass().getEStructuralFeature("pageCount") != null ? "a book" : null);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					options);
			fail("A model that fails verification must not be published");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("failed verification"));
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
		assertTrue("the staged model is kept to look at", Files.isDirectory(work));
	}

	@Test
	public void theVerifierCanBeSwitchedOff() throws Exception {
		Options options = new Options();
		options.verify = false;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, work,
				PartitionedMigrationDriver.directorySwap(base), options);
		assertNull(report.verification);
		assertTrue(report.published);
	}

	@Test
	public void theDefaultVerifierChecksTheMigratedModel() throws Exception {
		driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		PartitionVerifier.Result result = driver.newVerifier().check(base, temp.getRoot().toPath().resolve("spill"));
		assertEquals(result.problems.toString(), 0, result.problemCount);
		assertEquals(PartitionedMigrationDriver.listPartitions(base).size(), result.partitions);
	}

	@Test
	public void aStepThatDropsAChildPartitionIsCaught() throws Exception {
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		Map<String, byte[]> at200 = ExtLibraryModels.snapshot(base);
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V2_0_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, new BranchDroppingMigrator());
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A step that drops child partitions must be caught");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("changed which partitions it contains: lost "
					+ SCALE));
			assertTrue(expected.getMessage(), expected.getMessage().contains("is L2"));
			assertStep(expected, BranchDroppingMigrator.class);
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, registered);
		}
		assertSnapshotsEqual(at200, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aChildPartitionUnderAReferenceTheTargetDoesNotMarkAsFragmentingIsCaught() throws Exception {
		// The target version marks a containment as fragmenting, but not Library.branches, which holds partitions.
		org.eclipse.emf.ecore.EReference employees = containment(ExtLibraryEvolution.V2_0_0, "Library", "employees");
		mark(employees);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A child partition under an unmarked reference must be caught");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("Library.branches holds the child partition"));
		} finally {
			employees.getEAnnotations().clear();
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aModelWhoseFragmentingReferencesAreMarkedMigrates() throws Exception {
		org.eclipse.emf.ecore.EReference branches = containment(ExtLibraryEvolution.V2_0_0, "Library", "branches");
		mark(branches);
		try {
			Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, work,
					PartitionedMigrationDriver.directorySwap(base), new Options());
			assertTrue(report.published);
		} finally {
			branches.getEAnnotations().clear();
		}
	}

	private org.eclipse.emf.ecore.EReference containment(String nsURI, String eClass, String name) {
		org.eclipse.emf.ecore.EClass c = (org.eclipse.emf.ecore.EClass) extLibrary.getEPackage(nsURI)
				.getEClassifier(eClass);
		org.eclipse.emf.ecore.EReference reference = (org.eclipse.emf.ecore.EReference) c.getEStructuralFeature(name);
		assertTrue(name + " is a containment", reference.isContainment());
		return reference;
	}

	private static void mark(org.eclipse.emf.ecore.EReference reference) {
		org.eclipse.emf.ecore.EAnnotation annotation = org.eclipse.emf.ecore.EcoreFactory.eINSTANCE.createEAnnotation();
		annotation.setSource(PartitionedMigrationDriver.PARTITIONING_ANNOTATION);
		annotation.getDetails().put("fragments", "true");
		reference.getEAnnotations().add(annotation);
	}

	private EModel eModel(String nsURI) {
		return extLibrary.getEModel(nsURI);
	}

	private static String read(Path file) throws java.io.IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}

	@Test
	public void aStepThatThrowsIsNamedWithThePartition() throws Exception {
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		Map<String, byte[]> at200 = ExtLibraryModels.snapshot(base);
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V2_0_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, new ThrowingMigrator());
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
					new Options());
			fail("A step's failure must surface");
		} catch (ModelEvolutionException expected) {
			assertStep(expected, ThrowingMigrator.class);
			assertTrue(expected.getCause() instanceof NullPointerException);
			assertTrue(expected.getMessage(), expected.getMessage().contains("Migrating the partition "));
			assertTrue(expected.getMessage(), expected.getMessage().endsWith(
					"(step 2.0.0 -> 2.1.0, " + ThrowingMigrator.class.getName() + ")"));
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, registered);
		}
		assertSnapshotsEqual(at200, ExtLibraryModels.snapshot(base));
	}

	private static void assertStep(ModelEvolutionException e, Class<?> migrator) {
		assertTrue(e.getMessage(), e.isStepFailure());
		assertEquals("2.0.0", e.getFromVersion());
		assertEquals("2.1.0", e.getToVersion());
		assertEquals(migrator.getName(), e.getMigratorName());
	}

	/** The 2.0.0 step, failing as a bug in a migrator would. */
	@MigrationLocality(Locality.L1)
	static final class ThrowingMigrator extends ExtLibraryMigratorV2_0_0 {
		@Override
		public EObject upgrade(EObject source, VersionCopier copier, Monitor monitor)
				throws ModelEvolutionException {
			super.upgrade(source, copier, monitor);
			throw new NullPointerException("a bug in the step");
		}
	}

	@Test
	public void undeclaredStepsAreRefusedUnlessTheOptionsSayHowToRunThem() throws Exception {
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V1_0_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_0_0, new UndeclaredV1_0_0());
		try {
			try {
				driver.migrate(base, work, PartitionedMigrationDriver.directorySwap(base), new Options());
				fail("an undeclared step is refused by default");
			} catch (ModelEvolutionException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("declares no @MigrationLocality"));
				assertTrue(expected.getMessage(), expected.getMessage().contains("Options.undeclaredSteps"));
			}
			assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));

			Options options = new Options();
			options.undeclaredSteps = Locality.L1;
			Report report = driver.migrate(base, work, PartitionedMigrationDriver.directorySwap(base), options);
			assertTrue(report.published);
			assertEquals(0, report.verification.problemCount);
			assertEquals(report.passes.toString(), 3, report.passes.size());
			assertTrue(report.passes.get(0), report.passes.get(0).contains("(L1, undeclared)"));
			assertEquals(report.warnings.toString(), 1, report.warnings.size());
			assertTrue(report.warnings.get(0), report.warnings.get(0).contains(UndeclaredV1_0_0.class.getName()));
			for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
				assertTrue(partition.getFileName().toString(), read(partition).contains(ExtLibraryEvolution.V2_2_0));
			}
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_0_0, registered);
		}
	}

	@Test
	public void anUndeclaredStepThatMovesObjectsIsStillCaught() throws Exception {
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		Map<String, byte[]> at200 = ExtLibraryModels.snapshot(base);
		Object registered = IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V2_0_0);
		IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, new UndeclaredBranchDroppingMigrator());
		try {
			Options options = new Options();
			options.undeclaredSteps = Locality.L1;
			try {
				driver.migrate(base, ExtLibraryEvolution.V2_1_0, work,
						PartitionedMigrationDriver.directorySwap(base), options);
				fail("a step that drops child partitions is caught, declared or not");
			} catch (ModelEvolutionException expected) {
				assertTrue(expected.getMessage(),
						expected.getMessage().contains("changed which partitions it contains"));
			}
			assertSnapshotsEqual(at200, ExtLibraryModels.snapshot(base));
			// Run as L0, the 2.0.0 step, which reads books in other partitions, is stopped at its first such read.
			// Without the branch dropping, which the structure check would catch first in the root's partition.
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, new UndeclaredMigratorV2_0_0());
			options.undeclaredSteps = Locality.L0;
			try {
				driver.migrate(base, ExtLibraryEvolution.V2_1_0, work,
						PartitionedMigrationDriver.directorySwap(base), options);
				fail("an L0 step that reads another partition is caught");
			} catch (ModelEvolutionException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("has no neighbour reader"));
			}
		} finally {
			IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V2_0_0, registered);
		}
		assertSnapshotsEqual(at200, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void undeclaredStepsCannotRunAsL2OrL3() throws Exception {
		for (Locality locality : new Locality[] { Locality.L2, Locality.L3 }) {
			try {
				PartitionedMigrationDriver.planPasses(Collections.<CopierMigrator>emptyList(), locality);
				fail(locality + " is not a locality the out-of-core path runs");
			} catch (IllegalArgumentException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("L0 or L1"));
			}
		}
	}

	/** The 1.0.0 step, declaring nothing: the annotation is not inherited. */
	public static final class UndeclaredV1_0_0 extends com.humanfactor.emf.emodel.outofcore.migrator.ExtLibraryMigratorV1_0_0 {
	}

	/** The 2.0.0 step, emptying Library.branches, and declaring nothing. */
	static final class UndeclaredBranchDroppingMigrator extends ExtLibraryMigratorV2_0_0 {
		@Override
		public EObject upgrade(EObject source, VersionCopier copier, Monitor monitor)
				throws ModelEvolutionException {
			EObject migrated = super.upgrade(source, copier, monitor);
			org.eclipse.emf.ecore.EStructuralFeature branches = migrated.eClass().getEStructuralFeature("branches");
			if (branches != null) {
				((org.eclipse.emf.ecore.util.InternalEList<?>) migrated.eGet(branches, false)).clear();
			}
			return migrated;
		}
	}

	/** The 2.0.0 step, declaring no locality. */
	static final class UndeclaredMigratorV2_0_0 extends ExtLibraryMigratorV2_0_0 {
	}

	/** A step that moves objects between partitions. */
	@MigrationLocality(Locality.L2)
	static final class MovingMigrator extends CopierMigrator {
		MovingMigrator() {
			super("urn:a", "urn:b");
		}

		@Override
		public VersionCopier createCopier(EModel targetEModel) {
			return null;
		}
	}

	/** The 2.0.0 step, but it empties Library.branches, dropping every branch partition from its parent. */
	@MigrationLocality(Locality.L1)
	static final class BranchDroppingMigrator extends ExtLibraryMigratorV2_0_0 {
		@Override
		public EObject upgrade(EObject source, VersionCopier copier, Monitor monitor)
				throws ModelEvolutionException {
			EObject migrated = super.upgrade(source, copier, monitor);
			org.eclipse.emf.ecore.EStructuralFeature branches = migrated.eClass().getEStructuralFeature("branches");
			if (branches != null) {
				((org.eclipse.emf.ecore.util.InternalEList<?>) migrated.eGet(branches, false)).clear();
			}
			return migrated;
		}
	}

	/** The 2.0.0 step, but it drops the ID of the first book it copies. */
	@MigrationLocality(Locality.L1)
	static final class IdLosingMigrator extends ExtLibraryMigratorV2_0_0 {
		@Override
		public EObject upgrade(EObject source, VersionCopier copier, Monitor monitor)
				throws ModelEvolutionException {
			EObject migrated = super.upgrade(source, copier, monitor);
			XMLResource resource = (XMLResource) migrated.eResource();
			for (java.util.Iterator<EObject> it = migrated.eAllContents(); it.hasNext();) {
				EObject object = it.next();
				if ("Book".equals(object.eClass().getName()) && !object.eIsProxy()) {
					resource.setID(object, null);
					break;
				}
			}
			return migrated;
		}
	}
}
