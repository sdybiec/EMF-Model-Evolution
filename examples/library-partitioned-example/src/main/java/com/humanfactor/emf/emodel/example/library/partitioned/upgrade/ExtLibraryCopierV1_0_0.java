package com.humanfactor.emf.emodel.example.library.partitioned.upgrade;

import java.util.Map;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Book;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.ExtLibraryPackage;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_0_0.extlib.Loan;

/**
 * ExtLibrary 1.0.0 → 1.1.0: a loan's new {@code bookTitle} is its book's title. The book is any book in the model,
 * so in a partitioned model it is often in another partition: the copier reads it without resolving, and gets it
 * through {@link #neighbour}, which out-of-core goes to the driver's bounded reader and full-DOM is the book itself.
 * Type-safe: the source objects are the generated 1.0.0 classes, the copies the generated 1.1.0 ones.
 */
public class ExtLibraryCopierV1_0_0 extends BaseExtLibraryCopier {

	private static final long serialVersionUID = 1L;

	public ExtLibraryCopierV1_0_0(EModel targetEModel) {
		super(targetEModel);
	}

	@Override
	public void finalize(EObject sourceRoot, EObject copiedRoot) {
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			if (!(entry.getKey() instanceof Loan) || entry.getKey().eIsProxy()) {
				continue;
			}
			Loan loan = (Loan) entry.getKey();
			EObject item = (EObject) loan.eGet(ExtLibraryPackage.Literals.LOAN__ITEM, false);
			Book book = (Book) neighbour(item);
			if (book != null) {
				((com.humanfactor.emf.emodel.example.library.partitioned.model.v1_1_0.extlib.Loan) entry.getValue())
						.setBookTitle(book.getTitle());
			}
		}
	}
}
