/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Option Key</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.OptionKey#getName <em>Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.OptionKey#getLiteral <em>Literal</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.OptionKey#getDataType <em>Data Type</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.OptionKey#isLoadOption <em>Load Option</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.OptionKey#isSaveOption <em>Save Option</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getOptionKey()
 * @model
 * @generated
 */
public interface OptionKey extends EObject {
	/**
	 * Returns the value of the '<em><b>Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Name</em>' attribute.
	 * @see #setName(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getOptionKey_Name()
	 * @model
	 * @generated
	 */
	String getName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.OptionKey#getName <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Name</em>' attribute.
	 * @see #getName()
	 * @generated
	 */
	void setName(String value);

	/**
	 * Returns the value of the '<em><b>Literal</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Literal</em>' attribute.
	 * @see #setLiteral(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getOptionKey_Literal()
	 * @model
	 * @generated
	 */
	String getLiteral();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.OptionKey#getLiteral <em>Literal</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Literal</em>' attribute.
	 * @see #getLiteral()
	 * @generated
	 */
	void setLiteral(String value);

	/**
	 * Returns the value of the '<em><b>Data Type</b></em>' attribute.
	 * The literals are from the enumeration {@link com.humanfactor.emf.emodel.OptionDataType}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Data Type</em>' attribute.
	 * @see com.humanfactor.emf.emodel.OptionDataType
	 * @see #setDataType(OptionDataType)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getOptionKey_DataType()
	 * @model required="true"
	 * @generated
	 */
	OptionDataType getDataType();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.OptionKey#getDataType <em>Data Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Data Type</em>' attribute.
	 * @see com.humanfactor.emf.emodel.OptionDataType
	 * @see #getDataType()
	 * @generated
	 */
	void setDataType(OptionDataType value);

	/**
	 * Returns the value of the '<em><b>Load Option</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Load Option</em>' attribute.
	 * @see #setLoadOption(boolean)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getOptionKey_LoadOption()
	 * @model
	 * @generated
	 */
	boolean isLoadOption();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.OptionKey#isLoadOption <em>Load Option</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Load Option</em>' attribute.
	 * @see #isLoadOption()
	 * @generated
	 */
	void setLoadOption(boolean value);

	/**
	 * Returns the value of the '<em><b>Save Option</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Save Option</em>' attribute.
	 * @see #setSaveOption(boolean)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getOptionKey_SaveOption()
	 * @model
	 * @generated
	 */
	boolean isSaveOption();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.OptionKey#isSaveOption <em>Save Option</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Save Option</em>' attribute.
	 * @see #isSaveOption()
	 * @generated
	 */
	void setSaveOption(boolean value);

} // OptionKey
