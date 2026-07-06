package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public abstract class AbstractMigrator<C> implements IMigrator {

	protected EModel nextEModel;
	protected String sourceEModelPackageURI;
	protected String targetEModelPackageURI;

	public AbstractMigrator() {
		super();
	}

	public AbstractMigrator(String sourceEModelPackageURI, String targetEModelPackageURI) {
		super();
		this.sourceEModelPackageURI = sourceEModelPackageURI;
		this.targetEModelPackageURI = targetEModelPackageURI;
	}

	@Override
	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		EObject migratedEObject;
		C context = null;
		try {
			context = prepare(sourceEObject, monitor);
			migratedEObject = upgrade(sourceEObject, context, monitor);
			finalize(sourceEObject, migratedEObject, context, monitor);
		} finally {
			monitor.done();
			cleanup(context);
		}
		return migratedEObject;
	}

	protected abstract C prepare(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException;

	protected abstract EObject upgrade(EObject sourceEObject, C context, Monitor monitor)
			throws ModelEvolutionException;

	protected abstract void finalize(EObject sourceEObject, EObject migratedEObject, C context, Monitor monitor)
			throws ModelEvolutionException;

	protected abstract void cleanup(C context);

	public EModel getNextEModel() {
		return nextEModel;
	}

	public void setNextEModel(EModel nextEModel) {
		this.nextEModel = nextEModel;
	}

	public String getSourceEModelPackageURI() {
		return sourceEModelPackageURI;
	}

	public void setSourceEModelPackageURI(String sourceEModelPackageURI) {
		this.sourceEModelPackageURI = sourceEModelPackageURI;
	}

	public String getTargetEModelPackageURI() {
		return targetEModelPackageURI;
	}

	public void setTargetEModelPackageURI(String targetEModelPackageURI) {
		this.targetEModelPackageURI = targetEModelPackageURI;
	}
}
