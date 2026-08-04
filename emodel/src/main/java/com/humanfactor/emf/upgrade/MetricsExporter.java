package com.humanfactor.emf.upgrade;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Renders the framework's observability data — a single instance's {@link MigrationMetrics} and a whole
 * {@link BatchUpgradeReport} — as <b>machine-readable</b> JSON or CSV, so a run can feed a dashboard,
 * a spreadsheet, or a metrics pipeline instead of only a human-readable log line ({@code render()}).
 *
 * <p>JSON is emitted by a tiny hand-rolled writer (no third-party dependency, so the runtime jar stays
 * lean) with correct string escaping; the shapes are intentionally flat and stable so they are cheap to
 * parse. CSV is one row per step (metrics) or per file (batch report) with a header line.
 *
 * <p>This class is stateless; all methods are static and thread-safe.
 */
public final class MetricsExporter {

	private static final DateTimeFormatter ISO_UTC =
			DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneOffset.UTC);

	private MetricsExporter() {
	}

	// ---- MigrationMetrics -------------------------------------------------------------------------

	/** A single instance's timing as a JSON object: source/target version, object count, totals, and per-step timings. */
	public static String toJson(MigrationMetrics metrics) {
		StringBuilder sb = new StringBuilder();
		sb.append('{');
		field(sb, "sourceVersion", metrics.getSourceVersion()).append(',');
		field(sb, "targetVersion", metrics.getTargetVersion()).append(',');
		numberField(sb, "sourceObjectCount", metrics.getSourceObjectCount()).append(',');
		numberField(sb, "totalElapsedMillis", round1(metrics.getTotalElapsedMillis())).append(',');
		numberField(sb, "stepCount", metrics.getSteps().size()).append(',');
		sb.append("\"steps\":[");
		List<MigrationMetrics.Step> steps = metrics.getSteps();
		for (int i = 0; i < steps.size(); i++) {
			MigrationMetrics.Step step = steps.get(i);
			if (i > 0) {
				sb.append(',');
			}
			sb.append('{');
			field(sb, "fromVersion", step.getFromVersion()).append(',');
			field(sb, "toVersion", step.getToVersion()).append(',');
			numberField(sb, "elapsedMillis", round1(step.getElapsedMillis()));
			sb.append('}');
		}
		sb.append("]}");
		return sb.toString();
	}

	/** A single instance's timing as CSV, one row per step (header included). */
	public static String toCsv(MigrationMetrics metrics) {
		StringBuilder sb = new StringBuilder();
		sb.append("fromVersion,toVersion,elapsedMillis\n");
		for (MigrationMetrics.Step step : metrics.getSteps()) {
			csvCell(sb, step.getFromVersion()).append(',');
			csvCell(sb, step.getToVersion()).append(',');
			sb.append(round1(step.getElapsedMillis())).append('\n');
		}
		return sb.toString();
	}

	// ---- BatchUpgradeReport -----------------------------------------------------------------------

	/**
	 * A whole batch run as a JSON <b>audit record</b>: the run id, its start/end instants, aggregate
	 * counts, and one entry per file with its outcome (and, for a successful file, its wall-clock ms;
	 * for a failed one, its {@link BatchFailure} category and message). This is what
	 * {@link BatchUpgrader} writes as {@code run-audit.json}.
	 */
	public static String toJson(BatchUpgradeReport report) {
		StringBuilder sb = new StringBuilder();
		sb.append('{');
		if (report.getRunId() != null) {
			field(sb, "runId", report.getRunId()).append(',');
		}
		if (report.getStartEpochMillis() > 0) {
			field(sb, "startedAt", ISO_UTC.format(Instant.ofEpochMilli(report.getStartEpochMillis()))).append(',');
		}
		if (report.getEndEpochMillis() > 0) {
			field(sb, "finishedAt", ISO_UTC.format(Instant.ofEpochMilli(report.getEndEpochMillis()))).append(',');
			numberField(sb, "wallClockMillis", report.getEndEpochMillis() - report.getStartEpochMillis()).append(',');
		}
		numberField(sb, "total", report.total()).append(',');
		numberField(sb, "succeeded", report.successCount()).append(',');
		numberField(sb, "failed", report.failureCount()).append(',');
		numberField(sb, "skipped", report.getSkipped().size()).append(',');
		if (report.getPeakHeapBytes() >= 0) {
			numberField(sb, "peakHeapBytes", report.getPeakHeapBytes()).append(',');
		}
		sb.append("\"files\":[");
		boolean first = true;
		Map<String, Long> durations = report.getDurationsMillis();
		for (String file : report.getSucceeded()) {
			if (!first) {
				sb.append(',');
			}
			first = false;
			sb.append('{');
			field(sb, "file", file).append(',');
			field(sb, "status", "UPGRADED");
			Long ms = durations.get(file);
			if (ms != null) {
				sb.append(',');
				numberField(sb, "elapsedMillis", ms);
			}
			sb.append('}');
		}
		for (BatchFailure failure : report.getFailures()) {
			if (!first) {
				sb.append(',');
			}
			first = false;
			sb.append('{');
			field(sb, "file", failure.getFile()).append(',');
			field(sb, "status", "FAILED").append(',');
			field(sb, "category", failure.getCategory().name()).append(',');
			field(sb, "message", failure.getMessage());
			sb.append('}');
		}
		for (String file : report.getSkipped()) {
			if (!first) {
				sb.append(',');
			}
			first = false;
			sb.append('{');
			field(sb, "file", file).append(',');
			field(sb, "status", "SKIPPED");
			sb.append('}');
		}
		sb.append("]}");
		return sb.toString();
	}

	/** A whole batch run as CSV, one row per file (header included): {@code file,status,elapsedMillis,category,message}. */
	public static String toCsv(BatchUpgradeReport report) {
		StringBuilder sb = new StringBuilder();
		sb.append("file,status,elapsedMillis,category,message\n");
		Map<String, Long> durations = report.getDurationsMillis();
		for (String file : report.getSucceeded()) {
			Long ms = durations.get(file);
			csvCell(sb, file).append(",UPGRADED,").append(ms == null ? "" : ms.toString()).append(",,\n");
		}
		for (BatchFailure failure : report.getFailures()) {
			csvCell(sb, failure.getFile()).append(",FAILED,,");
			csvCell(sb, failure.getCategory().name()).append(',');
			csvCell(sb, failure.getMessage()).append('\n');
		}
		for (String file : report.getSkipped()) {
			csvCell(sb, file).append(",SKIPPED,,,\n");
		}
		return sb.toString();
	}

	// ---- tiny JSON / CSV primitives ---------------------------------------------------------------

	private static StringBuilder field(StringBuilder sb, String key, String value) {
		sb.append('"').append(escape(key)).append("\":");
		if (value == null) {
			sb.append("null");
		} else {
			sb.append('"').append(escape(value)).append('"');
		}
		return sb;
	}

	private static StringBuilder numberField(StringBuilder sb, String key, long value) {
		return sb.append('"').append(escape(key)).append("\":").append(value);
	}

	private static StringBuilder numberField(StringBuilder sb, String key, double value) {
		return sb.append('"').append(escape(key)).append("\":").append(value);
	}

	private static double round1(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	private static String escape(String s) {
		StringBuilder sb = new StringBuilder(s.length() + 8);
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			switch (c) {
				case '"':
					sb.append("\\\"");
					break;
				case '\\':
					sb.append("\\\\");
					break;
				case '\n':
					sb.append("\\n");
					break;
				case '\r':
					sb.append("\\r");
					break;
				case '\t':
					sb.append("\\t");
					break;
				default:
					if (c < 0x20) {
						sb.append(String.format("\\u%04x", (int) c));
					} else {
						sb.append(c);
					}
			}
		}
		return sb.toString();
	}

	/** Appends a CSV cell, quoting and doubling embedded quotes when the value contains a comma, quote, or newline. */
	private static StringBuilder csvCell(StringBuilder sb, String value) {
		if (value == null) {
			return sb;
		}
		boolean needsQuote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0
				|| value.indexOf('\r') >= 0;
		if (!needsQuote) {
			return sb.append(value);
		}
		sb.append('"');
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c == '"') {
				sb.append("\"\"");
			} else {
				sb.append(c);
			}
		}
		return sb.append('"');
	}
}
