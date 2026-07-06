package com.humanfactor.emf.emodel;

/**
 * A {@link ResourceDescriptor} backed by a generated resource factory.
 */
public interface GeneratedResourceDescriptor extends ResourceDescriptor {

	/**
	 * @return the generated resource factory class name. Derived (implemented in a
	 *         later phase).
	 */
	String getResourceFactoryClassName();
}
