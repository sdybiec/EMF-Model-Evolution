/**
 */
package com.humanfactor.emf.emodel.manager.test.model.library210.impl;

import com.humanfactor.emf.emodel.manager.test.model.library210.Book;
import com.humanfactor.emf.emodel.manager.test.model.library210.Library;
import com.humanfactor.emf.emodel.manager.test.model.library210.LibraryPackage;
import com.humanfactor.emf.emodel.manager.test.model.library210.Writer;

import com.humanfactor.emf.emodel.manager.test.model.library210.person100.Person;

import java.util.Collection;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;

import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import org.eclipse.emf.ecore.util.BasicFeatureMap;
import org.eclipse.emf.ecore.util.EObjectContainmentEList;
import org.eclipse.emf.ecore.util.FeatureMap;
import org.eclipse.emf.ecore.util.InternalEList;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Library</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.impl.LibraryImpl#getName <em>Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.impl.LibraryImpl#getWriters <em>Writers</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.impl.LibraryImpl#getBooks <em>Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.impl.LibraryImpl#getBorrowedBooks <em>Borrowed Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.impl.LibraryImpl#getReturnedBooks <em>Returned Books</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.manager.test.model.library210.impl.LibraryImpl#getPatrons <em>Patrons</em>}</li>
 * </ul>
 * </p>
 *
 * @generated
 */
public class LibraryImpl extends EObjectImpl implements Library {
	/**
	 * The default value of the '{@link #getName() <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getName()
	 * @generated
	 * @ordered
	 */
	protected static final String NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getName() <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getName()
	 * @generated
	 * @ordered
	 */
	protected String name = NAME_EDEFAULT;

	/**
	 * The cached value of the '{@link #getWriters() <em>Writers</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getWriters()
	 * @generated
	 * @ordered
	 */
	protected EList<Writer> writers;

	/**
	 * The cached value of the '{@link #getBooks() <em>Books</em>}' attribute list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getBooks()
	 * @generated
	 * @ordered
	 */
	protected FeatureMap books;

	/**
	 * The cached value of the '{@link #getPatrons() <em>Patrons</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getPatrons()
	 * @generated
	 * @ordered
	 */
	protected EList<Person> patrons;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected LibraryImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return LibraryPackage.Literals.LIBRARY;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getName() {
		return name;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setName(String newName) {
		String oldName = name;
		name = newName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, LibraryPackage.LIBRARY__NAME, oldName, name));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<Writer> getWriters() {
		if (writers == null) {
			writers = new EObjectContainmentEList<Writer>(Writer.class, this, LibraryPackage.LIBRARY__WRITERS);
		}
		return writers;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public FeatureMap getBooks() {
		if (books == null) {
			books = new BasicFeatureMap(this, LibraryPackage.LIBRARY__BOOKS);
		}
		return books;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<Book> getBorrowedBooks() {
		return getBooks().list(LibraryPackage.Literals.LIBRARY__BORROWED_BOOKS);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<Book> getReturnedBooks() {
		return getBooks().list(LibraryPackage.Literals.LIBRARY__RETURNED_BOOKS);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<Person> getPatrons() {
		if (patrons == null) {
			patrons = new EObjectContainmentEList<Person>(Person.class, this, LibraryPackage.LIBRARY__PATRONS);
		}
		return patrons;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case LibraryPackage.LIBRARY__WRITERS:
				return ((InternalEList<?>)getWriters()).basicRemove(otherEnd, msgs);
			case LibraryPackage.LIBRARY__BOOKS:
				return ((InternalEList<?>)getBooks()).basicRemove(otherEnd, msgs);
			case LibraryPackage.LIBRARY__BORROWED_BOOKS:
				return ((InternalEList<?>)getBorrowedBooks()).basicRemove(otherEnd, msgs);
			case LibraryPackage.LIBRARY__RETURNED_BOOKS:
				return ((InternalEList<?>)getReturnedBooks()).basicRemove(otherEnd, msgs);
			case LibraryPackage.LIBRARY__PATRONS:
				return ((InternalEList<?>)getPatrons()).basicRemove(otherEnd, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case LibraryPackage.LIBRARY__NAME:
				return getName();
			case LibraryPackage.LIBRARY__WRITERS:
				return getWriters();
			case LibraryPackage.LIBRARY__BOOKS:
				if (coreType) return getBooks();
				return ((FeatureMap.Internal)getBooks()).getWrapper();
			case LibraryPackage.LIBRARY__BORROWED_BOOKS:
				return getBorrowedBooks();
			case LibraryPackage.LIBRARY__RETURNED_BOOKS:
				return getReturnedBooks();
			case LibraryPackage.LIBRARY__PATRONS:
				return getPatrons();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case LibraryPackage.LIBRARY__NAME:
				setName((String)newValue);
				return;
			case LibraryPackage.LIBRARY__WRITERS:
				getWriters().clear();
				getWriters().addAll((Collection<? extends Writer>)newValue);
				return;
			case LibraryPackage.LIBRARY__BOOKS:
				((FeatureMap.Internal)getBooks()).set(newValue);
				return;
			case LibraryPackage.LIBRARY__BORROWED_BOOKS:
				getBorrowedBooks().clear();
				getBorrowedBooks().addAll((Collection<? extends Book>)newValue);
				return;
			case LibraryPackage.LIBRARY__RETURNED_BOOKS:
				getReturnedBooks().clear();
				getReturnedBooks().addAll((Collection<? extends Book>)newValue);
				return;
			case LibraryPackage.LIBRARY__PATRONS:
				getPatrons().clear();
				getPatrons().addAll((Collection<? extends Person>)newValue);
				return;
		}
		super.eSet(featureID, newValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
			case LibraryPackage.LIBRARY__NAME:
				setName(NAME_EDEFAULT);
				return;
			case LibraryPackage.LIBRARY__WRITERS:
				getWriters().clear();
				return;
			case LibraryPackage.LIBRARY__BOOKS:
				getBooks().clear();
				return;
			case LibraryPackage.LIBRARY__BORROWED_BOOKS:
				getBorrowedBooks().clear();
				return;
			case LibraryPackage.LIBRARY__RETURNED_BOOKS:
				getReturnedBooks().clear();
				return;
			case LibraryPackage.LIBRARY__PATRONS:
				getPatrons().clear();
				return;
		}
		super.eUnset(featureID);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case LibraryPackage.LIBRARY__NAME:
				return NAME_EDEFAULT == null ? name != null : !NAME_EDEFAULT.equals(name);
			case LibraryPackage.LIBRARY__WRITERS:
				return writers != null && !writers.isEmpty();
			case LibraryPackage.LIBRARY__BOOKS:
				return books != null && !books.isEmpty();
			case LibraryPackage.LIBRARY__BORROWED_BOOKS:
				return !getBorrowedBooks().isEmpty();
			case LibraryPackage.LIBRARY__RETURNED_BOOKS:
				return !getReturnedBooks().isEmpty();
			case LibraryPackage.LIBRARY__PATRONS:
				return patrons != null && !patrons.isEmpty();
		}
		return super.eIsSet(featureID);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuffer result = new StringBuffer(super.toString());
		result.append(" (name: ");
		result.append(name);
		result.append(", books: ");
		result.append(books);
		result.append(')');
		return result.toString();
	}

} //LibraryImpl
