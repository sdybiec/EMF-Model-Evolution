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
	/** Files skipped because they were already upgraded (resume mode). */
	private final List<String> skipped = new ArrayList<String>();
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

	void recordSkipped(String fileName) {
		skipped.add(fileName);
	}

	/** Names of the files skipped as already-upgraded (resume mode). */
	public List<String> getSkipped() {
		return Collections.unmodifiableList(skipped);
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
		if (!skipped.isEmpty()) {
			sb.append("Skipped (already upgraded): ").append(skipped.size()).append('\n');
		}
		if (peakHeapBytes >= 0) {
			sb.append("Peak heap: ").append(HeapUsage.formatBytes(peakHeapBytes)).append(" (approximate)\n");
		}
		return sb.toString();
	}

	/**
	 * A machine-readable, line-per-file audit record of the run: {@code STATUS<TAB>file[<TAB>detail]}, one
	 * line per file (UPGRADED with its wall-clock ms, FAILED with the reason, SKIPPED). Suitable for a
	 * {@code upgrade-manifest.tsv} that records exactly what a batch run did.
	 */
	public String renderManifest() {
		StringBuilder sb = new StringBuilder();
		sb.append("# status\tfile\tdetail\n");
		for (String file : succeeded) {
			Long ms = durationsMillis.get(file);
			sb.append("UPGRADED\t").append(file).append('\t').append(ms == null ? "" : ms + "ms").append('\n');
		}
		for (Map.Entry<String, String> entry : failed.entrySet()) {
			sb.append("FAILED\t").append(entry.getKey()).append('\t').append(entry.getValue()).append('\n');
		}
		for (String file : skipped) {
			sb.append("SKIPPED\t").append(file).append("\talready upgraded\n");
		}
		return sb.toString();
	}
}
