package com.humanfactor.emf.emodel.upgrade.copier;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.Problem;

/**
 * A {@link Problem} raised while a {@link VersionCopier} migrates a model
 * instance, optionally associated with the target {@link EModel} it occurred
 * against.
 */
public class UpgradeProblem extends Problem {

	private final EModel eModel;

	public UpgradeProblem(String message) {
		super(message);
		this.eModel = null;
	}

	public UpgradeProblem(String message, EModel eModel) {
		super(message);
		this.eModel = eModel;
	}

	public EModel getEModel() {
		return eModel;
	}
}
