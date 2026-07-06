package com.humanfactor.emf.emodel.upgrade.copier;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.packageevolution.factory.Problem;

/**
 * A {@link Problem} raised while a {@link VersionCopier} migrates a model
 * instance, optionally associated with the target {@link EModel} it occurred
 * against.
 */
public class UpgradeProblem implements Problem {

	private final String message;

	private final EModel eModel;

	public UpgradeProblem(String message) {
		this(message, null);
	}

	public UpgradeProblem(String message, EModel eModel) {
		this.message = message;
		this.eModel = eModel;
	}

	@Override
	public String getMessage() {
		return message;
	}

	@Override
	public EModel getTargetEModel() {
		return eModel;
	}

	@Override
	public String toString() {
		return message;
	}
}
