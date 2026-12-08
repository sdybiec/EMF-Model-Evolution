package com.humanfactor.emf.emodel.upgrade.copier;

/**
 * What a migration does with a value a step did not carry across ({@link VersionCopier#checkValuesCarried()}): a
 * feature that had a value in the source and has none in the copy, or fewer of its values, unless the step handles
 * it itself ({@link VersionCopier#declareHandled}).
 *
 * @since 2.0.0
 */
public enum ValueCarryPolicy {
	/** Do not check, the default: the check walks every copied object again. */
	OFF,
	/** Check, and log each loss as a warning. */
	WARN,
	/** Check, and fail the step, naming the losses. For tests, and for migrations that must lose nothing. */
	STRICT
}
