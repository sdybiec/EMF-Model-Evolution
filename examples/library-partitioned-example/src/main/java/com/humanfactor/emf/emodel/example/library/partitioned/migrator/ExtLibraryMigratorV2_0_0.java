package com.humanfactor.emf.emodel.example.library.partitioned.migrator;

import java.util.Collections;
import java.util.Iterator;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_0_0.extlib.ExtLibraryPackage;
import com.humanfactor.emf.emodel.example.library.partitioned.model.v2_0_0.extlib.Loan;
import com.humanfactor.emf.emodel.example.library.partitioned.upgrade.ExtLibraryCopierV2_0_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.MovePlan;
import com.humanfactor.emf.emodel.upgrade.copier.MovePlanner;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * ExtLibrary 2.0.0 → 2.1.0. L2: a loan now belongs to the branch that holds the book it lends. A loan of a book in
 * another branch moves to that branch's {@code loans}: in a model partitioned per branch, to another partition.
 * <p>
 * {@link #planMoves} says which loans move where, one partition at a time, at 2.0.0: it gets a partition's root,
 * and must not resolve a link into another partition. A loan's book in another branch is a proxy; the loan moves to
 * <em>the container of</em> that book, which the driver finds when it applies the move. Full-DOM, the same plan is
 * applied to the whole model.
 */
@MigrationLocality(Locality.L2)
public class ExtLibraryMigratorV2_0_0 extends CopierMigrator implements MovePlanner {

	public ExtLibraryMigratorV2_0_0() {
		super("http://www.humanfactor.com/ExtLibrary/2.0.0", "http://www.humanfactor.com/ExtLibrary/2.1.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new ExtLibraryCopierV2_0_0(targetEModel);
	}

	@Override
	public void planMoves(EObject root, MovePlan plan) {
		for (Iterator<EObject> it = EcoreUtil.getAllProperContents(Collections.singleton(root), false); it.hasNext();) {
			EObject object = it.next();
			if (!(object instanceof Loan)) {
				continue;
			}
			Loan loan = (Loan) object;
			// Without resolving: a book in another partition stays a proxy.
			EObject book = (EObject) loan.eGet(ExtLibraryPackage.Literals.LOAN__ITEM, false);
			if (book == null) {
				continue;
			}
			if (book.eIsProxy()) {
				// In another partition, so in another branch: the loan goes to the branch that holds the book.
				plan.moveToContainerOf(loan, book, "loans");
			} else if (book.eContainer() != loan.eContainer()) {
				// In this partition, but in another branch (a branch nested in this one, say).
				plan.move(loan, book.eContainer(), "loans");
			}
		}
	}
}
