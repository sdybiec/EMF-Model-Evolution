package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;

/**
 * Describes how a model version is (de)serialized: its content type, extension,
 * resource factory, and serialization options.
 */
public interface ResourceDescriptor extends EObject {

	String getContentType();

	void setContentType(String value);

	String getExtension();

	void setExtension(String value);

	Resource.Factory.Descriptor getFactoryDescriptor();

	void setFactoryDescriptor(Resource.Factory.Descriptor value);

	void unsetFactoryDescriptor();

	boolean isSetFactoryDescriptor();

	EModel getEModel();

	void setEModel(EModel value);

	EList<SerializationOption> getSerializationOptions();
}
