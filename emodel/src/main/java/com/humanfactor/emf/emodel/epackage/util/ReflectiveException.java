package com.humanfactor.emf.emodel.epackage.util;

/**
 * Thrown when reflective creation of a model object fails (e.g. an EClass name
 * cannot be resolved in the target EPackage).
 */
public class ReflectiveException extends Exception {

	private static final long serialVersionUID = 1L;

	public ReflectiveException(String message) {
		super(message);
	}

	public ReflectiveException(String message, Throwable cause) {
		super(message, cause);
	}
}
