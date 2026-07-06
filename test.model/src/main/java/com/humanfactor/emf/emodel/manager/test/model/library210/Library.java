/**
 */
package com.humanfactor.emf.emodel.manager.test.model.library210;

import com.humanfactor.emf.emodel.manager.test.model.library210.person100.Person;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

import org.eclipse.emf.ecore.util.FeatureMap;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Library</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getName <em>Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getWriters <em>Writers</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getBooks <em>Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getBorrowedBooks <em>Borrowed Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getReturnedBooks <em>Returned Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getPatrons <em>Patrons</em>}</li>
 * </ul>
 * </p>
 *
 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary()
 * @model
 * @generated
 */
public interface Library extends EObject {
	/**
	 * Returns the value of the '<em><b>Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Name</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Name</em>' attribute.
	 * @see #setName(String)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary_Name()
	 * @model
	 * @generated
	 */
	String getName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library210.Library#getName <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Name</em>' attribute.
	 * @see #getName()
	 * @generated
	 */
	void setName(String value);

	/**
	 * Returns the value of the '<em><b>Writers</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.manager.test.model.library210.Writer}.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Writers</em>' containment reference list isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Writers</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary_Writers()
	 * @model containment="true"
	 * @generated
	 */
	EList<Writer> getWriters();

	/**
	 * Returns the value of the '<em><b>Books</b></em>' attribute list.
	 * The list contents are of type {@link org.eclipse.emf.ecore.util.FeatureMap.Entry}.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Books</em>' attribute list isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Books</em>' attribute list.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary_Books()
	 * @model dataType="org.eclipse.emf.ecore.EFeatureMapEntry" many="true"
	 *        extendedMetaData="kind='group'"
	 * @generated
	 */
	FeatureMap getBooks();

	/**
	 * Returns the value of the '<em><b>Borrowed Books</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.manager.test.model.library210.Book}.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Borrowed Books</em>' containment reference list isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Borrowed Books</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary_BorrowedBooks()
	 * @model containment="true" transient="true" volatile="true" derived="true"
	 *        extendedMetaData="group='#books'"
	 * @generated
	 */
	EList<Book> getBorrowedBooks();

	/**
	 * Returns the value of the '<em><b>Returned Books</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.manager.test.model.library210.Book}.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Returned Books</em>' containment reference list isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Returned Books</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary_ReturnedBooks()
	 * @model containment="true" transient="true" volatile="true" derived="true"
	 *        extendedMetaData="group='#books'"
	 * @generated
	 */
	EList<Book> getReturnedBooks();

	/**
	 * Returns the value of the '<em><b>Patrons</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.manager.test.model.library210.person100.Person}.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Patrons</em>' containment reference list isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Patrons</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage#getLibrary_Patrons()
	 * @model containment="true"
	 * @generated
	 */
	EList<Person> getPatrons();

} // Library
