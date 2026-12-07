package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertDumpsEqual;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSnapshotsEqual;
import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.copy;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.TreeSet;

import org.eclipse.emf.common.util.URI;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.DirectorySwap.Recovery;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.partitioning.concurrency.ConflictException;
import com.humanfactor.emf.partitioning.store.InMemoryS3Api;
import com.humanfactor.emf.partitioning.store.S3Api;
import com.humanfactor.emf.partitioning.store.S3ManifestCommit;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;
import com.humanfactor.emf.emodel.partitioning.DirectorySwap;

/**
 * Real failures, not injected exceptions (the design's §10.2, item 4): a migration process killed at a partition
 * boundary and at an arbitrary moment, then resumed; a process halted between the two renames of a directory swap
 * and after them, then recovered; a corrupt partition; and publishing to Tessera's object store, alone and against
 * a concurrent commit that wins the manifest's compare-and-set.
 */
public class OutOfCoreFailureTest {

	private static final long SEED = 5;
	private static final int SCALE = 10;
	/** Every partition staged once in each of the chain's two passes. */
	private static final int STAGINGS = 2 * (SCALE + 1);
	private static final String HEAP = "256m";
	private static final String TARGET = ExtLibraryEvolution.V2_1_0;

	@ClassRule
	public static TemporaryFolder shared = new TemporaryFolder();

	/** The generated model, at 1.0.0, which each test copies. */
	private static Path original;
	/** The full-DOM engine's 2.1.0 result for it. */
	private static List<String> expected;

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final PartitionedMigrationDriver driver = ExtLibraryEvolution.get().driver();

	@BeforeClass
	public static void generate() throws Exception {
		original = shared.getRoot().toPath().resolve("original");
		ExtLibraryModels.generate(original, SEED, SCALE);
		Path reference = copy(original, shared.getRoot().toPath().resolve("reference"));
		expected = ExtLibraryModels.dump(ExtLibraryModels
				.allObjects(Collections.singletonList(ExtLibraryModels.migrateFullDom(reference, TARGET))));
	}

	@Test
	public void aProcessKilledAtAPartitionBoundaryResumesFromItsJournal() throws Exception {
		Random random = new Random(SEED);
		for (int round = 0; round < 3; round++) {
			int k = 1 + random.nextInt(STAGINGS - 1);
			Path base = copy(original, temp.newFolder().toPath().resolve("model"));
			Path work = base.resolveSibling("work");
			Map<String, byte[]> before = ExtLibraryModels.snapshot(base);

			// It stops after staging its kth partition (journal written) and is killed there.
			ForkedProbe.Result killed = ForkedProbe.run(HEAP,
					Collections.singletonList("cambium.outofcore.pauseAfter=" + k),
					line -> line.startsWith("PROGRESS ") && line.split(" ")[2].equals(Integer.toString(k)),
					"outofcore", base.toString(), work.toString(), TARGET);
			assertTrue("killed after " + k + ":\n" + killed.output, killed.killed);
			assertNotEquals(0, killed.exitCode);
			assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));

