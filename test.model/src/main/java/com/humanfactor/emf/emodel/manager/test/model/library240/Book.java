/**
 */
package com.humanfactor.emf.emodel.manager.test.model.library240;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Book</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getTitle <em>Title</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getPages <em>Pages</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getCategory <em>Category</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getAuthor <em>Author</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.manager.test.model.library240.LibraryPackage#getBook()
 * @model
 * @generated
 */
public interface Book extends EObject {
	/**
	 * Returns the value of the '<em><b>Title</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Title</em>' attribute.
	 * @see #setTitle(String)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.LibraryPackage#getBook_Title()
	 * @model
	 * @generated
	 */
	String getTitle();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getTitle <em>Title</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Title</em>' attribute.
	 * @see #getTitle()
	 * @generated
	 */
	void setTitle(String value);

	/**
	 * Returns the value of the '<em><b>Pages</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Pages</em>' attribute.
	 * @see #setPages(String)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.LibraryPackage#getBook_Pages()
	 * @model
	 * @generated
	 */
	String getPages();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getPages <em>Pages</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Pages</em>' attribute.
	 * @see #getPages()
	 * @generated
	 */
	void setPages(String value);

	/**
	 * Returns the value of the '<em><b>Category</b></em>' attribute.
	 * The literals are from the enumeration {@link com.humanfactor.emf.emodel.manager.test.model.library240.BookCategory}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Category</em>' attribute.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.BookCategory
	 * @see #setCategory(BookCategory)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.LibraryPackage#getBook_Category()
	 * @model
	 * @generated
	 */
	BookCategory getCategory();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getCategory <em>Category</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Category</em>' attribute.
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.BookCategory
	 * @see #getCategory()
	 * @generated
	 */
	void setCategory(BookCategory value);

	/**
	 * Returns the value of the '<em><b>Author</b></em>' reference.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.manager.test.model.library240.Writer#getBooks <em>Books</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Author</em>' reference.
	 * @see #setAuthor(Writer)
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.LibraryPackage#getBook_Author()
	 * @see com.humanfactor.emf.emodel.manager.test.model.library240.Writer#getBooks
	 * @model opposite="books" required="true"
	 * @generated
	 */
	Writer getAuthor();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.manager.test.model.library240.Book#getAuthor <em>Author</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Author</em>' reference.
	 * @see #getAuthor()
	 * @generated
	 */
	void setAuthor(Writer value);

} // Book
