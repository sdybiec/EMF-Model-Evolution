package com.humanfactor.emf.emodel;

import java.util.Map;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * One version of the model family. Owns its version identifier, the descriptors
 * that resolve its dependent EPackages, its resource descriptor (content type +
 * serialization options), and the {@link Migrator} that upgrades it to its
 * immediate successor.
 */
public interface EModel extends EObject {

	VersionIdentifier getVersionId();

	void setVersionId(VersionIdentifier value);

	EList<VersionedEPackageDescriptor> getDependentEPackages();

	ResourceDescriptor getResourceDescriptor();

	void setResourceDescriptor(ResourceDescriptor value);

	Migrator getMigrator();

	void setMigrator(Migrator value);

	/**
	 * @return the descriptor of the designated root EPackage for this version.
	 *         (Implemented in a later phase.)
	 */
	VersionedEPackageDescriptor getRootEPackage();

	/**
	 * @return the EMF load options for this version's resource descriptor.
	 *         (Implemented in a later phase.)
	 */
	Map<String, Object> getLoadOptions();
}
