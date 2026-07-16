package com.humanfactor.emf.upgrade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.Diagnostician;

/**
 * The post-migration validation stage of the upgrade pipeline: runs EMF's {@link Diagnostician}
 * over a migrated model and applies a {@link ValidationPolicy}. It turns "the migration ran"
 * into "the migration produced a structurally valid model" — required features set, bounds
 * respected, enum values legal, plus any generated {@code EValidator} constraints.
 *
 * <p>Reusable outside the pipeline (e.g. by the batch upgrade tool): call {@link #validate}
 * on any {@link EObject}.
 */
public class MigrationValidator {

	private static final Logger logger = LoggerFactory.getLogger(MigrationValidator.class);

	private ValidationPolicy policy = ValidationPolicy.WARN;
	private Diagnostic lastDiagnostic;

	public ValidationPolicy getPolicy() {
		return policy;
	}

	public MigrationValidator setPolicy(ValidationPolicy policy) {
		this.policy = policy == null ? ValidationPolicy.OFF : policy;
		return this;
	}

	/** The diagnostic from the most recent {@link #validate} call (null if none / policy OFF). */
	public Diagnostic getLastDiagnostic() {
		return lastDiagnostic;
	}

	/**
	 * Validates {@code eObject} per the current policy. Returns the diagnostic (null under
	 * {@link ValidationPolicy#OFF}); under {@link ValidationPolicy#STRICT} throws when the model
	 * has an error-level diagnostic.
	 */
	public Diagnostic validate(EObject eObject) throws ModelValidationException {
		if (policy == ValidationPolicy.OFF || eObject == null) {
			lastDiagnostic = null;
			return null;
		}
		Diagnostic diagnostic = Diagnostician.INSTANCE.validate(eObject);
		lastDiagnostic = diagnostic;

		if (diagnostic.getSeverity() >= Diagnostic.WARNING) {
			String summary = "Post-migration validation " + severityName(diagnostic.getSeverity()) + " for "
					+ eObject.eClass().getName() + " (" + diagnostic.getChildren().size() + " issue(s)): "
					+ firstMessage(diagnostic);
			if (diagnostic.getSeverity() >= Diagnostic.ERROR && policy == ValidationPolicy.STRICT) {
				throw new ModelValidationException(summary, diagnostic);
			}
			logger.warn(summary);
		}
		return diagnostic;
	}

	private static String severityName(int severity) {
		switch (severity) {
			case Diagnostic.ERROR:
				return "ERROR";
			case Diagnostic.WARNING:
				return "WARNING";
			default:
				return "OK";
		}
	}

	private static String firstMessage(Diagnostic diagnostic) {
		if (!diagnostic.getChildren().isEmpty()) {
			return diagnostic.getChildren().get(0).getMessage();
		}
		return diagnostic.getMessage();
	}
}
