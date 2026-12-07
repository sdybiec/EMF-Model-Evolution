package com.humanfactor.emf.upgrade;

/**
 * Thrown when the evolution graph cannot satisfy an upgrade request &mdash; for
 * example no {@code EModel} matches a content type, or the migrator chain is
 * broken (a missing {@code nextEModel} or {@code Migrator}) &mdash; or when a
 * migration step fails.
 * <p>
 * When a step fails, the exception names it: {@link #getFromVersion()},
 * {@link #getToVersion()} and {@link #getMigratorName()}, which the message ends
 * with too. A subclass keeps its type through the upgrade chain (a
 * {@link MigrationCancelledException} stays one), and a failure that was not a
 * {@code ModelEvolutionException} is its {@linkplain #getCause() cause}.
 */
public class ModelEvolutionException extends Exception {

	private static final long serialVersionUID = 1L;

	private String fromVersion;
	private String toVersion;
	private String migratorName;

	public ModelEvolutionException(String message) {
		super(message);
	}

	public ModelEvolutionException(Throwable cause) {
		super(cause);
	}

	public ModelEvolutionException(String message, Throwable cause) {
		super(message, cause);
	}

	/**
	 * Records the step this failure happened in, unless one is recorded already (the innermost step wins), and
	 * returns this exception.
	 *
	 * @param fromVersion  the version the step migrates from
	 * @param toVersion    the version it migrates to
	 * @param migratorName the step's migrator class, fully qualified
	 * @since 1.1.0
	 */
	public ModelEvolutionException inStep(String fromVersion, String toVersion, String migratorName) {
		if (this.fromVersion == null && this.toVersion == null && this.migratorName == null) {
			this.fromVersion = fromVersion;
			this.toVersion = toVersion;
			this.migratorName = migratorName;
		}
		return this;
	}

	/**
	 * Whether this failure happened in a migration step, which the getters below then name.
	 *
	 * @since 1.1.0
	 */
	public boolean isStepFailure() {
		return fromVersion != null || toVersion != null || migratorName != null;
	}

	/**
	 * The version the failing step migrates from, or {@code null} if the failure was not in a step.
	 *
	 * @since 1.1.0
	 */
	public String getFromVersion() {
		return fromVersion;
	}

	/**
	 * The version the failing step migrates to, or {@code null} if the failure was not in a step.
	 *
	 * @since 1.1.0
	 */
	public String getToVersion() {
		return toVersion;
	}

	/**
	 * The failing step's migrator class, fully qualified, or {@code null} if the failure was not in a step.
	 *
	 * @since 1.1.0
	 */
	public String getMigratorName() {
		return migratorName;
	}

	/** The message, followed, for a step failure, by the step: {@code (step 1.0.0 -> 1.1.0, com.acme.MigratorV1_0_0)}. */
	@Override
	public String getMessage() {
		String message = super.getMessage();
		if (!isStepFailure()) {
			return message;
		}
		return (message == null ? "" : message + " ") + "(step " + fromVersion + " -> " + toVersion
				+ (migratorName == null ? "" : ", " + migratorName) + ")";
	}
}
