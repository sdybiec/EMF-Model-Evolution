package com.humanfactor.emf.emodel.outofcore;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.eclipse.emf.ecore.EObject;

/**
 * The bounded-memory check's subject, run by {@link OutOfCoreHeapTest} in a forked JVM with a fixed {@code -Xmx}:
 * <ul>
 * <li>{@code generate <dir> <scale>}: generate and partition a model (run with a large heap);</li>
 * <li>{@code outofcore <dir> <work> [<target nsURI>]}: migrate it (to 2.0.0 by default) one partition at a
 * time;</li>
 * <li>{@code fulldom <dir>}: migrate it with the stock full-DOM engine.</li>
 * </ul>
 * It prints one {@code RESULT} line; a run that runs out of heap dies with {@link OutOfMemoryError} instead.
 * {@code -Dcambium.outofcore.reader=lru} reads neighbours through a plain LRU resource set
 * ({@link LruNeighbourReader}) instead of the default, Tessera's manager ({@link TesseraNeighbourReader}).
 */
public final class OutOfCoreHeapProbe {

	private OutOfCoreHeapProbe() {
	}

	public static void main(String[] args) throws Exception {
		resetPeaks();
		long start = System.nanoTime();
		String result;
		switch (args[0]) {
		case "generate":
			ExtLibraryModels.Generated generated = ExtLibraryModels.generate(Paths.get(args[1]), 42,
					Integer.parseInt(args[2]));
			result = "objects=" + generated.stats.totalObjects() + " partitions=" + (generated.stats.branches() + 1)
					+ " root=" + generated.rootPartitionId;
			break;
		case "outofcore":
			Path base = Paths.get(args[1]);
			PartitionedMigrationDriver.Options options = new PartitionedMigrationDriver.Options();
			options.lruReader = "lru".equals(System.getProperty("cambium.outofcore.reader"));
			PartitionedMigrationDriver.Report report = new PartitionedMigrationDriver(ExtLibraryEvolution.get())
					.migrate(base, args.length > 3 ? args[3] : ExtLibraryEvolution.V2_0_0, Paths.get(args[2]),
							PartitionedMigrationDriver.directorySwap(base), options);
			result = report.toString();
			break;
		case "fulldom":
			EObject migrated = ExtLibraryModels.migrateFullDom(Paths.get(args[1]), ExtLibraryEvolution.V2_0_0);
			List<EObject> objects = ExtLibraryModels.allObjects(java.util.Collections.singletonList(migrated));
			result = "objects=" + objects.size();
			break;
		default:
			throw new IllegalArgumentException(args[0]);
		}
		System.out.println("RESULT " + args[0] + " " + result + " seconds="
				+ String.format("%.1f", (System.nanoTime() - start) / 1e9) + " peakHeapMB=" + peakHeapMB()
				+ " maxHeapMB=" + Runtime.getRuntime().maxMemory() / (1024 * 1024));
	}

	private static void resetPeaks() {
		for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
			if (pool.getType() == MemoryType.HEAP) {
				pool.resetPeakUsage();
			}
		}
	}

	/** The sum of the heap pools' peak usage: an upper bound on the run's peak heap use. */
	private static long peakHeapMB() {
		long peak = 0;
		for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
			if (pool.getType() == MemoryType.HEAP) {
				peak += pool.getPeakUsage().getUsed();
			}
		}
		return peak / (1024 * 1024);
	}
}
