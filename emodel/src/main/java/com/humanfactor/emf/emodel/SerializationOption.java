/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Serialization Option</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.SerializationOption#getKey <em>Key</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.SerializationOption#getValue <em>Value</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.SerializationOption#getValueObject <em>Value Object</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getSerializationOption()
 * @model
 * @generated
 */
public interface SerializationOption extends EObject {
	/**
	 * Returns the value of the '<em><b>Key</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Key</em>' reference.
	 * @see #setKey(OptionKey)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getSerializationOption_Key()
	 * @model
	 * @generated
	 */
	OptionKey getKey();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.SerializationOption#getKey <em>Key</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Key</em>' reference.
	 * @see #getKey()
	 * @generated
	 */
	void setKey(OptionKey value);

	/**
	 * Returns the value of the '<em><b>Value</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Value</em>' attribute.
	 * @see #setValue(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getSerializationOption_Value()
	 * @model
	 * @generated
	 */
	String getValue();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.SerializationOption#getValue <em>Value</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Value</em>' attribute.
	 * @see #getValue()
	 * @generated
	 */
	void setValue(String value);

	/**
	 * Returns the value of the '<em><b>Value Object</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Value Object</em>' attribute.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getSerializationOption_ValueObject()
	 * @model dataType="com.humanfactor.emf.emodel.Object" transient="true" changeable="false" volatile="true" derived="true"
	 * @generated
	 */
	Object getValueObject();

} // SerializationOption
