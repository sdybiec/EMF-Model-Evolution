package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.URI;

/**
 * A {@link VersionedEPackageDescriptor} backed by generated Java code (the
 * generated EPackage singleton and resource factory).
 */
public interface GeneratedEPackageDescriptor extends VersionedEPackageDescriptor {

	URI getGenModelURI();

	void setGenModelURI(URI value);

	/**
	 * @return the fully-qualified generated package implementation class name.
	 *         Derived (implemented in a later phase).
	 */
	String getPackageImplClassName();

	String getResourceFactoryImplClassName();

	void setResourceFactoryImplClassName(String value);
}
