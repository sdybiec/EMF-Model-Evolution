package com.humanfactor.emf.emodel.example.library.dynamic.upgrade;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveEMFUtils;
import com.humanfactor.emf.emodel.epackage.util.ReflectiveException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Upgrades Library instances from v2.3.0 to v2.4.0 — the reflective twin of the corpus's type-safe copier.
 * Two schema changes drive it:
 * <ul>
 * <li><b>Containment merge</b> — 2.3.0 stores books in a FeatureMap split across
 * {@code borrowedBooks}/{@code returnedBooks}; 2.4.0 has a single plain {@code books} containment. The two
 * sub-lists are merged into it (the inverse of the 1.1.0 → 2.0.0 split).</li>
 * <li><b>Attribute type change</b> — {@code Book.pages} goes from {@code EInt} to {@code EString}; the int is
 * rendered to its string form.</li>
 * </ul>
 * Three hooks cooperate: {@link #copyAttribute} skips the FeatureMap {@code books} attribute and converts
 * {@code pages}; {@link #copyReferences} skips FeatureMap features while still linking ordinary
 * cross-references; and {@link #finalize} performs the merge, restoring each book's {@code author}.
 */
public class LibraryUpgradeNameMatchingCopierV2_3_0 extends BaseLibraryVersionCopier {

	private static final long serialVersionUID = 1L;
	private static Logger logger = LoggerFactory.getLogger(LibraryUpgradeNameMatchingCopierV2_3_0.class);

	public LibraryUpgradeNameMatchingCopierV2_3_0(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected void copyAttribute(EAttribute sourceEAttribute, EObject sourceEObject, EObject targetEObject) {
		String name = sourceEAttribute.getName();
		// The source 'books' FeatureMap group has no counterpart on the target (its plain 'books'
		// containment is populated in finalize); skip it so the base copier does not try to cast the
		// target reference to an EAttribute.
		if (name.equals("books")) {
			return;
		}
		// Attribute type change: Book.pages EInt -> EString.
		if (name.equals("pages") && sourceEObject.eIsSet(sourceEAttribute)) {
			EStructuralFeature targetFeature = getTarget(sourceEAttribute);
			if (targetFeature != null) {
				Object value = sourceEObject.eGet(sourceEAttribute);
				targetEObject.eSet(targetFeature, value == null ? null : String.valueOf(value));
			}
			return;
		}
		super.copyAttribute(sourceEAttribute, sourceEObject, targetEObject);
	}

	/**
	 * Links ordinary cross-references but skips FeatureMap features, which the target has no counterpart for.
	 */
	@Override
	public void copyReferences() {
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			EObject sourceEObject = entry.getKey();
			EObject targetEObject = entry.getValue();
			EClass eClass = sourceEObject.eClass();
			for (int i = 0, size = eClass.getFeatureCount(); i < size; ++i) {
				EStructuralFeature feature = eClass.getEStructuralFeature(i);
				if (feature.isChangeable() && !feature.isDerived() && feature instanceof EReference) {
					EReference reference = (EReference) feature;
					if (!reference.isContainment() && !reference.isContainer()) {
						copyReference(reference, sourceEObject, targetEObject);
					}
				}
			}
		}
	}

	@Override
	public void finalize(EObject sourceEObject, EObject copiedEObject) {
		if (!sourceEObject.eClass().getName().equals("Library")) {
			return;
		}
		try {
			int merged = mergeBooks(ReflectiveEMFUtils.eGetAsEObjectList(sourceEObject, "borrowedBooks"), copiedEObject);
			merged += mergeBooks(ReflectiveEMFUtils.eGetAsEObjectList(sourceEObject, "returnedBooks"), copiedEObject);
			// The books are copied here, after the migrator carried the XMI IDs over: carry theirs too, so links to
			// them from other partitions still name them.
			copyXMIIDs();
			logger.debug("Merged " + merged + " books into the single 2.4.0 'books' containment");
		} catch (ReflectiveException e) {
			error(new EPackageEvolutionFactoryException(e, sourceEObject, copiedEObject, targetEModel));
		}
	}

	/**
	 * Copies each source book into the target's merged {@code books}, restoring its author. The author is read
	 * without resolving, and set to its {@link #counterpart}: its copy, or, when the model is migrated one partition
	 * at a time and the writer is in another partition, a proxy of the 2.4.0 Writer with the same URI.
	 */
	private int mergeBooks(List<EObject> sourceBooks, EObject target) throws ReflectiveException {
		for (EObject sourceBook : sourceBooks) {
			EObject targetBook = copy(sourceBook);
			EStructuralFeature author = sourceBook.eClass().getEStructuralFeature("author");
			EObject targetAuthor = counterpart((EObject) sourceBook.eGet(author, false));
			if (targetAuthor != null) {
				ReflectiveEMFUtils.eSet(targetBook, "author", targetAuthor);
			}
			ReflectiveEMFUtils.eAdd(target, "books", targetBook);
		}
		return sourceBooks.size();
	}
}
