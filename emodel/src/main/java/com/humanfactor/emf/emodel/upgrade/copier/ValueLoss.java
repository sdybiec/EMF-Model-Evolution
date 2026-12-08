package com.humanfactor.emf.emodel.upgrade.copier;

/**
 * A value a step did not carry across: a feature of a source object that had a value, and whose counterpart in the
 * copy has none, or fewer of the values, or that has no counterpart in the target version at all. See
 * {@link VersionCopier#checkValuesCarried()}.
 *
 * @since 2.0.0
 */
public final class ValueLoss {

	/** How the value was lost. */
	public enum Kind {
		/** The target version has no feature for it, and the step does not handle it ({@link VersionCopier#declareHandled}). */
		NO_TARGET_FEATURE,
		/** The target feature is unset, or holds the default, where the source held a value. */
		NOT_CARRIED,
		/** A many-valued feature, or a containment or reference list, kept fewer of its values. */
		PARTLY_CARRIED
	}

	private final Kind kind;
	private final String sourceClass;
	private final String sourceId;
	private final String feature;
	private final String detail;

	ValueLoss(Kind kind, String sourceClass, String sourceId, String feature, String detail) {
		this.kind = kind;
		this.sourceClass = sourceClass;
		this.sourceId = sourceId;
		this.feature = feature;
		this.detail = detail;
	}

	public Kind getKind() {
		return kind;
	}

	/** The source object's class, by name. */
	public String getSourceClass() {
		return sourceClass;
	}

	/** The source object's ID, or {@code null} if it has none. */
	public String getSourceId() {
		return sourceId;
	}

	/** The source feature, by name. */
	public String getFeature() {
		return feature;
	}

	/** What was held, and what is left. */
	public String getDetail() {
		return detail;
	}

	@Override
	public String toString() {
		return sourceClass + "." + feature + " of " + (sourceId == null ? "a " + sourceClass : sourceId) + ": "
				+ detail + " (" + kind + ")";
	}
}
