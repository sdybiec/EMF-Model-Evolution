package com.humanfactor.emf.emodel.example.library.generated.migrator;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.example.library.generated.upgrade.LibraryUpgradeNameMatchingCopierV0_6_0;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

public class LibraryMigratorV0_6_0 extends CopierMigrator {

	public LibraryMigratorV0_6_0() {
		super("http://www.humanfactor.com/Library/0.6.0", "http://www.humanfactor.com/Library/1.0.0");
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new LibraryUpgradeNameMatchingCopierV0_6_0(targetEModel);
	}

}
