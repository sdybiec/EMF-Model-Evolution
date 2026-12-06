package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertDumpsEqual;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSameAsFullDom;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSnapshotsEqual;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.store.LocalManifestCommit;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;

/**
 * Out-of-core migration (the {@code emodel-partitioning} module; docs/EModel-Out-of-Core-Migration-Design.md): a
 * Tessera-partitioned ExtLibrary model migrated 1.0.0 → 1.1.0 (L1) → 2.0.0 (L0) one partition at a time, checked
 * against the stock
 * full-DOM engine on the same model. The bounded-memory check, which needs forked JVMs, is in
 * {@link OutOfCoreHeapTest}.
 */
public class OutOfCoreMigrationTest {

	private static final long SEED = 42;
	private static final int SCALE = 12;
	private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final PartitionedMigrationDriver driver = extLibrary.driver();

	@Test
	public void theClasspathTrickGivesTesseraCambiumsSchema() throws IOException {
		byte[] shadow;
		byte[] versioned;
		try (InputStream a = getClass().getResourceAsStream("/extlibrary.ecore");
				InputStream b = getClass()
						.getResourceAsStream("/outofcore/model/www.humanfactor.com/ExtLibrary/1.0.0/extlibrary.ecore")) {
			shadow = a.readAllBytes();
			versioned = b.readAllBytes();
		}
		assertArrayEquals("The classpath-root extlibrary.ecore must be ExtLibrary 1.0.0, byte for byte", versioned,
				shadow);
		assertEquals(ExtLibraryEvolution.V1_0_0,
				new com.humanfactor.emf.partitioning.workload.ExtendedLibraryMetamodel().pkg.getNsURI());
	}

	@Test
	public void theChainIsOnePassAndUndeclaredStepsAreRefused() throws Exception {
		List<CopierMigrator> chain = extLibrary.chain(ExtLibraryEvolution.V1_0_0, ExtLibraryEvolution.V2_0_0);
		assertEquals(2, chain.size());
		// L1 then L0: one pass, the L1 step first, so it reads its neighbours at its own source version.
		assertEquals(1, PartitionedMigrationDriver.planPasses(chain).size());
		// L0 then L1: the L1 step needs its neighbours at 1.1.0, which only a finished first pass provides.
		assertEquals(2, PartitionedMigrationDriver.planPasses(Arrays.asList(chain.get(1), chain.get(0))).size());
		try {
			PartitionedMigrationDriver.planPasses(Collections.<CopierMigrator>singletonList(new UndeclaredMigrator()));
			fail("An undeclared step must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("declares no @MigrationLocality"));
		}
		try {
			PartitionedMigrationDriver.planPasses(Collections.<CopierMigrator>singletonList(new GlobalMigrator()));
			fail("An L3 step must be refused");
		} catch (ModelEvolutionException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("is L3"));
		}
	}

	@Test
	public void outOfCoreMatchesTheFullDomEngine() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.Generated generated = ExtLibraryModels.generate(base, SEED, SCALE);
		Path reference = copyOf(base, "reference");
		Map<String, List<String>> hrefsBefore = ExtLibraryModels.hrefs(ExtLibraryModels.snapshot(base));
		int partitions = PartitionedMigrationDriver.listPartitions(base).size();
		assertEquals(SCALE + 1, partitions);
		assertEquals("partition ids are distinct ignoring case (one file each on Windows and macOS)", partitions,
				ExtLibraryModels.snapshot(base).keySet().stream().map(name -> name.toLowerCase(java.util.Locale.ROOT))
						.distinct().count());

