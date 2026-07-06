package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The evolution history of a single EPackage (identified by {@code packageId})
 * across versions, holding its dynamic and generated descriptors plus the
 * formatter used to compute version-stamped namespace URIs.
 */
public interface EPackageEvolution extends EObject {

	String getPackageId();

	void setPackageId(String value);

	EList<DynamicEPackageDescriptor> getDynamicEPackageDescriptors();

	EList<GeneratedEPackageDescriptor> getGeneratedEPackageDescriptors();

	NamespaceURIFormatter getNsURIFormatter();

	void setNsURIFormatter(NamespaceURIFormatter value);

	/**
	 * @return the descriptor at {@code versionId} in the requested form (dynamic or
	 *         generated), or {@code null} if none.
	 */
	VersionedEPackageDescriptor findEPackageDescriptor(VersionIdentifier versionId,
			EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException;
}
