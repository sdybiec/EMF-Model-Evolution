package com.humanfactor.emf.emodel.epackage.util;

/**
 * Thrown when a versioned EPackage cannot be resolved or loaded for a
 * {@code VersionedEPackageDescriptor}.
 */
public class VersionedEPackageException extends Exception {

	private static final long serialVersionUID = 1L;

	public VersionedEPackageException(String message) {
		super(message);
	}

	public VersionedEPackageException(Throwable cause) {
		super(cause);
	}

	public VersionedEPackageException(String message, Throwable cause) {
		super(message, cause);
	}
}
