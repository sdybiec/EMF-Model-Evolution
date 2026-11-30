package com.humanfactor.emf.emodel.outofcore.migrator;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.outofcore.PartitionScopedVersionCopier;

/**
 * ExtLibrary 1.1.0 to 2.0.0: {@code Book.pages} is renamed {@code pageCount}, and {@code Loan.durationDays} is new,
 * computed from the loan's own checkout and due dates. Both are local to the object, so the step is L0.
 */
public class ExtLibraryCopierV1_1_0 extends PartitionScopedVersionCopier {

	private static final long serialVersionUID = 1L;

	private static final long DAY_MILLIS = 24L * 60 * 60 * 1000;

	public ExtLibraryCopierV1_1_0(EModel targetEModel) {
		super(targetEModel);
		declareFeatureRename("Book", "pages", "pageCount");
	}

	@Override
	protected void migrateObject(EObject source, EObject copy) {
		if (!"Loan".equals(source.eClass().getName())) {
			return;
		}
		long checkout = (Long) source.eGet(source.eClass().getEStructuralFeature("checkoutDate"));
		long due = (Long) source.eGet(source.eClass().getEStructuralFeature("dueDate"));
		copy.eSet(copy.eClass().getEStructuralFeature("durationDays"), (int) ((due - checkout) / DAY_MILLIS));
	}
}
