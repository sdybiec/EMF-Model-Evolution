package com.humanfactor.emf.upgrade;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;

/**
 * Approximate heap sampling for memory analysis (see {@code docs/EModel-Migration-Memory.md}).
 * <p>
 * <b>These figures are approximate.</b> JVM heap usage is GC-dependent and shared across all threads,
 * so treat them as order-of-magnitude signals — a run's <em>peak</em> footprint, or whether repeated
 * work leaks — not precise per-object accounting. For that, take a heap dump and read the dominator
 * tree. This class deliberately does <em>not</em> call {@link System#gc()}; a caller that wants a
 * stable used-heap reading should settle GC itself.
 */
public final class HeapUsage {

	private HeapUsage() {
	}

	/**
	 * Resets the JVM-wide peak-usage counter of every heap pool, so a subsequent
	 * {@link #peakUsedBytes()} reflects the peak reached since this call. Note it is JVM-wide: other
	 * threads' allocations count too.
	 */
	public static void resetPeak() {
		for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
			if (pool.getType() == MemoryType.HEAP) {
				try {
					pool.resetPeakUsage();
				} catch (UnsupportedOperationException ignored) {
					// Some pools don't support reset; skip them.
				}
			}
		}
	}

	/** The summed peak used bytes across heap pools since the last {@link #resetPeak()}. */
	public static long peakUsedBytes() {
		long peak = 0;
		for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
			if (pool.getType() == MemoryType.HEAP) {
				MemoryUsage usage = pool.getPeakUsage();
				if (usage != null) {
					peak += usage.getUsed();
				}
			}
		}
		return peak;
	}

	/** Currently-used heap in bytes (no GC nudge — see the class note). */
	public static long usedBytes() {
		return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
	}

	/** Formats a byte count as megabytes, e.g. {@code "12.3 MB"}. */
	public static String formatBytes(long bytes) {
		return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
	}
}
