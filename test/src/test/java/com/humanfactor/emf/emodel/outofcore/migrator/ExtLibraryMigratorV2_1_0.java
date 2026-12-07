package com.humanfactor.emf.emodel.outofcore.migrator;

import java.util.Collections;
import java.util.Iterator;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.MovePlan;
import com.humanfactor.emf.emodel.upgrade.copier.MovePlanner;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * ExtLibrary 2.1.0 to 2.2.0. L2: a loan now belongs to the branch that holds its book, so each loan of a book in
 * another branch moves to that branch's {@code loans}, and so, in a model partitioned by branch, to another
 * partition.
 */
@MigrationLocality(Locality.L2)
public class ExtLibraryMigratorV2_1_0 extends CopierMigrator implements MovePlanner {

	public ExtLibraryMigratorV2_1_0() {
		super("http://www.humanfactor.com/ExtLibrary/2.1.0", "http://www.humanfactor.com/ExtLibrary/2.2.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new ExtLibraryCopierV2_1_0(targetEModel);
	}

	@Override
	public void planMoves(EObject root, MovePlan plan) {
		for (Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(root), false); it.hasNext();) {
			EObject loan = it.next();
			if (!"Loan".equals(loan.eClass().getName())) {
				continue;
			}
			EStructuralFeature item = loan.eClass().getEStructuralFeature("item");
			EObject book = (EObject) loan.eGet(item, false);
			if (book == null) {
				continue;
			}
			if (book.eIsProxy()) {
				// In another partition: so in another branch, whose library is the book's container.
				plan.moveToContainerOf(loan, book, "loans");
			} else if (book.eContainer() != loan.eContainer()) {
				plan.move(loan, book.eContainer(), "loans");
			}
		}
	}
}
