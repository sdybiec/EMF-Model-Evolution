/**
 */
package com.humanfactor.emf.emodel.manager.test.model.library215;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Writer</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getFirstName <em>First Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getLastName <em>Last Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getBooks <em>Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getBirthYear <em>Birth Year</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getDeathYear <em>Death Year</em>}</li>
 * </ul>
 * </p>
 *
 * @see com.humanfactor.emf.emodel.manager.test.model.library215.LibraryPackage#getWriter()
 * @model
 * @generated
 */
public interface Writer extends EObject {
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
	 * @see com.humanfactor.emf.emodel.manager.test.model.library215.LibraryPackage#getWriter_FirstName()
	 * @model
	 * @generated
	 */
	String getFirstName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getFirstName <em>First Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>First Name</em>' attribute.
	 * @see #getFirstName()
	 * @generated
	 */
	void setFirstName(String value);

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
	 * @see com.humanfactor.emf.emodel.manager.test.model.library215.LibraryPackage#getWriter_LastName()
	 * @model
	 * @generated
	 */
	String getLastName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getLastName <em>Last Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Last Name</em>' attribute.
	 * @see #getLastName()
	 * @generated
	 */
	void setLastName(String value);

	/**
	 * Returns the value of the '<em><b>Books</b></em>' reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.manager.test.model.library215.Book}.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.manager.test.model.library215.Book#getAuthor <em>Author</em>}'.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Books</em>' reference list isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Books</em>' reference list.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library215.LibraryPackage#getWriter_Books()
	 * @see com.humanfactor.emf.emodel.manager.test.model.library215.Book#getAuthor
	 * @model opposite="author"
	 * @generated
	 */
	EList<Book> getBooks();

	/**
	 * Returns the value of the '<em><b>Birth Year</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Birth Year</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Birth Year</em>' attribute.
	 * @see #setBirthYear(int)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library215.LibraryPackage#getWriter_BirthYear()
	 * @model
	 * @generated
	 */
	int getBirthYear();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getBirthYear <em>Birth Year</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Birth Year</em>' attribute.
	 * @see #getBirthYear()
	 * @generated
	 */
	void setBirthYear(int value);

	/**
	 * Returns the value of the '<em><b>Death Year</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <p>
	 * If the meaning of the '<em>Death Year</em>' attribute isn't clear,
	 * there really should be more of a description here...
	 * </p>
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Death Year</em>' attribute.
	 * @see #setDeathYear(int)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library215.LibraryPackage#getWriter_DeathYear()
	 * @model
	 * @generated
	 */
	int getDeathYear();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library215.Writer#getDeathYear <em>Death Year</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Death Year</em>' attribute.
	 * @see #getDeathYear()
	 * @generated
	 */
	void setDeathYear(int value);

} // Writer
