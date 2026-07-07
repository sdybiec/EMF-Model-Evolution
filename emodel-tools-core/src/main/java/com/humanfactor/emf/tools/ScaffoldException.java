package com.humanfactor.emf.tools;

/** Thrown when a scaffolding request is invalid or cannot be written. */
public class ScaffoldException extends Exception {

	private static final long serialVersionUID = 1L;

	public ScaffoldException(String message) {
		super(message);
	}

	public ScaffoldException(String message, Throwable cause) {
		super(message, cause);
	}
}
