package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.partitioning.ModelPartitioner;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator;

/**
 * {@link ModelPartitioner}: a model that is one XMI file, without IDs, partitioned for the out-of-core driver,
 * then migrated and checked.
 */
public class OutOfCorePartitionerTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	private final ExtLibraryEvolution extLibrary = ExtLibraryEvolution.get();
	private final PartitionedMigrationDriver driver = extLibrary.driver();

	@Test
	public void aModelWithoutIdsIsPartitionedThenMigrated() throws Exception {
		Path monolith = temp.getRoot().toPath().resolve("library.xmi");
		LibraryDataGenerator.Stats stats = ExtLibraryModels.writeMonolith(monolith,
				LibraryDataGenerator.Config.scale(11, 8), false);
		assertFalse("the file links by path, not ID", read(monolith).contains("xmi:id="));

		Path base = temp.getRoot().toPath().resolve("model");
		ModelPartitioner.Result result = ModelPartitioner.partition(monolith, base, driver.newResourceSet(),
				branches());
		assertEquals(stats.branches() + 1, result.partitions);
		assertEquals(stats.totalObjects(), result.idsAssigned);
		assertEquals(result.partitions, PartitionedMigrationDriver.listPartitions(base).size());

		Report report = driver.migrate(base, ExtLibraryEvolution.V2_1_0, temp.getRoot().toPath().resolve("work"),
				PartitionedMigrationDriver.directorySwap(base), new Options());
		assertTrue(report.published);
		assertOracleClean(base, temp.getRoot().toPath().resolve("spill"));
	}

	@Test
	public void itRefusesABaseThatAlreadyHoldsPartitions() throws Exception {
		Path base = temp.getRoot().toPath().resolve("model");
		ExtLibraryModels.generate(base, 3, 2);
		Path monolith = temp.getRoot().toPath().resolve("library.xmi");
		ExtLibraryModels.writeMonolith(monolith, LibraryDataGenerator.Config.scale(3, 2));
		try {
			ModelPartitioner.partition(monolith, base, driver.newResourceSet(), branches());
			fail("A base that already holds partitions must be refused");
		} catch (IOException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("already holds partitions"));
		}
	}

	private EReference branches() {
		EClass library = (EClass) extLibrary.getEPackage(ExtLibraryEvolution.V1_0_0).getEClassifier("Library");
		return (EReference) library.getEStructuralFeature("branches");
	}

	private static String read(Path file) throws IOException {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}
}
