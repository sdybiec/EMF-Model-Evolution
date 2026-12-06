package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSameAsFullDom;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.copy;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator.Config;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/**
 * The whole chain, 1.0.0 → 2.1.0 in two passes (an L1 step, an L0 step, then an L1 step that reads its
 * neighbours at 2.0.0, from the first pass's output), over models of different shapes: the design's §10.2,
 * item 3. Each is checked against the full-DOM engine and by the partition-by-partition oracle, whose fingerprint
 * must be the same before and after, less what the chain changes.
 */
@RunWith(Parameterized.class)
public class OutOfCoreShapeTest {

	private static final long SEED = 7;

	@Parameters(name = "{0}")
	public static Collection<Object[]> shapes() {
		// Config(seed, branches, systemWriters, writersPerBranch, booksPerBranch, borrowersPerBranch,
		// loansPerBranch, crossPartitionProbability, skew)
		return Arrays.asList(new Object[][] {
				{ "balanced", Config.scale(SEED, 8), false },
				{ "no cross-partition references", new Config(SEED, 8, 20, 8, 40, 15, 25, 0.0, 1.6), false },
				{ "every reference crosses", new Config(SEED, 8, 20, 8, 40, 15, 25, 1.0, 1.6), true },
				// No branch-local writers: one system writer, in the root, writes every book, so the root holds an
				// href to every book in the model (Writer.books, the opposite of Book.author): the hub of §10.1.
				{ "one writer in the root writes every book", new Config(SEED, 8, 1, 0, 40, 15, 25, 0.0, 1.0), true },
				{ "a hot head (skew 4)", new Config(SEED, 8, 20, 8, 40, 15, 25, 0.5, 4.0), false },
				{ "one branch", new Config(SEED, 1, 20, 8, 40, 15, 25, 0.2, 1.6), false },
				{ "many tiny branches", new Config(SEED, 60, 2, 1, 2, 1, 1, 0.5, 1.6), true } });
	}

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final String shape;
	private final Config config;
	private final boolean rootIsTheHub;

	public OutOfCoreShapeTest(String shape, Config config, boolean rootIsTheHub) {
		this.shape = shape;
		this.config = config;
		this.rootIsTheHub = rootIsTheHub;
	}

	@Test
	public void theWholeChainMigratesOutOfCore() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.Generated generated = ExtLibraryModels.generate(base, config,
				ExtLibraryModels.Granularity.BRANCHES);
		Path reference = copy(base, temp.getRoot().toPath().resolve("reference"));
		PartitionVerifier.Result before = assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertEquals(config.branches() + 1, before.partitions);
		assertEquals(generated.stats.totalObjects(), before.objects);

		Report report = ExtLibraryEvolution.get().driver().migrate(base,
				ExtLibraryEvolution.V2_1_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		System.out.println("[out-of-core shapes] " + shape + ": " + generated.stats + "; " + report);

		// Two passes: the second L1 step reads its neighbours at 2.0.0, which only a finished first pass provides.
		assertEquals(Arrays.asList("1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0)", "2.0.0 -> 2.1.0 (L1)"), report.passes);
		assertEquals(2 * (config.branches() + 1), report.partitionsMigrated);
		assertEquals(1, report.maxResourcesPerPartition);

		PartitionVerifier.Result after = assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
		assertEquals(before.objects, after.objects);
		assertEquals(before.crossPartitionLinks, after.crossPartitionLinks);
		// The joins checked every loan's bookTitle and every book's authorName, wherever the book or author was.
		assertEquals(generated.stats.loans() + generated.stats.books(), after.joinsChecked);
		List<String> changed = ExtLibraryModels.versionIndependent(before.fingerprint)
				.differences(ExtLibraryModels.versionIndependent(after.fingerprint));
		assertEquals("only what the chain changes may change", java.util.Collections.emptyList(), changed);
		if (rootIsTheHub) {
			assertEquals(generated.rootPartitionId, root(after.busiestPartition, base));
		}

		assertSameAsFullDom(reference, ExtLibraryEvolution.V2_1_0, base);
	}

	/** The ID of the root of the partition in {@code file}. */
	private static String root(String file, Path base) throws Exception {
		org.eclipse.emf.ecore.resource.Resource resource = ExtLibraryEvolution.get().newResourceSet().getResource(
				org.eclipse.emf.common.util.URI.createFileURI(base.resolve("partitions").resolve(file)
						.toAbsolutePath().toString()),
				true);
		String id = ExtLibraryModels.id(resource.getContents().get(0));
		assertTrue(file, id != null);
		return id;
	}
}
