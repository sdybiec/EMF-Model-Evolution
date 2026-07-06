package com.humanfactor.emf.emodel.packageevolution.factory;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;

public class EPackageEvolutionFactoryException extends Exception implements Problem {

	private static final long serialVersionUID = 6307510535561139628L;

	protected EObject sourceEObject;
	protected EObject targetEObject;
	protected EModel targetEModel;

	public EPackageEvolutionFactoryException() {
		super();
		// TODO Auto-generated constructor stub
	}

	public EPackageEvolutionFactoryException(String message) {
		super(message);
		// TODO Auto-generated constructor stub
	}

	public EPackageEvolutionFactoryException(Throwable cause) {
		super(cause);
	}

	public EPackageEvolutionFactoryException(String message, Throwable cause) {
		super(message, cause);
	}

	public EPackageEvolutionFactoryException(String message, EObject sourceEObject, EObject targetEObject,
			EModel targetEModel) {
		super(message);
		this.sourceEObject = sourceEObject;
		this.targetEObject = targetEObject;
		this.targetEModel = targetEModel;
	}

	public EPackageEvolutionFactoryException(Throwable cause, EObject sourceEObject, EObject targetEObject,
			EModel targetEModel) {
		super(cause);
		this.sourceEObject = sourceEObject;
		this.targetEObject = targetEObject;
		this.targetEModel = targetEModel;
	}

	public EPackageEvolutionFactoryException(String message, Throwable cause, EObject sourceEObject, EObject targetEObject,
			EModel targetEModel) {
		super(message, cause);
		this.sourceEObject = sourceEObject;
		this.targetEObject = targetEObject;
		this.targetEModel = targetEModel;
	}

	@Override
	public String getMessage() {
		String result = super.getMessage();
		if (sourceEObject != null && targetEObject != null) {
			result += " Problem upgrading to version " + targetEModel.getVersionId() + " with source EObject (" + sourceEObject
					+ ") to target EObject (" + targetEObject + ")";
		}
		return result;
	}

	public EObject getSourceEObject() {
		return sourceEObject;
	}

	public EObject getTargetEObject() {
		return targetEObject;
	}

	public EModel getTargetEModel() {
		return targetEModel;
	}

}
