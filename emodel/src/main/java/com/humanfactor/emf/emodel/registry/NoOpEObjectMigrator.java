package com.humanfactor.emf.emodel.registry;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * A migrator that performs no transformation, returning the source object
 * unchanged. Used as a sentinel/pass-through in the {@link IMigrator.Registry}
 * (the registry's class-loader delegation treats it specially).
 */
public class NoOpEObjectMigrator implements IMigrator {

	private String sourceEModelPackageURI;
	private String targetEModelPackageURI;
	private EModel nextEModel;

	public NoOpEObjectMigrator() {
		super();
	}

	public NoOpEObjectMigrator(String sourceEModelPackageURI, String targetEModelPackageURI) {
		this.sourceEModelPackageURI = sourceEModelPackageURI;
		this.targetEModelPackageURI = targetEModelPackageURI;
	}

	@Override
	public String getSourceEModelPackageURI() {
		return sourceEModelPackageURI;
	}

	public void setSourceEModelPackageURI(String sourceEModelPackageURI) {
		this.sourceEModelPackageURI = sourceEModelPackageURI;
	}

	@Override
	public String getTargetEModelPackageURI() {
		return targetEModelPackageURI;
	}

	public void setTargetEModelPackageURI(String targetEModelPackageURI) {
		this.targetEModelPackageURI = targetEModelPackageURI;
	}

	@Override
	public EModel getNextEModel() {
		return nextEModel;
	}

	@Override
	public void setNextEModel(EModel eModel) {
		this.nextEModel = eModel;
	}

	@Override
	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		return sourceEObject;
	}
}
