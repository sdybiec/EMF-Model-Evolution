package com.humanfactor.emf.upgrade;

/**
 * Thrown when the evolution graph cannot satisfy an upgrade request &mdash; for
 * example no {@code EModel} matches a content type, or the migrator chain is
 * broken (a missing {@code nextEModel} or {@code Migrator}).
 */
public class ModelEvolutionException extends Exception {

	private static final long serialVersionUID = 1L;

	public ModelEvolutionException(String message) {
		super(message);
	}

	public ModelEvolutionException(Throwable cause) {
		super(cause);
	}

	public ModelEvolutionException(String message, Throwable cause) {
		super(message, cause);
	}
}
