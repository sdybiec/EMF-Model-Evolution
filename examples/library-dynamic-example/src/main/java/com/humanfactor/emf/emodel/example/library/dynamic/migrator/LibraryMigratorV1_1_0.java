package com.humanfactor.emf.emodel.example.library.dynamic.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.upgrade.LibraryUpgradeNameMatchingCopierV1_1_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * L0 for out-of-core migration, partitioned on {@code Library.writers}: splits Library.books into two containments, both in the root.
 */
@MigrationLocality(Locality.L0)
public class LibraryMigratorV1_1_0 extends CopierMigrator {

	public LibraryMigratorV1_1_0() {
		super("http://www.humanfactor.com/Library/1.1.0", "http://www.humanfactor.com/Library/2.0.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV1_1_0(targetEModel);
	}

}
