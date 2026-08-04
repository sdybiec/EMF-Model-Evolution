package com.humanfactor.emf.upgrade;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * A short, sortable, unique identifier for one upgrade run, so a run's metrics, audit record, and log
 * lines can be correlated after the fact (the "which run was that?" that a bare timestamp cannot answer
 * when two runs start in the same second).
 *
 * <p>The form is {@code run-<UTC instant>-<8 hex>}, e.g. {@code run-20260804T153012Z-1a2b3c4d}: the
 * timestamp prefix makes IDs sort chronologically and read at a glance; the random suffix makes them
 * unique even for runs that start in the same second or in parallel. {@link #getEpochMillis()} keeps the
 * exact start instant for the audit trail.
 */
public final class RunId {

	private static final DateTimeFormatter UTC =
			DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

	private final String value;
	private final long epochMillis;

	private RunId(String value, long epochMillis) {
		this.value = value;
		this.epochMillis = epochMillis;
	}

	/** Mints a new run id stamped with the current instant. */
	public static RunId create() {
		long now = System.currentTimeMillis();
		String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
		return new RunId("run-" + UTC.format(Instant.ofEpochMilli(now)) + "-" + suffix, now);
	}

	/** Rebuilds a {@link RunId} from a previously-emitted value (e.g. read back from an audit file). */
	public static RunId of(String value, long epochMillis) {
		return new RunId(value, epochMillis);
	}

	/** The identifier string, e.g. {@code run-20260804T153012Z-1a2b3c4d}. */
	public String value() {
		return value;
	}

	/** The wall-clock start of the run, in epoch milliseconds. */
	public long getEpochMillis() {
		return epochMillis;
	}

	@Override
	public String toString() {
		return value;
	}
}
