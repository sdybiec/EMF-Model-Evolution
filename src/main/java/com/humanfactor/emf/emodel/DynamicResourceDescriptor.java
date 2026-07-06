package com.humanfactor.emf.emodel;

/**
 * A {@link ResourceDescriptor} that uses a dynamic (XML or XMI) resource
 * factory.
 */
public interface DynamicResourceDescriptor extends ResourceDescriptor {

	ResourceType getType();

	void setType(ResourceType value);
}