		Options options = new Options();
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), options);
		System.out.println("[out-of-core] scale " + SCALE + ": " + generated.stats + "; " + report);

		// One pass, every partition migrated, each in a resource set that loaded only that partition.
		assertEquals(Collections.singletonList("1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0)"), report.passes);
		assertEquals(partitions, report.partitionsMigrated);
		assertEquals(1, report.maxResourcesPerPartition);
		assertTrue("cross-partition proxies were translated", report.proxiesTranslated > 0);
		assertTrue("the L1 step read books in other partitions", report.neighbourReads > 0);
		assertTrue("neighbours stayed within the budget: " + report.maxNeighboursResident,
				report.maxNeighboursResident <= options.neighbourBudget);
		assertFalse(Files.exists(temp.getRoot().toPath().resolve("work")));

		// Every cross-partition link is written exactly as before (including each branch's href to its parent,
		// which loading the whole model would rebuild and so hide), and no partition still names an old version.
		Map<String, byte[]> after = ExtLibraryModels.snapshot(base);
		assertEquals(hrefsBefore, ExtLibraryModels.hrefs(after));
		for (Map.Entry<String, byte[]> file : after.entrySet()) {
			String xml = new String(file.getValue(), StandardCharsets.UTF_8);
			assertTrue(file.getKey(), xml.contains(ExtLibraryEvolution.V2_0_0));
			assertFalse(file.getKey(), xml.contains(ExtLibraryEvolution.V1_0_0));
			assertFalse(file.getKey(), xml.contains(ExtLibraryEvolution.V1_1_0));
		}

		// Loaded whole, the migrated model is intact: every proxy resolves, IDs are unique, opposites agree.
		ResourceSet migrated = ExtLibraryModels.loadAll(base);
		assertEquals(partitions, migrated.getResources().size());
		List<EObject> outOfCore = ExtLibraryModels.allObjects(migrated);
		assertEquals(Collections.emptyList(), ExtLibraryModels.integrityProblems(migrated, outOfCore));
		assertEquals(generated.stats.totalObjects(), outOfCore.size());

		// It is the model the stock full-DOM engine produces from the same files: same IDs, values and links.
		EObject fullDomRoot = ExtLibraryModels.migrateFullDom(reference, ExtLibraryEvolution.V2_0_0);
		List<EObject> fullDom = ExtLibraryModels.allObjects(Collections.singletonList(fullDomRoot));
		assertEquals(ExtLibraryModels.census(fullDom), ExtLibraryModels.census(outOfCore));
		assertDumpsEqual(ExtLibraryModels.dump(fullDom), ExtLibraryModels.dump(outOfCore));

		// And the step's semantics hold.
		int loans = 0;
		for (EObject object : outOfCore) {
			String type = object.eClass().getName();
			if ("Loan".equals(type)) {
				loans++;
				EObject book = (EObject) get(object, "item");
				assertEquals(get(book, "title"), get(object, "bookTitle"));
				assertEquals((int) (((Long) get(object, "dueDate") - (Long) get(object, "checkoutDate")) / DAY_MILLIS),
						get(object, "durationDays"));
			} else if ("Book".equals(type)) {
				assertNotNull(object.eClass().getEStructuralFeature("pageCount"));
			}
		}
		assertEquals(generated.stats.loans(), loans);

		// Tessera opens the migrated model as its own: same sidecars, same layout.
		assertTesseraReads(base, generated.rootPartitionId, outOfCore.size());
	}

	@Test
	public void readingNeighboursThroughAPlainLruResourceSetGivesTheSameModel() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, 6);
		Path reference = copyOf(base, "reference");
		Options options = new Options();
		options.lruReader = true;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), options);
		assertTrue(report.neighbourReads > 0);
		List<EObject> migrated = ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(base));
		List<EObject> fullDom = ExtLibraryModels.allObjects(Collections
				.singletonList(ExtLibraryModels.migrateFullDom(reference, ExtLibraryEvolution.V2_0_0)));
		assertDumpsEqual(ExtLibraryModels.dump(fullDom), ExtLibraryModels.dump(migrated));
	}

	@Test
	public void aFailedRunLeavesTheModelUntouched() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, 6);
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		Path work = temp.getRoot().toPath().resolve("work");
		Options options = failingAfter(3);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					options);
			fail("The injected failure must surface");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().startsWith("Injected failure"));
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
		PartitionedMigrationDriver.abort(work);
		assertFalse(Files.exists(work));
	}

	@Test
	public void anInterruptedRunResumes() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, 6);
		Path reference = copyOf(base, "reference");
		int partitions = PartitionedMigrationDriver.listPartitions(base).size();
		Path work = temp.getRoot().toPath().resolve("work");
		Options options = failingAfter(3);
		try {
			driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
					options);
			fail("The injected failure must surface");
		} catch (IllegalStateException expected) {
			// interrupted after three partitions
		}
		Options resume = new Options();
		resume.resume = true;
		Report report = driver.migrate(base, ExtLibraryEvolution.V2_0_0, work,
				PartitionedMigrationDriver.directorySwap(base), resume);
		assertEquals(3, report.partitionsSkippedOnResume);
		assertEquals(partitions - 3, report.partitionsMigrated);

		List<EObject> resumed = ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(base));
		List<EObject> fullDom = ExtLibraryModels.allObjects(Collections
				.singletonList(ExtLibraryModels.migrateFullDom(reference, ExtLibraryEvolution.V2_0_0)));
		assertDumpsEqual(ExtLibraryModels.dump(fullDom), ExtLibraryModels.dump(resumed));
	}

	@Test
	public void aReferenceTypedByASuperclassKeepsItsXsiTypeAndLosesItsOldVersion() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, 6);
		Path work = temp.getRoot().toPath().resolve("work");
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		// Book.recommendedBy is typed by the abstract Person and holds Borrowers in other partitions, so each href
		// carries an xsi:type naming Borrower's class, and with it, through the prefix, its package and version.
		int recommended = ExtLibraryModels.recommendAcrossPartitions(base, SEED, 0.3);
		assertTrue(recommended > 10);
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		Map<String, List<String>> hrefsBefore = ExtLibraryModels.hrefs(before);
		long typed = hrefsBefore.values().stream().flatMap(List::stream)
				.filter(href -> href.startsWith("<recommendedBy xsi:type=\"extlib:Borrower\" href=")).count();
		assertEquals(recommended, typed);
		Path reference = copyOf(base, "reference");

		driver.migrate(base, ExtLibraryEvolution.V2_1_0, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());

		// The translated proxy is a 2.1.0 Borrower: the href and its xsi:type are written as before, and the
		// prefix now names 2.1.0. An untranslated one would declare a second prefix for 2.0.0.
		Map<String, byte[]> after = ExtLibraryModels.snapshot(base);
		assertEquals(hrefsBefore, ExtLibraryModels.hrefs(after));
		for (Map.Entry<String, byte[]> file : after.entrySet()) {
			String xml = new String(file.getValue(), StandardCharsets.UTF_8);
			assertTrue(file.getKey(), xml.contains(ExtLibraryEvolution.V2_1_0));
			assertFalse(file.getKey(), xml.contains(ExtLibraryEvolution.V2_0_0));
		}
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_1_0, base);
	}

	@Test
	public void aManifestCommitPublishesEveryPartitionAtOnce() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, SEED, 4);
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		LocalManifestCommit store = new LocalManifestCommit(temp.getRoot().toPath().resolve("store"));
		driver.migrate(base, ExtLibraryEvolution.V2_0_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.manifestCommit(store), new Options());
		assertEquals(before.keySet(), new TreeSet<String>(store.enumeratePartitions()));
		for (String name : before.keySet()) {
			String xml = new String(store.read(name), StandardCharsets.UTF_8);
			assertTrue(name, xml.contains(ExtLibraryEvolution.V2_0_0));
		}
		// Published to the store, not in place.
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
	}

	private static void assertTesseraReads(Path base, String rootId, int objects) {
		DefaultPartitionManager manager = new DefaultPartitionManager(
				URI.createFileURI(base.toAbsolutePath().toString()));
		EPackage v2 = ExtLibraryEvolution.get().getEPackage(ExtLibraryEvolution.V2_0_0);
		manager.resourceSet().getPackageRegistry().put(v2.getNsURI(), v2);
		EObject root = manager.attachModel(rootId).root();
		assertEquals(ExtLibraryEvolution.V2_0_0, root.eClass().getEPackage().getNsURI());
		EcoreUtil.resolveAll(manager.resourceSet());
		assertEquals(objects, ExtLibraryModels.allObjects(Collections.singletonList(root)).size());
	}

	private static Object get(EObject object, String feature) {
		return object.eGet(object.eClass().getEStructuralFeature(feature));
	}

	/** Options whose progress callback fails the run once {@code partitions} partitions are staged. */
	static Options failingAfter(int partitions) {
		Options options = new Options();
		options.progress = (pass, partition, migrated) -> {
			if (migrated >= partitions) {
				throw new IllegalStateException("Injected failure after " + migrated + " partitions");
			}
		};
		return options;
	}

	private Path copyOf(Path base, String name) throws IOException {
		return OutOfCoreAssertions.copy(base, temp.getRoot().toPath().resolve(name));
	}

	/** A step with no locality declaration. */
	static final class UndeclaredMigrator extends CopierMigrator {
		UndeclaredMigrator() {
			super("urn:a", "urn:b");
		}

		@Override
		public VersionCopier createCopier(EModel targetEModel) {
			return null;
		}
	}

	/** A global step. */
	@MigrationLocality(Locality.L3)
	static final class GlobalMigrator extends CopierMigrator {
		GlobalMigrator() {
			super("urn:a", "urn:b");
		}

		@Override
		public VersionCopier createCopier(EModel targetEModel) {
			return null;
		}
	}
}
