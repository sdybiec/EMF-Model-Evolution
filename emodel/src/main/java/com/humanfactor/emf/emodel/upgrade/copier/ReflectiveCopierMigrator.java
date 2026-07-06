package com.humanfactor.emf.emodel.upgrade.copier;

import com.humanfactor.emf.emodel.EModel;

/**
 * A ready-to-register {@link CopierMigrator} that upgrades name-compatible model
 * versions using a {@link ReflectiveVersionCopier}. Developers can contribute
 * this directly (via the {@code emodel_migrator} extension point) for transitions
 * that only add or remove elements, or subclass it to override
 * {@link #createCopier} with a copier that handles renames / restructurings.
 */
public class ReflectiveCopierMigrator extends CopierMigrator {

	public ReflectiveCopierMigrator() {
		super();
	}

	public ReflectiveCopierMigrator(String sourceEModelPackageURI, String targetEModelPackageURI) {
		super(sourceEModelPackageURI, targetEModelPackageURI);
	}

	@Override
	public VersionCopier createCopier(EModel targetEModel) {
		return new ReflectiveVersionCopier(targetEModel);
	}
}
