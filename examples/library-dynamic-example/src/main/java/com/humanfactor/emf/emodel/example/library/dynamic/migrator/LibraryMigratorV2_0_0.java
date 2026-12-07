package com.humanfactor.emf.emodel.example.library.dynamic.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.upgrade.LibraryUpgradeNameMatchingCopierV2_0_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * L0 for out-of-core migration, partitioned on {@code Library.writers}: adds patrons to the root Library only.
 */
@MigrationLocality(Locality.L0)
public class LibraryMigratorV2_0_0 extends CopierMigrator {

	public LibraryMigratorV2_0_0() {
		super("http://www.humanfactor.com/Library/2.0.0", "http://www.humanfactor.com/Library/2.1.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV2_0_0(targetEModel);
	}

}
