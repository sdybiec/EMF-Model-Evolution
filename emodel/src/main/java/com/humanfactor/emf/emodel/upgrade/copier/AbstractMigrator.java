package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * Base {@link IMigrator} for a single evolution step (one version → the next). It fixes the
 * {@link #migrate migrate} skeleton as a four-phase, context-carrying template —
 * {@link #prepare prepare} → {@link #upgrade upgrade} → {@link #finalize finalize} →
 * {@link #cleanup cleanup} (the last two always run, in a {@code finally}) — and holds the wiring the
 * runtime needs: the {@code sourceEModelPackageURI}/{@code targetEModelPackageURI} that key the step
 * in the {@link IMigrator.Registry} and the resolved {@code nextEModel} target. Subclasses supply the
 * four phases and the context type {@code <C>}; most do not extend this directly but go through
 * {@link CopierMigrator}, which implements the phases in terms of an {@link VersionCopier}.
 */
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
