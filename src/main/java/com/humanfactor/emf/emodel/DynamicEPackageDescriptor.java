package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.URI;

/**
 * A {@link VersionedEPackageDescriptor} that loads its EPackage dynamically from
 * an {@code .ecore} file.
 */
public interface DynamicEPackageDescriptor extends VersionedEPackageDescriptor {

	URI getEcoreFileURI();

	void setEcoreFileURI(URI value);
}
