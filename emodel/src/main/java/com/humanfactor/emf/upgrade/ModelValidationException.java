package com.humanfactor.emf.upgrade;

import org.eclipse.emf.common.util.Diagnostic;

/**
 * Thrown by the upgrade pipeline under {@link ValidationPolicy#STRICT} when a migrated model
 * fails post-migration validation (an error-level {@link Diagnostic}). Extends
 * {@link ModelEvolutionException} so it flows through the existing pipeline {@code throws}.
 */
public class ModelValidationException extends ModelEvolutionException {

	private static final long serialVersionUID = 1L;

	private final transient Diagnostic diagnostic;

	public ModelValidationException(String message, Diagnostic diagnostic) {
		super(message);
		this.diagnostic = diagnostic;
	}

	/** The validation diagnostic tree (root severity plus per-object children). */
	public Diagnostic getDiagnostic() {
		return diagnostic;
	}
}
