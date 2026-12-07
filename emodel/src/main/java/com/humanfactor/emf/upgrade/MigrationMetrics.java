package com.humanfactor.emf.upgrade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Per-run timing for a single instance's upgrade, captured by
 * {@link com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader} and retrievable via its
 * {@code getLastRunMetrics()}. It records the model size once (a chained upgrade preserves object
 * count modulo merges/splits, so one count characterizes the scale) and the wall-clock of each
 * single-step migration, so a developer can see <em>which transition</em> in an N-version jump is
 * expensive — the observable behind the guidance in
 * <a href="../../../../../../../../docs/EModel-Migration-Performance.md">EModel-Migration-Performance</a>.
 * <p>
 * Timing is collected always (a couple of {@code nanoTime} reads plus one O(n) object count, both
 * negligible against the O(n)-per-step copy); it is logged at DEBUG and surfaced explicitly by the
 * batch/benchmark tools rather than at INFO, so ordinary resource loads stay quiet.
 */
public final class MigrationMetrics {

	/** One single-version migration step ({@code fromVersion} → {@code toVersion}). */
	public static final class Step {
		private final String fromVersion;
		private final String toVersion;
		private final long elapsedNanos;

		Step(String fromVersion, String toVersion, long elapsedNanos) {
			this.fromVersion = fromVersion;
			this.toVersion = toVersion;
			this.elapsedNanos = elapsedNanos;
		}

		public String getFromVersion() {
			return fromVersion;
		}

		public String getToVersion() {
			return toVersion;
		}

		public long getElapsedNanos() {
			return elapsedNanos;
		}

		public double getElapsedMillis() {
			return elapsedNanos / 1_000_000.0;
		}

		@Override
		public String toString() {
			return String.format("%s -> %s: %.1f ms", fromVersion, toVersion, getElapsedMillis());
		}
	}

	/**
	 * The step a run failed in: its versions, its migrator, and what went wrong.
	 *
	 * @since 1.1.0
	 */
	public static final class Failure {
		private final String fromVersion;
		private final String toVersion;
		private final String migratorName;
		private final Throwable cause;

		Failure(String fromVersion, String toVersion, String migratorName, Throwable cause) {
			this.fromVersion = fromVersion;
			this.toVersion = toVersion;
			this.migratorName = migratorName;
			this.cause = cause;
		}

		public String getFromVersion() {
			return fromVersion;
		}

		public String getToVersion() {
			return toVersion;
		}

		/** The step's migrator class, fully qualified; null if the step had none. */
		public String getMigratorName() {
			return migratorName;
		}

		/** What the step threw. */
		public Throwable getCause() {
			return cause;
		}

		@Override
		public String toString() {
			return fromVersion + " -> " + toVersion + (migratorName == null ? "" : " (" + migratorName + ")")
					+ " failed: " + cause;
		}
	}

	private final String sourceVersion;
	private final String targetVersion;
	private final int sourceObjectCount;
	private final List<Step> steps = new ArrayList<Step>();
	private Failure failure;

	public MigrationMetrics(String sourceVersion, String targetVersion, int sourceObjectCount) {
		this.sourceVersion = sourceVersion;
		this.targetVersion = targetVersion;
		this.sourceObjectCount = sourceObjectCount;
	}

	/** Appends one step's timing. Called by the migration engine as it walks the chain. */
	public void addStep(String fromVersion, String toVersion, long elapsedNanos) {
		steps.add(new Step(fromVersion, toVersion, elapsedNanos));
	}

	/**
	 * Records that the run failed in the step {@code fromVersion} → {@code toVersion}. Called by the migration engine;
	 * the steps before it stay recorded.
	 *
	 * @since 1.1.0
	 */
	public void recordFailure(String fromVersion, String toVersion, String migratorName, Throwable cause) {
		failure = new Failure(fromVersion, toVersion, migratorName, cause);
	}

	/**
	 * Whether the run failed.
	 *
	 * @since 1.1.0
	 */
	public boolean isFailed() {
		return failure != null;
	}

	/**
	 * The step the run failed in, or null if it did not fail.
	 *
	 * @since 1.1.0
	 */
	public Failure getFailure() {
		return failure;
	}

	public String getSourceVersion() {
		return sourceVersion;
	}

	public String getTargetVersion() {
		return targetVersion;
	}

	/** The source instance's object count, or -1 if it was not counted. */
	public int getSourceObjectCount() {
		return sourceObjectCount;
	}

	/** The per-step timings, source→target order (empty if the instance was already current). */
	public List<Step> getSteps() {
		return Collections.unmodifiableList(steps);
	}

	public long getTotalElapsedNanos() {
		long total = 0;
		for (Step step : steps) {
			total += step.getElapsedNanos();
		}
		return total;
	}

	public double getTotalElapsedMillis() {
		return getTotalElapsedNanos() / 1_000_000.0;
	}

	/** The slowest step, or null if there were none. */
	public Step getSlowestStep() {
		Step slowest = null;
		for (Step step : steps) {
			if (slowest == null || step.getElapsedNanos() > slowest.getElapsedNanos()) {
				slowest = step;
			}
		}
		return slowest;
	}

	/** A multi-line, human-readable summary suitable for a log line or a report. */
	public String render() {
		StringBuilder sb = new StringBuilder();
		sb.append(String.format("Migration %s -> %s: %.1f ms total over %d step(s), %d source object(s)%n",
				sourceVersion, targetVersion, getTotalElapsedMillis(), steps.size(), sourceObjectCount));
		for (Step step : steps) {
			sb.append("  ").append(step).append('\n');
		}
		if (failure != null) {
			sb.append("  ").append(failure).append('\n');
		}
		return sb.toString();
	}

	@Override
	public String toString() {
		return String.format("MigrationMetrics[%s->%s, %.1f ms, %d steps, %d objects%s]", sourceVersion, targetVersion,
				getTotalElapsedMillis(), steps.size(), sourceObjectCount,
				failure == null ? "" : ", failed in " + failure.getFromVersion() + " -> " + failure.getToVersion());
	}
}
