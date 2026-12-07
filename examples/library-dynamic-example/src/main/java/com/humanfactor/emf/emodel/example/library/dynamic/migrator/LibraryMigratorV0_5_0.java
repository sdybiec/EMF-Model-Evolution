package com.humanfactor.emf.emodel.example.library.dynamic.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.upgrade.LibraryUpgradeNameMatchingCopierV0_5_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * L0 for out-of-core migration, partitioned on {@code Library.writers}: splits Library.version into three ints, on the root alone.
 */
@MigrationLocality(Locality.L0)
public class LibraryMigratorV0_5_0 extends CopierMigrator {

	public LibraryMigratorV0_5_0() {
		super("http://www.humanfactor.com/Library/0.5.0", "http://www.humanfactor.com/Library/0.6.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV0_5_0(targetEModel);
	}

}
