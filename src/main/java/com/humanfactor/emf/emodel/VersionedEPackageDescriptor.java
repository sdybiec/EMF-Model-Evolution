package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * A lazy handle to one EPackage at one version, in either dynamic or generated
 * form. Acts as an {@link org.eclipse.emf.ecore.EPackage.Descriptor} so the
 * EPackage is only materialized when first needed.
 */
public interface VersionedEPackageDescriptor extends EObject {

	VersionIdentifier getVersionId();

	void setVersionId(VersionIdentifier value);

	String getNsURI();

	void setNsURI(String value);

	boolean isDeclaredPackageExtension();

	void setDeclaredPackageExtension(boolean value);

	EPackage getEPackage();

	void setEPackage(EPackage value);

	EList<EModel> getEModel();

	String getProjectName();

	void setProjectName(String value);

	/**
	 * Materializes and returns the EPackage this descriptor represents.
	 * (Implemented in a later phase.)
	 */
	EPackage loadEPackage() throws VersionedEPackageException;
}
