package com.humanfactor.emf.emodel.example.library.partitioned.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.upgrade.ExtLibraryCopierV1_0_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/** ExtLibrary 1.0.0 → 1.1.0. L1: a loan's title is read from its book, which may be in another partition. */
@MigrationLocality(Locality.L1)
public class ExtLibraryMigratorV1_0_0 extends CopierMigrator {

	public ExtLibraryMigratorV1_0_0() {
		super("http://www.humanfactor.com/ExtLibrary/1.0.0", "http://www.humanfactor.com/ExtLibrary/1.1.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new ExtLibraryCopierV1_0_0(targetEModel);
	}
}
