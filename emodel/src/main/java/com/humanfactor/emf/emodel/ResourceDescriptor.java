/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

import org.eclipse.emf.ecore.resource.Resource;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Resource Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.ResourceDescriptor#getContentType <em>Content Type</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.ResourceDescriptor#getExtension <em>Extension</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.ResourceDescriptor#getFactoryDescriptor <em>Factory Descriptor</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.ResourceDescriptor#getEModel <em>EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.ResourceDescriptor#getSerializationOptions <em>Serialization Options</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getResourceDescriptor()
 * @model abstract="true"
 * @generated
 */
public interface ResourceDescriptor extends EObject {
	/**
	 * Returns the value of the '<em><b>Content Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Content Type</em>' attribute.
	 * @see #setContentType(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getResourceDescriptor_ContentType()
	 * @model
	 * @generated
	 */
	String getContentType();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getContentType <em>Content Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Content Type</em>' attribute.
	 * @see #getContentType()
	 * @generated
	 */
	void setContentType(String value);

	/**
	 * Returns the value of the '<em><b>Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Extension</em>' attribute.
	 * @see #setExtension(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getResourceDescriptor_Extension()
	 * @model
	 * @generated
	 */
	String getExtension();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getExtension <em>Extension</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Extension</em>' attribute.
	 * @see #getExtension()
	 * @generated
	 */
	void setExtension(String value);

	/**
	 * Returns the value of the '<em><b>Factory Descriptor</b></em>' attribute.
	 * The default value is <code>""</code>.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Factory Descriptor</em>' attribute.
	 * @see #isSetFactoryDescriptor()
	 * @see #unsetFactoryDescriptor()
	 * @see #setFactoryDescriptor(Resource.Factory.Descriptor)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getResourceDescriptor_FactoryDescriptor()
	 * @model default="" unsettable="true" dataType="com.humanfactor.emf.emodel.ResourceFactoryDescriptor"
	 * @generated
	 */
	Resource.Factory.Descriptor getFactoryDescriptor();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getFactoryDescriptor <em>Factory Descriptor</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Factory Descriptor</em>' attribute.
	 * @see #isSetFactoryDescriptor()
	 * @see #unsetFactoryDescriptor()
	 * @see #getFactoryDescriptor()
	 * @generated
	 */
	void setFactoryDescriptor(Resource.Factory.Descriptor value);

	/**
	 * Unsets the value of the '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getFactoryDescriptor <em>Factory Descriptor</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isSetFactoryDescriptor()
	 * @see #getFactoryDescriptor()
	 * @see #setFactoryDescriptor(Resource.Factory.Descriptor)
	 * @generated
	 */
	void unsetFactoryDescriptor();

	/**
	 * Returns whether the value of the '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getFactoryDescriptor <em>Factory Descriptor</em>}' attribute is set.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return whether the value of the '<em>Factory Descriptor</em>' attribute is set.
	 * @see #unsetFactoryDescriptor()
	 * @see #getFactoryDescriptor()
	 * @see #setFactoryDescriptor(Resource.Factory.Descriptor)
	 * @generated
	 */
	boolean isSetFactoryDescriptor();

	/**
	 * Returns the value of the '<em><b>EModel</b></em>' reference.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.EModel#getResourceDescriptor <em>Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>EModel</em>' reference.
	 * @see #setEModel(EModel)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getResourceDescriptor_EModel()
	 * @see com.humanfactor.emf.emodel.EModel#getResourceDescriptor
	 * @model opposite="resourceDescriptor"
	 * @generated
	 */
	EModel getEModel();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getEModel <em>EModel</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>EModel</em>' reference.
	 * @see #getEModel()
	 * @generated
	 */
	void setEModel(EModel value);

	/**
	 * Returns the value of the '<em><b>Serialization Options</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.SerializationOption}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Serialization Options</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getResourceDescriptor_SerializationOptions()
	 * @model containment="true"
	 * @generated
	 */
	EList<SerializationOption> getSerializationOptions();

} // ResourceDescriptor
