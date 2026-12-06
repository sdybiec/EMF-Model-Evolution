package com.humanfactor.emf.emodel.outofcore.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/** ExtLibrary 2.0.0 to 2.1.0. L1: a book's new {@code authorName} is read from its author, often in the root. */
@MigrationLocality(Locality.L1)
public class ExtLibraryMigratorV2_0_0 extends CopierMigrator {

	public ExtLibraryMigratorV2_0_0() {
		super("http://www.humanfactor.com/ExtLibrary/2.0.0", "http://www.humanfactor.com/ExtLibrary/2.1.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new ExtLibraryCopierV2_0_0(targetEModel);
	}
}
