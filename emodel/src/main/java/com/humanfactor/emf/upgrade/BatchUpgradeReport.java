package com.humanfactor.emf.upgrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The outcome of a {@link BatchUpgrader} run: which instance files upgraded and which failed
 * (with the reason), so one bad file does not hide the rest.
 */
public class BatchUpgradeReport {

	private final List<String> succeeded = new ArrayList<String>();
	private final Map<String, String> failed = new LinkedHashMap<String, String>();
	/** File name → wall-clock milliseconds for each successful upgrade, for a performance view. */
	private final Map<String, Long> durationsMillis = new LinkedHashMap<String, Long>();
	/** Peak heap used during the run in bytes, or -1 if not measured. Approximate; see HeapUsage. */
	private long peakHeapBytes = -1;

	void recordSuccess(String fileName) {
		succeeded.add(fileName);
	}

	void recordSuccess(String fileName, long millis) {
		succeeded.add(fileName);
		durationsMillis.put(fileName, millis);
	}

	void recordFailure(String fileName, String reason) {
		failed.put(fileName, reason);
	}

	/** Names of the files that upgraded (or were already current and passed through). */
	public List<String> getSucceeded() {
		return Collections.unmodifiableList(succeeded);
	}

	/** File name → failure reason for each file that could not be upgraded. */
	public Map<String, String> getFailed() {
		return Collections.unmodifiableMap(failed);
	}

	/** File name → upgrade wall-clock in milliseconds (successful files only). */
	public Map<String, Long> getDurationsMillis() {
		return Collections.unmodifiableMap(durationsMillis);
	}

	void recordPeakHeap(long bytes) {
		this.peakHeapBytes = bytes;
	}

	/** Peak heap used during the run in bytes, or -1 if peak measurement was not enabled. */
	public long getPeakHeapBytes() {
		return peakHeapBytes;
	}

	public int total() {
		return succeeded.size() + failed.size();
	}

	public int successCount() {
		return succeeded.size();
	}

	public int failureCount() {
		return failed.size();
	}

	public boolean hasFailures() {
		return !failed.isEmpty();
	}

	public String render() {
		StringBuilder sb = new StringBuilder();
		sb.append("Batch upgrade: ").append(successCount()).append('/').append(total()).append(" succeeded, ")
				.append(failureCount()).append(" failed\n");
		for (Map.Entry<String, String> entry : failed.entrySet()) {
			sb.append("  FAILED ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
		}
		if (!durationsMillis.isEmpty()) {
			long total = 0;
			String slowestFile = null;
			long slowestMillis = -1;
			for (Map.Entry<String, Long> entry : durationsMillis.entrySet()) {
				total += entry.getValue();
				if (entry.getValue() > slowestMillis) {
					slowestMillis = entry.getValue();
					slowestFile = entry.getKey();
				}
			}
			sb.append("Timing: ").append(total).append(" ms total");
			if (slowestFile != null) {
				sb.append(", slowest ").append(slowestFile).append(' ').append(slowestMillis).append(" ms");
			}
			sb.append('\n');
		}
		if (peakHeapBytes >= 0) {
			sb.append("Peak heap: ").append(HeapUsage.formatBytes(peakHeapBytes)).append(" (approximate)\n");
		}
		return sb.toString();
	}
}
