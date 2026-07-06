package com.humanfactor.emf.emodel.packageevolution.factory;

/**
 * Thrown by the package-evolution factory machinery, e.g. when a package ID or
 * version cannot be extracted from a namespace URI.
 */
public class EPackageEvolutionFactoryException extends Exception {

	private static final long serialVersionUID = 1L;

	public EPackageEvolutionFactoryException(String message) {
		super(message);
	}

	public EPackageEvolutionFactoryException(Throwable cause) {
		super(cause);
	}

	public EPackageEvolutionFactoryException(String message, Throwable cause) {
		super(message, cause);
	}
}
