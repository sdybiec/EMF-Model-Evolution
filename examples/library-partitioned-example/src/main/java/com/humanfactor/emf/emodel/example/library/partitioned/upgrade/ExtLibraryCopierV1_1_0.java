package com.humanfactor.emf.emodel.example.library.partitioned.upgrade;

import java.util.Map;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v1_1_0.extlib.Loan;

/**
 * ExtLibrary 1.1.0 → 2.0.0: {@code Book.pages} is renamed {@code pageCount}, a declared rename; a loan's new
 * {@code durationDays} follows from its own dates. Reads and writes only the objects it copies: L0.
 */
public class ExtLibraryCopierV1_1_0 extends BaseExtLibraryCopier {

	private static final long serialVersionUID = 1L;
	private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

	public ExtLibraryCopierV1_1_0(EModel targetEModel) {
		super(targetEModel);
		declareFeatureRename("Book", "pages", "pageCount");
	}

	@Override
	public void finalize(EObject sourceRoot, EObject copiedRoot) {
		for (Map.Entry<EObject, EObject> entry : entrySet()) {
			if (entry.getKey() instanceof Loan && !entry.getKey().eIsProxy()) {
				Loan loan = (Loan) entry.getKey();
				((com.humanfactor.emf.emodel.example.library.partitioned.model.v2_0_0.extlib.Loan) entry.getValue())
						.setDurationDays((int) ((loan.getDueDate() - loan.getCheckoutDate()) / DAY_MILLIS));
			}
		}
	}
}
