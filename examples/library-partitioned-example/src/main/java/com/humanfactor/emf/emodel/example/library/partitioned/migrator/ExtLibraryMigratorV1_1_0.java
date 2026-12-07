package com.humanfactor.emf.emodel.example.library.partitioned.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.partitioned.upgrade.ExtLibraryCopierV1_1_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/** ExtLibrary 1.1.0 → 2.0.0. L0: a rename, and a value from each loan's own dates. */
@MigrationLocality(Locality.L0)
public class ExtLibraryMigratorV1_1_0 extends CopierMigrator {

	public ExtLibraryMigratorV1_1_0() {
		super("http://www.humanfactor.com/ExtLibrary/1.1.0", "http://www.humanfactor.com/ExtLibrary/2.0.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new ExtLibraryCopierV1_1_0(targetEModel);
	}
}
