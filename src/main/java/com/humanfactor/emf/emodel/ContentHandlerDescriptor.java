package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EObject;

/**
 * Declarative description of an EMF content handler used to detect a model
 * instance's content type from its content.
 */
public interface ContentHandlerDescriptor extends EObject {

	String getId();

	void setId(String value);

	EList<String> getHandledFileExtensions();

	ResourceType getXmlResourceType();

	void setXmlResourceType(ResourceType value);
}
