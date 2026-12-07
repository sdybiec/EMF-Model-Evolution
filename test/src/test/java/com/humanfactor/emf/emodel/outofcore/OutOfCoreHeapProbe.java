package com.humanfactor.emf.emodel.outofcore;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.eclipse.emf.ecore.EObject;
import com.humanfactor.emf.emodel.partitioning.DirectorySwap;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/**
 * The bounded-memory check's subject, run by {@link OutOfCoreHeapTest} in a forked JVM with a fixed {@code -Xmx}:
 * <ul>
 * <li>{@code generate <dir> <scale>}: generate and partition a model (run with a large heap);</li>
 * <li>{@code outofcore <dir> <work> [<target nsURI>]}: migrate it (to 2.0.0 by default) one partition at a
 * time;</li>
 * <li>{@code fulldom <dir> [<target nsURI>]}: migrate it with the stock full-DOM engine;</li>
 * <li>{@code check <dir> <spill> <fingerprint file>}: check it one partition at a time with
 * {@link ExtLibraryModels#oracle()}, and write its fingerprint.</li>
 * </ul>
 * It prints one {@code RESULT} line; a run that runs out of heap dies with {@link OutOfMemoryError} instead. For
 * {@code outofcore}:
 * <ul>
 * <li>{@code -Dcambium.outofcore.reader=lru} reads neighbours through a plain LRU resource set
 * ({@link LruNeighbourReader}) instead of the default, Tessera's manager ({@link TesseraNeighbourReader});</li>
 * <li>{@code -Dcambium.outofcore.resume=true} resumes from the work directory;</li>
 * <li>{@code -Dcambium.outofcore.progress=true} prints {@code PROGRESS <pass> <migrated> <partition>} as each
 * partition is staged, for a test that kills the process part way, and {@code -Dcambium.outofcore.pauseAfter=<n>}
 * also stops there, after the {@code n}th, until it is killed;</li>
 * <li>{@code -Dcambium.outofcore.halt=between-renames} or {@code after-swap} halts the JVM at that point of the
 * directory swap, as a crash would: no {@code finally} runs.</li>
 * </ul>
 */
public final class OutOfCoreHeapProbe {

	/** The exit code of a run halted by {@code -Dcambium.outofcore.halt}. */
	static final int HALTED = 86;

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
			options.resume = Boolean.getBoolean("cambium.outofcore.resume");
			int pauseAfter = Integer.getInteger("cambium.outofcore.pauseAfter", -1);
			if (Boolean.getBoolean("cambium.outofcore.progress") || pauseAfter >= 0) {
				options.progress = (pass, partition, migrated) -> {
					System.out.println("PROGRESS " + pass + " " + migrated + " " + partition);
					System.out.flush();
					if (migrated == pauseAfter) {
						pauseUntilKilled();
					}
				};
			}
			// What is measured is the migration: the sweep measures the verifier on its own.
			options.verify = false;
			String halt = System.getProperty("cambium.outofcore.halt", "");
			DirectorySwap swap = new DirectorySwap(base) {
				@Override
				protected void betweenRenames() {
					if ("between-renames".equals(halt)) {
						Runtime.getRuntime().halt(HALTED);
					}
				}

				@Override
				protected void afterSwap() {
					if ("after-swap".equals(halt)) {
						Runtime.getRuntime().halt(HALTED);
					}
				}
			};
			PartitionedMigrationDriver.Report report = ExtLibraryEvolution.get().driver().migrate(base,
					args.length > 3 ? args[3] : ExtLibraryEvolution.V2_0_0, Paths.get(args[2]), swap, options);
			result = report.toString();
			break;
		case "fulldom":
			EObject migrated = ExtLibraryModels.migrateFullDom(Paths.get(args[1]),
					args.length > 2 ? args[2] : ExtLibraryEvolution.V2_0_0);
			List<EObject> objects = ExtLibraryModels.allObjects(java.util.Collections.singletonList(migrated));
			result = "objects=" + objects.size();
			break;
		case "check":
			PartitionVerifier.Result checked = ExtLibraryModels.oracle().check(Paths.get(args[1]), Paths.get(args[2]));
			checked.fingerprint.write(Paths.get(args[3]));
			for (String problem : checked.problems) {
				System.out.println("PROBLEM " + problem);
			}
			result = checked.toString();
			break;
		default:
			throw new IllegalArgumentException(args[0]);
		}
		System.out.println("RESULT " + args[0] + " " + result + " seconds="
				+ String.format("%.1f", (System.nanoTime() - start) / 1e9) + " peakHeapMB=" + peakHeapMB()
				+ " maxHeapMB=" + Runtime.getRuntime().maxMemory() / (1024 * 1024));
	}

	private static void pauseUntilKilled() {
		while (true) {
			try {
				Thread.sleep(60_000);
			} catch (InterruptedException e) {
				// keep waiting for the kill
			}
		}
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
