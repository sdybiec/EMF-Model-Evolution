/**
 */
package com.humanfactor.emf.emodel;


/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Dynamic Resource Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.DynamicResourceDescriptor#getType <em>Type</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getDynamicResourceDescriptor()
 * @model
 * @generated
 */
public interface DynamicResourceDescriptor extends ResourceDescriptor {
	/**
	 * Returns the value of the '<em><b>Type</b></em>' attribute.
	 * The literals are from the enumeration {@link com.humanfactor.emf.emodel.ResourceType}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Type</em>' attribute.
	 * @see com.humanfactor.emf.emodel.ResourceType
	 * @see #setType(ResourceType)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getDynamicResourceDescriptor_Type()
	 * @model
	 * @generated
	 */
	ResourceType getType();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.DynamicResourceDescriptor#getType <em>Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Type</em>' attribute.
	 * @see com.humanfactor.emf.emodel.ResourceType
	 * @see #getType()
	 * @generated
	 */
	void setType(ResourceType value);

} // DynamicResourceDescriptor
