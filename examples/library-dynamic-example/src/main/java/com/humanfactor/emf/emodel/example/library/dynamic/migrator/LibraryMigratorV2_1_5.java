package com.humanfactor.emf.emodel.example.library.dynamic.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.upgrade.LibraryUpgradeNameMatchingCopierV2_1_5;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * L0 for out-of-core migration, partitioned on {@code Library.writers}: relocates Person to its own package, object by object.
 */
@MigrationLocality(Locality.L0)
public class LibraryMigratorV2_1_5 extends CopierMigrator {

	public LibraryMigratorV2_1_5() {
		super("http://www.humanfactor.com/Library/2.1.5", "http://www.humanfactor.com/Library/2.2.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV2_1_5(targetEModel);
	}

}
