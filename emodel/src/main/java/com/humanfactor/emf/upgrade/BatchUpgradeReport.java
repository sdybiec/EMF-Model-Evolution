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

	void recordSuccess(String fileName) {
		succeeded.add(fileName);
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
		return sb.toString();
	}
}
