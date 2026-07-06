/**
 */
package com.humanfactor.emf.emodel.manager.test.model.person110;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Person</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getLastName <em>Last Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getFirstName <em>First Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getGender <em>Gender</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getProfession <em>Profession</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getMemberId <em>Member Id</em>}</li>
 * </ul>
 * </p>
 *
 * @see com.humanfactor.emf.emodel.manager.test.model.person110.PersonPackage#getPerson()
 * @model
 * @generated
 */
public interface Person extends EObject {
	/**
	 * Returns the value of the '<em><b>Last Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Last Name</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Last Name</em>' attribute.
	 * @see #setLastName(String)
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.PersonPackage#getPerson_LastName()
	 * @model
	 * @generated
	 */
	String getLastName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getLastName <em>Last Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Last Name</em>' attribute.
	 * @see #getLastName()
	 * @generated
	 */
	void setLastName(String value);

	/**
	 * Returns the value of the '<em><b>First Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>First Name</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>First Name</em>' attribute.
	 * @see #setFirstName(String)
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.PersonPackage#getPerson_FirstName()
	 * @model
	 * @generated
	 */
	String getFirstName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getFirstName <em>First Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>First Name</em>' attribute.
	 * @see #getFirstName()
	 * @generated
	 */
	void setFirstName(String value);

	/**
	 * Returns the value of the '<em><b>Gender</b></em>' attribute.
	 * The literals are from the enumeration {@link com.humanfactor.emf.emodel.manager.test.model.person110.Gender}.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Gender</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Gender</em>' attribute.
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.Gender
	 * @see #setGender(Gender)
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.PersonPackage#getPerson_Gender()
	 * @model
	 * @generated
	 */
	Gender getGender();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getGender <em>Gender</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Gender</em>' attribute.
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.Gender
	 * @see #getGender()
	 * @generated
	 */
	void setGender(Gender value);

	/**
	 * Returns the value of the '<em><b>Profession</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Profession</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Profession</em>' attribute.
	 * @see #setProfession(String)
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.PersonPackage#getPerson_Profession()
	 * @model
	 * @generated
	 */
	String getProfession();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getProfession <em>Profession</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Profession</em>' attribute.
	 * @see #getProfession()
	 * @generated
	 */
	void setProfession(String value);

	/**
	 * Returns the value of the '<em><b>Member Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Member Id</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Member Id</em>' attribute.
	 * @see #setMemberId(int)
	 * @see com.humanfactor.emf.emodel.manager.test.model.person110.PersonPackage#getPerson_MemberId()
	 * @model
	 * @generated
	 */
	int getMemberId();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.person110.Person#getMemberId <em>Member Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Member Id</em>' attribute.
	 * @see #getMemberId()
	 * @generated
	 */
	void setMemberId(int value);

} // Person
