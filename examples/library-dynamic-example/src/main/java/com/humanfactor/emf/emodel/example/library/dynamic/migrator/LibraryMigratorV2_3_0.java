package com.humanfactor.emf.emodel.example.library.dynamic.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.upgrade.LibraryUpgradeNameMatchingCopierV2_3_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * L0 for out-of-core migration, partitioned on {@code Library.writers}: merges the root's book containments and retypes Book.pages; a book's author, a writer in another partition, is set through counterpart().
 */
@MigrationLocality(Locality.L0)
public class LibraryMigratorV2_3_0 extends CopierMigrator {

	public LibraryMigratorV2_3_0() {
		super("http://www.humanfactor.com/Library/2.3.0", "http://www.humanfactor.com/Library/2.4.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV2_3_0(targetEModel);
	}

}
