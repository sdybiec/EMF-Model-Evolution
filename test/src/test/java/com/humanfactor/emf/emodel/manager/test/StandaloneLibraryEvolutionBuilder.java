package com.humanfactor.emf.emodel.manager.test;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.manager.test.upgrade.LibraryUpgradeNameMatchingCopierV0_5_0;
import com.humanfactor.emf.emodel.manager.test.upgrade.LibraryUpgradeNameMatchingCopierV0_6_0;
import com.humanfactor.emf.emodel.manager.test.upgrade.LibraryUpgradeNameMatchingCopierV1_0_0;
import com.humanfactor.emf.emodel.manager.test.upgrade.LibraryUpgradeNameMatchingCopierV2_0_0;
import com.humanfactor.emf.emodel.manager.test.upgrade.LibraryUpgradeNameMatchingCopierV2_1_0;
import com.humanfactor.emf.emodel.manager.test.upgrade.LibraryUpgradeNameMatchingCopierV2_1_5;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.AbstractMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;

public class StandaloneLibraryEvolutionBuilder extends StandaloneEvolutionBuilder {

	public StandaloneLibraryEvolutionBuilder() {
		super(EMFModelManagerTestPlugin.INSTANCE);
	}

	protected void populateEvolutionIMigratorRegistry() {
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV0_5_0(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/0.5.0");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/0.6.0");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/0.5.0", migrator);
		}
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV0_5_0(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/0.6.0");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/1.0.0");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/0.6.0", migrator);
		}
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV0_6_0(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/1.0.0");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/2.0.0");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/1.0.0", migrator);
		}
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV1_0_0(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/2.0.0");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/2.1.0");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/2.0.0", migrator);
		}
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV2_0_0(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/2.1.0");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/2.1.5");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/2.1.0", migrator);
		}
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV2_1_0(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/2.1.5");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/2.2.0");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/2.1.5", migrator);
		}
		{
			AbstractMigrator migrator = new CopierMigrator() {

				@Override
				public VersionCopier createCopier(EModel targetEModel) {
					return new LibraryUpgradeNameMatchingCopierV2_1_5(targetEModel);
				}
			};
			migrator.setSourceEModelPackageURI("http://www.humanfactor.com/Library/2.2.0");
			migrator.setTargetEModelPackageURI("http://www.humanfactor.com/Library/2.3.0");
			IMigrator.Registry.INSTANCE.put("http://www.humanfactor.com/Library/2.2.0", migrator);
		}
	}

	@Override
	protected String getEvolutionFileName() {
		return "library.evolution";
	}

}
