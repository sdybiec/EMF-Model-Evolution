package com.humanfactor.emf.emodel.example.library.generated.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.generated.upgrade.LibraryUpgradeNameMatchingCopierV1_1_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

public class LibraryMigratorV1_1_0 extends CopierMigrator {

	public LibraryMigratorV1_1_0() {
		super("http://www.humanfactor.com/Library/1.1.0", "http://www.humanfactor.com/Library/2.0.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV1_1_0(targetEModel);
	}

}
