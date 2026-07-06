package com.humanfactor.emf.emodel.packageevolution.factory;

/**
 * A diagnostic collected during package-evolution / migration processing.
 * Accumulated (rather than thrown) so that a whole migration pass can report
 * every issue it encountered.
 */
public class Problem {

	private final String message;

	public Problem(String message) {
		this.message = message;
	}

	public String getMessage() {
		return message;
	}

	@Override
	public String toString() {
		return message;
	}
}
