package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertSnapshotsEqual;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedUpgradeCli;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator;

/** {@link PartitionedUpgradeCli}: partitioning, migrating, a dry run, and its exit codes. */
public class OutOfCoreCliTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

	@Test
	public void itPartitionsAOneFileModelThenMigratesIt() throws Exception {
		Path monolith = temp.getRoot().toPath().resolve("library.xmi");
		ExtLibraryModels.writeMonolith(monolith, LibraryDataGenerator.Config.scale(5, 4), false);
		Path model = temp.getRoot().toPath().resolve("model");

		int exit = run("--configurer", ExtLibraryUpgradeConfigurer.class.getName(), "--model", model.toString(),
				"--partition", monolith.toString(), "--fragment-on", "Library.branches", "--measure-heap");

		assertEquals(output(), PartitionedUpgradeCli.EXIT_OK, exit);
		assertTrue(output(), output().contains("Partitioned " + monolith + " into " + model + ": 5 partitions"));
		assertTrue(output(), output().contains("from 1.0.0 to 2.1.0"));
		assertTrue(output(), output().contains("verified: "));
		assertTrue(output(), output().contains("peak heap: "));
		assertTrue(output(), output().endsWith("Published." + System.lineSeparator()));
		for (Path partition : PartitionedMigrationDriver.listPartitions(model)) {
			assertTrue(read(partition).contains(ExtLibraryEvolution.V2_1_0));
		}
		assertFalse("the default work directory is removed", Files.exists(model.resolveSibling("model.work")));
	}

	@Test
	public void aDryRunPublishesNothing() throws Exception {
		Path model = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(model, 5, 3);
		Map<String, byte[]> before = ExtLibraryModels.snapshot(model);
		int exit = run("--configurer", ExtLibraryUpgradeConfigurer.class.getName(), "--model", model.toString(),
				"--target", ExtLibraryEvolution.V2_0_0, "--dry-run");
		assertEquals(output(), PartitionedUpgradeCli.EXIT_OK, exit);
		assertTrue(output(), output().contains("Dry run: migrated 4 partitions from 1.0.0 to 2.0.0"));
		assertTrue(output(), output().contains("Nothing was published."));
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(model));
	}

	@Test
	public void aFailedMigrationExitsOneAndChangesNothing() throws Exception {
		Path model = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(model, 5, 3);
		Map<String, byte[]> before = ExtLibraryModels.snapshot(model);
		int exit = run("--configurer", ExtLibraryUpgradeConfigurer.class.getName(), "--model", model.toString(),
				"--max-bytes", "1k");
		assertEquals(output(), PartitionedUpgradeCli.EXIT_FAILED, exit);
		assertTrue(output(), output().contains("over the budget"));
		assertTrue(output(), output().contains("run again with --resume"));
		assertSnapshotsEqual(before, ExtLibraryModels.snapshot(model));
	}

	@Test
	public void usageErrorsExitTwo() throws Exception {
		assertEquals(PartitionedUpgradeCli.EXIT_USAGE, run("--configurer", ExtLibraryUpgradeConfigurer.class.getName()));
		assertTrue(output(), output().contains("--model is required"));
		assertEquals(PartitionedUpgradeCli.EXIT_USAGE, run("--configurer", "no.such.Configurer", "--model", "x"));
		assertTrue(output(), output().contains("could not load the configurer no.such.Configurer"));
		assertEquals(PartitionedUpgradeCli.EXIT_USAGE,
				run("--configurer", ExtLibraryUpgradeConfigurer.class.getName(), "--model", "x", "--partition-only"));
		assertEquals(PartitionedUpgradeCli.EXIT_USAGE, run("--configurer", ExtLibraryUpgradeConfigurer.class.getName(),
				"--model", "x", "--undeclared-steps", "L2"));
		assertTrue(output(), output().contains("--undeclared-steps must be L0 or L1, not L2"));
	}

	@Test
	public void undeclaredStepsRunAtTheLocalityGiven() throws Exception {
		Path base = temp.getRoot().toPath().resolve("undeclared");
		ExtLibraryModels.generate(base, 7, 3);
		Object registered = com.humanfactor.emf.emodel.registry.IMigrator.Registry.INSTANCE.get(ExtLibraryEvolution.V1_0_0);
		com.humanfactor.emf.emodel.registry.IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_0_0,
				new OutOfCoreDriverTest.UndeclaredV1_0_0());
		try {
			assertEquals(output(), PartitionedUpgradeCli.EXIT_FAILED, run("--configurer",
					ExtLibraryUpgradeConfigurer.class.getName(), "--model", base.toString()));
			assertTrue(output(), output().contains("--undeclared-steps"));
			assertEquals(output(), PartitionedUpgradeCli.EXIT_OK, run("--configurer",
					ExtLibraryUpgradeConfigurer.class.getName(), "--model", base.toString(), "--undeclared-steps", "l1"));
			assertTrue(output(), output().contains("declares no @MigrationLocality and runs as L1"));
		} finally {
			com.humanfactor.emf.emodel.registry.IMigrator.Registry.INSTANCE.put(ExtLibraryEvolution.V1_0_0, registered);
		}
	}

	private int run(String... argv) {
		bytes.reset();
		return PartitionedUpgradeCli.execute(argv, new PrintStream(bytes, true));
	}

	private String output() {
		return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
	}

	private static String read(Path file) throws java.io.IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}
}
