package com.humanfactor.emf.upgrade;

/**
 * How the upgrade pipeline treats the result of post-migration validation
 * (see {@link MigrationValidator}).
 */
public enum ValidationPolicy {

	/** Do not validate the migrated model. */
	OFF,

	/** Validate and log the diagnostic summary, but never fail the migration (the default). */
	WARN,

	/** Validate and throw {@link ModelValidationException} when the model has an error-level diagnostic. */
	STRICT
}
