package com.humanfactor.emf.emodel.outofcore;

import static com.humanfactor.emf.emodel.outofcore.OutOfCoreAssertions.assertOracleClean;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.humanfactor.emf.emodel.outofcore.ExtLibraryModels.Granularity;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Options;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver.Report;
import com.humanfactor.emf.partitioning.workload.LibraryDataGenerator;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/**
 * A metamorphic check, which needs no full-DOM run (the design's §10.2, item 2): one model partitioned three ways
 * (whole, per branch, and per branch and per loan) must migrate to the same objects, values and links, as the
 * partition-by-partition oracle's fingerprint sees them. Partitioning per loan puts a partition root under a
 * {@code Library.loans} containment, and both ends of every {@code Loan.borrower}/{@code Borrower.loans} pair in
 * different partitions.
 */
public class OutOfCoreMetamorphicTest {

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	@Test
	public void theSameModelPartitionedThreeWaysMigratesToTheSameModel() throws Exception {
		Path monolith = temp.getRoot().toPath().resolve("source.xmi");
		LibraryDataGenerator.Stats stats = ExtLibraryModels.writeMonolith(monolith,
				LibraryDataGenerator.Config.scale(11, 6));
		Map<Granularity, PartitionVerifier.Result> before = new EnumMap<Granularity, PartitionVerifier.Result>(
				Granularity.class);
		Map<Granularity, PartitionVerifier.Result> after = new EnumMap<Granularity, PartitionVerifier.Result>(
				Granularity.class);
		for (Granularity granularity : Granularity.values()) {
			Path base = temp.getRoot().toPath().resolve(granularity.name());
			Path spill = temp.getRoot().toPath().resolve("spill");
			ExtLibraryModels.partition(monolith, base, granularity);
			before.put(granularity, assertOracleClean(base, spill));
			Report report = ExtLibraryEvolution.get().driver().migrate(base,
					ExtLibraryEvolution.V2_1_0, temp.getRoot().toPath().resolve("work"),
					PartitionedMigrationDriver.directorySwap(base), new Options());
			System.out.println("[out-of-core metamorphic] " + granularity + ": " + report);
			after.put(granularity, assertOracleClean(base, spill));
		}

		assertEquals(1, after.get(Granularity.WHOLE).partitions);
		assertEquals(0, after.get(Granularity.WHOLE).crossPartitionLinks);
		assertEquals(stats.branches() + 1, after.get(Granularity.BRANCHES).partitions);
		assertEquals(stats.branches() + 1 + stats.loans(), after.get(Granularity.BRANCHES_AND_LOANS).partitions);
		assertTrue(after.get(Granularity.BRANCHES_AND_LOANS).crossPartitionLinks > after
				.get(Granularity.BRANCHES).crossPartitionLinks);

		// Where the boundaries fall changes nothing the fingerprint sees, before migration or after.
		for (Granularity granularity : Granularity.values()) {
			assertEquals(stats.totalObjects(), after.get(granularity).objects);
			assertEquals(granularity + " before", Collections.emptyList(), before.get(Granularity.WHOLE).fingerprint
					.differences(before.get(granularity).fingerprint));
			assertEquals(granularity + " after", Collections.emptyList(), after.get(Granularity.WHOLE).fingerprint
					.differences(after.get(granularity).fingerprint));
		}
		// And migrating changed only what the chain changes.
		assertEquals(Collections.emptyList(),
				ExtLibraryModels.versionIndependent(before.get(Granularity.WHOLE).fingerprint)
						.differences(ExtLibraryModels.versionIndependent(after.get(Granularity.WHOLE).fingerprint)));
	}
}
