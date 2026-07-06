package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.util.List;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.manager.test.model.library110.Book;
import com.humanfactor.emf.emodel.manager.test.model.library110.Library;

public class LibraryUpgradeNameMatchingCopierV1_1_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = Logger.getLogger(LibraryUpgradeNameMatchingCopierV1_1_0.class);

	Pattern birthAndDeathDatePattern = Pattern.compile("\\d+-\\d+");
	Pattern birthDateOnlyPattern = Pattern.compile("\\d+-");

	/*
	 * Upgrades from v1.1.0 to v2.0.0
	 */

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		// TODO Remove duplicate Person objects
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
		// EObject copiedRegatta = copiedEObject;

	}

	/*
	 * The multiplicity-many books feature changed to be a FeatureMap with borrowedBooks and
	 * returnedBooks as new features. The books in the old source list are split into these two new
	 * categories. Also this EPackage was loaded from the generated classes, so we can use type safe
	 * syntax vs. dynamic EMF
	 * 
	 * (non-Javadoc)
	 * 
	 * @see org.eclipse.emf.ecore.util.EcoreUtil.Copier#copyContainment(org.eclipse
	 * .emf.ecore.EReference, org.eclipse.emf.ecore.EObject, org.eclipse.emf.ecore.EObject)
	 */
	@Override
	protected void copyContainment(EReference reference, EObject object, EObject copyEObject) {
		if (object.eClass().getName().equals("Library") && reference.getName().equals("books")) {
			Library sourceLibrary = (Library) object;
			com.humanfactor.emf.emodel.manager.test.model.library200.Library targetLibrary = (com.humanfactor.emf.emodel.manager.test.model.library200.Library) copyEObject;

			// Move every 10th book to the borrowed list
			List<Book> books = sourceLibrary.getBooks();
			for (Book book : books) {
				com.humanfactor.emf.emodel.manager.test.model.library200.Book targetBook = (com.humanfactor.emf.emodel.manager.test.model.library200.Book) copy(book);
				if (books.indexOf(book) % 10 == 0) {
					targetLibrary.getBorrowedBooks().add(targetBook);
				} else {
					targetLibrary.getReturnedBooks().add(targetBook);
				}
			}
		} else {
			super.copyContainment(reference, object, copyEObject);
		}
	}

	public LibraryUpgradeNameMatchingCopierV1_1_0(EModel targetEModel) {
		super(targetEModel);
		// TODO Auto-generated constructor stub
	}

}
