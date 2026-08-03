package com.humanfactor.emf.emodel.example.library.generated.upgrade;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.test.model.library.Book;
import com.humanfactor.emf.emodel.test.model.library.Library;
import com.humanfactor.emf.emodel.test.model.library.Writer;

/**
 * Upgrades Library instances from v2.3.0 to v2.4.0.
 *
 * <p>Type-safe copier over generated models (source = the "current" version-free model,
 * target = {@code library240}). It exercises two schema-change kinds not covered earlier
 * in the lineage:
 * <ul>
 * <li><b>Containment merge</b> — 2.3.0 stores books in a FeatureMap group split across
 * {@code borrowedBooks}/{@code returnedBooks}; 2.4.0 has a single plain {@code books}
 * containment. The two sub-lists are merged into it (the inverse of the 1.1.0 -&gt; 2.0.0
 * split in {@code …CopierV1_1_0}).</li>
 * <li><b>Attribute type change</b> — {@code Book.pages} changes from {@code EInt} to
 * {@code EString}; the int value is rendered to its string form.</li>
 * </ul>
 *
 * <p>Because the source books live in a FeatureMap (whose entries the framework would try
 * to copy into a like FeatureMap on the target, which no longer exists), three hooks
 * cooperate: {@link #copyAttribute} skips the FeatureMap {@code books} attribute and
 * converts {@code pages}; {@link #copyReferences} skips FeatureMap features while still
 * linking ordinary cross-references; and {@link #finalize} performs the merge, copying each
 * source book and re-establishing its {@code author} (which restores the {@code Writer.books}
 * opposite).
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
		// The source 'books' FeatureMap group has no counterpart on the target (its plain
		// 'books' containment is populated in finalize); skip it so the base copier does not
		// try to cast the target reference to an EAttribute.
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
	 * Links ordinary cross-references but skips FeatureMap features. Mirrors
	 * {@code VersionCopier.copyReferences} minus its FeatureMap branch, which would fail
	 * here because the target has no FeatureMap counterpart for the source {@code books}
	 * group.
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
		if (!(sourceEObject instanceof Library)) {
			return;
		}
		Library source = (Library) sourceEObject;
		com.humanfactor.emf.emodel.manager.test.model.library240.Library target =
				(com.humanfactor.emf.emodel.manager.test.model.library240.Library) copiedEObject;

		int merged = mergeBooks(source.getBorrowedBooks(), target);
		merged += mergeBooks(source.getReturnedBooks(), target);
		logger.debug("Merged " + merged + " books into the single 2.4.0 'books' containment");
	}

	/** Copies each source book into the target's merged {@code books}, restoring its author. */
	private int mergeBooks(java.util.List<Book> sourceBooks,
			com.humanfactor.emf.emodel.manager.test.model.library240.Library target) {
		for (Book sourceBook : sourceBooks) {
			com.humanfactor.emf.emodel.manager.test.model.library240.Book targetBook =
					(com.humanfactor.emf.emodel.manager.test.model.library240.Book) copy(sourceBook);
			Writer sourceAuthor = sourceBook.getAuthor();
			if (sourceAuthor != null) {
				targetBook.setAuthor(
						(com.humanfactor.emf.emodel.manager.test.model.library240.Writer) get(sourceAuthor));
			}
			target.getBooks().add(targetBook);
		}
		return sourceBooks.size();
	}
}
