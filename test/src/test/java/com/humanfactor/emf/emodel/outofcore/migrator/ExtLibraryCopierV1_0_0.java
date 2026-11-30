package com.humanfactor.emf.emodel.outofcore.migrator;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.outofcore.PartitionScopedVersionCopier;

/**
 * ExtLibrary 1.0.0 to 1.1.0: {@code Loan.bookTitle} is new, a copy of the lent book's title. The book is any book in
 * the model, so in a partitioned model it is often in another partition: the copier reads it through
 * {@link #neighbour}, which in the out-of-core path goes to the driver's bounded reader.
 */
public class ExtLibraryCopierV1_0_0 extends PartitionScopedVersionCopier {

	private static final long serialVersionUID = 1L;

	public ExtLibraryCopierV1_0_0(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	protected void migrateObject(EObject source, EObject copy) {
		if (!"Loan".equals(source.eClass().getName())) {
			return;
		}
		EObject item = (EObject) source.eGet(source.eClass().getEStructuralFeature("item"), false);
		EObject book = neighbour(item);
		if (book != null) {
			copy.eSet(copy.eClass().getEStructuralFeature("bookTitle"),
					book.eGet(book.eClass().getEStructuralFeature("title")));
		}
	}
}
