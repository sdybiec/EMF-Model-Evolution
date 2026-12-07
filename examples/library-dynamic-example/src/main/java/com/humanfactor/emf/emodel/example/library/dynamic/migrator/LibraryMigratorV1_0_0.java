package com.humanfactor.emf.emodel.example.library.dynamic.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.dynamic.upgrade.LibraryUpgradeNameMatchingCopierV1_0_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

/**
 * No {@code @MigrationLocality}, so out-of-core migration refuses this step: its copier de-duplicates writers
 * across the whole model, moving each duplicate's books onto the survivor, which is global (L3). Migrate past it
 * full-DOM; every other step of the lineage runs out-of-core.
 */
public class LibraryMigratorV1_0_0 extends CopierMigrator {

	public LibraryMigratorV1_0_0() {
		super("http://www.humanfactor.com/Library/1.0.0", "http://www.humanfactor.com/Library/1.1.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV1_0_0(targetEModel);
	}

}