			Options resume = new Options();
			resume.resume = true;
			Report report = driver.migrate(base, TARGET, work, PartitionedMigrationDriver.directorySwap(base), resume);
			assertEquals("killed after " + k, k, report.partitionsSkippedOnResume);
			assertEquals(STAGINGS, report.partitionsSkippedOnResume + report.partitionsMigrated);
			assertMigrated(base);
		}
	}

	@Test
	public void aProcessKilledAtAnyMomentResumes() throws Exception {
		Random random = new Random(SEED + 1);
		for (int round = 0; round < 3; round++) {
			int k = 1 + random.nextInt(STAGINGS - 1);
			Path base = copy(original, temp.newFolder().toPath().resolve("model"));
			Path work = base.resolveSibling("work");
			// No pause: killed while it carries on, perhaps half way through writing a partition or the journal.
			ForkedProbe.Result killed = ForkedProbe.run(HEAP,
					Collections.singletonList("cambium.outofcore.progress=true"),
					line -> line.startsWith("PROGRESS ") && Integer.parseInt(line.split(" ")[2]) >= k, "outofcore",
					base.toString(), work.toString(), TARGET);
			System.out.println("[out-of-core failure] killed at or after staging " + k + ": exit " + killed.exitCode);

			Options resume = new Options();
			resume.resume = true;
			driver.migrate(base, TARGET, work, PartitionedMigrationDriver.directorySwap(base), resume);
			assertMigrated(base);
			assertFalse(Files.exists(work));
		}
	}

	@Test
	public void aProcessThatDiesBetweenTheRenamesIsRolledBackAndPublishesOnResume() throws Exception {
		Path base = copy(original, temp.getRoot().toPath().resolve("model"));
		Path work = temp.getRoot().toPath().resolve("work");
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);

		ForkedProbe.Result halted = ForkedProbe.run(HEAP,
				Collections.singletonList("cambium.outofcore.halt=between-renames"), "outofcore", base.toString(),
				work.toString(), TARGET);
		assertEquals(halted.output, OutOfCoreHeapProbe.HALTED, halted.exitCode);
		// The live partitions were moved aside and nothing replaced them: the model is not there to read.
		assertFalse(Files.exists(base.resolve("partitions")));
		assertTrue(Files.exists(base.resolve("partitions.previous")));

		assertEquals(Recovery.ROLLED_BACK, PartitionedMigrationDriver.recover(base));
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
		assertEquals(Recovery.NONE, PartitionedMigrationDriver.recover(base));

		// The staged work survived, so resuming only publishes.
		Options resume = new Options();
		resume.resume = true;
		Report report = driver.migrate(base, TARGET, work, PartitionedMigrationDriver.directorySwap(base), resume);
		assertEquals(STAGINGS, report.partitionsSkippedOnResume);
		assertEquals(0, report.partitionsMigrated);
		assertMigrated(base);
	}

	@Test
	public void aProcessThatDiesAfterTheRenamesIsCompleted() throws Exception {
		Path base = copy(original, temp.getRoot().toPath().resolve("model"));
		Path work = temp.getRoot().toPath().resolve("work");

		ForkedProbe.Result halted = ForkedProbe.run(HEAP, Collections.singletonList("cambium.outofcore.halt=after-swap"),
				"outofcore", base.toString(), work.toString(), TARGET);
		assertEquals(halted.output, OutOfCoreHeapProbe.HALTED, halted.exitCode);
		assertTrue(Files.exists(base.resolve("partitions")));
		assertTrue(Files.exists(base.resolve("partitions.previous")));

		assertEquals(Recovery.COMPLETED, PartitionedMigrationDriver.recover(base));
		assertFalse(Files.exists(base.resolve("partitions.previous")));
		assertMigrated(base);

		// A second run finds the model at its target: nothing to do, and the stale work is cleared.
		assertTrue(Files.exists(work));
		Report report = driver.migrate(base, TARGET, work, PartitionedMigrationDriver.directorySwap(base),
				new Options());
		assertEquals(Collections.emptyList(), report.passes);
		assertFalse(Files.exists(work));
		assertMigrated(base);
	}

	@Test
	public void aCorruptPartitionFailsTheRunNamingItAndChangesNothing() throws Exception {
		Path base = copy(original, temp.getRoot().toPath().resolve("model"));
		List<Path> partitions = PartitionedMigrationDriver.listPartitions(base);
		Path corrupt = partitions.get(partitions.size() / 2);
		byte[] bytes = Files.readAllBytes(corrupt);
		Files.write(corrupt, Arrays.copyOf(bytes, bytes.length / 2)); // a torn write
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		String name = corrupt.getFileName().toString();

		try {
			driver.migrate(base, TARGET, temp.getRoot().toPath().resolve("work"),
					PartitionedMigrationDriver.directorySwap(base), new Options());
			fail("A corrupt partition must fail the run");
		} catch (IOException | ModelEvolutionException | RuntimeException expected) {
			// IOException if the driver reaches the corrupt partition first; ModelEvolutionException if an L1 step
			// reads it first, from another partition (the order depends on the generated IDs).
			assertTrue(expected.toString(), expected.getMessage().contains(name));
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));

		PartitionVerifier.Result checked = ExtLibraryModels.oracle().check(base, temp.getRoot().toPath().resolve("spill"));
		assertTrue(checked.problems.toString(),
				checked.problems.stream().anyMatch(p -> p.startsWith("cannot read partition " + name)));
	}

	@Test
	public void publishingToTheObjectStoreGivesTheSameFilesAsTheDirectorySwap() throws Exception {
		Path swapped = copy(original, temp.getRoot().toPath().resolve("swapped"));
		driver.migrate(swapped, TARGET, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(swapped), new Options());
		Map<String, byte[]> files = ExtLibraryModels.snapshot(swapped);

		Path base = copy(original, temp.getRoot().toPath().resolve("model"));
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		InMemoryS3Api s3 = new InMemoryS3Api("models");
		S3ManifestCommit store = new S3ManifestCommit(s3, "library");
		driver.migrate(base, TARGET, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.manifestCommit(store), new Options());

		assertEquals(files.keySet(), new TreeSet<String>(store.enumeratePartitions()));
		for (Map.Entry<String, byte[]> file : files.entrySet()) {
			assertArrayEquals(file.getKey(), file.getValue(), store.read(file.getKey()));
		}
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
	}

	@Test
	public void aCommitThatLosesTheManifestsCompareAndSetPublishesNothing() throws Exception {
		Path base = copy(original, temp.getRoot().toPath().resolve("model"));
		Path work = temp.getRoot().toPath().resolve("work");
		Map<String, byte[]> before = ExtLibraryModels.snapshot(base);
		InMemoryS3Api s3 = new InMemoryS3Api("models");
		byte[] rival = "<rival/>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
		// Another writer commits to the same manifest while this run is uploading its partitions.
		S3Api racing = new RacingS3Api(s3, () -> {
			S3ManifestCommit other = new S3ManifestCommit(s3, "library");
			other.stage(URI.createURI("rival.xmi"), rival);
			other.commit();
		});
		try {
			driver.migrate(base, TARGET, work, PartitionedMigrationDriver.manifestCommit(new S3ManifestCommit(racing,
					"library")), new Options());
			fail("The losing commit must fail");
		} catch (ConflictException expected) {
			// the manifest changed under it
		}
		S3ManifestCommit reader = new S3ManifestCommit(s3, "library");
		assertEquals(Collections.singleton("rival.xmi"), reader.enumeratePartitions());
		assertArrayEquals(rival, reader.read("rival.xmi"));
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(base));
		assertTrue("the staged work is kept for a retry", Files.exists(work));

		// Retried, it reads the new manifest and commits on top of it, keeping the rival's partition.
		Options resume = new Options();
		resume.resume = true;
		Report report = driver.migrate(base, TARGET, work,
				PartitionedMigrationDriver.manifestCommit(new S3ManifestCommit(s3, "library")), resume);
		assertEquals(STAGINGS, report.partitionsSkippedOnResume);
		TreeSet<String> expectedNames = new TreeSet<String>(before.keySet());
		expectedNames.add("rival.xmi");
		assertEquals(expectedNames, new TreeSet<String>(reader.enumeratePartitions()));
	}

	/** Migrated to 2.1.0 completely: the oracle finds nothing, and it is the full-DOM engine's model. */
	private void assertMigrated(Path base) throws Exception {
		assertOracleClean(base, base.resolveSibling("spill-" + base.getFileName()));
		assertDumpsEqual(expected,
				ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(base))));
	}

	/** An {@link S3Api} that runs {@code rival} once, just before the first object is uploaded. */
	private static final class RacingS3Api implements S3Api {
		private final S3Api delegate;
		private Runnable rival;

		RacingS3Api(S3Api delegate, Runnable rival) {
			this.delegate = delegate;
			this.rival = rival;
		}

		@Override
		public String bucket() {
			return delegate.bucket();
		}

		@Override
		public Optional<String> head(String key) {
			return delegate.head(key);
		}

		@Override
		public byte[] get(String key) {
			return delegate.get(key);
		}

		@Override
		public String put(String key, byte[] content, Precondition precondition) {
			if (rival != null && key.contains("/objects/")) {
				Runnable run = rival;
				rival = null;
				run.run();
			}
			return delegate.put(key, content, precondition);
		}

		@Override
		public void delete(String key) {
			delegate.delete(key);
		}

		@Override
		public List<String> list(String prefix) {
			return delegate.list(prefix);
		}
	}
}
