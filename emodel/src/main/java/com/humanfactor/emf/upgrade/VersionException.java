package com.humanfactor.emf.upgrade;

/**
 * Thrown when a {@link VersionIdentifier} string cannot be parsed or its
 * components are invalid.
 */
public class VersionException extends Exception {

	private static final long serialVersionUID = 1L;

	public VersionException(String message) {
		super(message);
	}

	public VersionException(String message, Throwable cause) {
		super(message, cause);
	}
}
