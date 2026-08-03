package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Upgrades Library instances from v1.1.0 to v2.0.0. The multiplicity-many {@code books} containment becomes a
 * FeatureMap split across two new groups, {@code borrowedBooks} and {@code returnedBooks}; the source books
 * are partitioned into them (every tenth book borrowed, the rest returned). The reflective twin of the
 * corpus's type-safe copier — the same partition, expressed with {@link ReflectiveEMFUtils} instead of the
 * generated {@code library200} types.
 */
public class LibraryUpgradeNameMatchingCopierV1_1_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV1_1_0.class);

	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		logger.debug("sourceEObject is class: " + sourceEObject.eClass().getName());
		logger.debug("copiedEObject is class: " + copiedEObject.eClass().getName());
	}

	/**
	 * Intercepts the {@code Library.books} containment: instead of the base copier's like-for-like copy, each
	 * source book is copied and placed into either the target's {@code borrowedBooks} or {@code returnedBooks}
	 * group. Everything else defers to the base.
	 */
	@Override
	protected void copyContainment(EReference reference, EObject object, EObject copyEObject) {
		if (object.eClass().getName().equals("Library") && reference.getName().equals("books")) {
			try {
				List<EObject> books = ReflectiveEMFUtils.eGetAsEObjectList(object, "books");
				for (int i = 0; i < books.size(); i++) {
					EObject targetBook = copy(books.get(i));
					if (i % 10 == 0) {
						ReflectiveEMFUtils.eAdd(copyEObject, "borrowedBooks", targetBook);
					} else {
						ReflectiveEMFUtils.eAdd(copyEObject, "returnedBooks", targetBook);
					}
				}
			} catch (ReflectiveException e) {
				error(new EPackageEvolutionFactoryException(e, object, copyEObject, targetEModel));
			}
		} else {
			super.copyContainment(reference, object, copyEObject);
		}
	}

	public LibraryUpgradeNameMatchingCopierV1_1_0(EModel targetEModel) {
		super(targetEModel);
	}
}
