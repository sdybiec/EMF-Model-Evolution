package com.humanfactor.emf.emodel.example.library.generated.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.generated.upgrade.LibraryUpgradeNameMatchingCopierV2_2_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

public class LibraryMigratorV2_2_0 extends CopierMigrator {

	public LibraryMigratorV2_2_0() {
		super("http://www.humanfactor.com/Library/2.2.0", "http://www.humanfactor.com/Library/2.3.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV2_2_0(targetEModel);
	}

}
