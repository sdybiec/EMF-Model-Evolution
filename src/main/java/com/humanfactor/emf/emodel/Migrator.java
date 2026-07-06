package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The one-step bridge from an {@link EModel} to its immediate successor
 * ({@link #getNextEModel()}). Transforms a source-version instance into the
 * next-version instance with both models active in memory.
 */
public interface Migrator extends EObject {

	EModel getNextEModel();

	void setNextEModel(EModel value);

	EModel getSourceEModel();

	void setSourceEModel(EModel value);

	String getSourceEModelPackageURI();

	void setSourceEModelPackageURI(String value);

	String getTargetEModelPackageURI();

	void setTargetEModelPackageURI(String value);

	/**
	 * Migrates a source-version {@link EObject} to the next version.
	 * (Implemented in a later phase.)
	 */
	EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException;
}
