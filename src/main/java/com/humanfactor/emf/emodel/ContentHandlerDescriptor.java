/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Content Handler Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getId <em>Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getHandledFileExtensions <em>Handled File Extensions</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getXmlResourceType <em>Xml Resource Type</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getContentHandlerDescriptor()
 * @model abstract="true"
 * @generated
 */
public interface ContentHandlerDescriptor extends EObject {
	/**
	 * Returns the value of the '<em><b>Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Id</em>' attribute.
	 * @see #setId(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getContentHandlerDescriptor_Id()
	 * @model
	 * @generated
	 */
	String getId();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getId <em>Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Id</em>' attribute.
	 * @see #getId()
	 * @generated
	 */
	void setId(String value);

	/**
	 * Returns the value of the '<em><b>Handled File Extensions</b></em>' attribute list.
	 * The list contents are of type {@link java.lang.String}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Handled File Extensions</em>' attribute list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getContentHandlerDescriptor_HandledFileExtensions()
	 * @model
	 * @generated
	 */
	EList<String> getHandledFileExtensions();

	/**
	 * Returns the value of the '<em><b>Xml Resource Type</b></em>' attribute.
	 * The literals are from the enumeration {@link com.humanfactor.emf.emodel.ResourceType}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Xml Resource Type</em>' attribute.
	 * @see com.humanfactor.emf.emodel.ResourceType
	 * @see #setXmlResourceType(ResourceType)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getContentHandlerDescriptor_XmlResourceType()
	 * @model
	 * @generated
	 */
	ResourceType getXmlResourceType();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getXmlResourceType <em>Xml Resource Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Xml Resource Type</em>' attribute.
	 * @see com.humanfactor.emf.emodel.ResourceType
	 * @see #getXmlResourceType()
	 * @generated
	 */
	void setXmlResourceType(ResourceType value);

} // ContentHandlerDescriptor
