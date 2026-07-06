package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.XMIResource;
import org.eclipse.emf.ecore.xmi.XMLResource;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public abstract class CopierMigrator extends AbstractMigrator<VersionCopier> implements IMigrator {

	// private static Logger logger = Logger.getLogger(CopierMigrator.class);

	public CopierMigrator() {
		super();
	}

	public CopierMigrator(String sourceEModelPackageURI, String targetEModelPackageURI) {
		super(sourceEModelPackageURI, targetEModelPackageURI);
	}

	@Override
	public VersionCopier prepare(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		if (canMigrate(sourceEObject)) {
			int totalWork = 2;
			monitor.beginTask("Upgrading model...", totalWork);
		} else {
			throw new ModelEvolutionException(
					"Attempt to migrate model with nsURI '" + sourceEObject.eClass().getEPackage().getNsURI()
							+ "', but migrator can only migrate package URI '" + getSourceEModelPackageURI() + "'");
		}
		VersionCopier versionCopier = createCopier(getNextEModel());
		return versionCopier;
	}


	@Override
	public EObject upgrade(EObject sourceEObject, VersionCopier versionCopier, Monitor monitor) throws ModelEvolutionException {
		EObject migratedEObject;
		migratedEObject = versionCopier.copy(sourceEObject);
		versionCopier.copyReferences();
		XMLResource resource = createMigratedResource(migratedEObject);
		resource.getContents().add(migratedEObject);
		versionCopier.copyXMIIDs();
		logXMIID(sourceEObject, migratedEObject);
		monitor.worked(1);
		return migratedEObject;
	}

	protected boolean canMigrate(EObject sourceEObject) {
		boolean canMigrate;
		if (getSourceEModelPackageURI().equals(sourceEObject.eClass().getEPackage().getNsURI())) {
			canMigrate = true;
		} else {
			canMigrate = false;
		}
		return canMigrate;
	}

	protected XMLResource createMigratedResource(EObject migratedEObject) {
		ResourceSet resourceSet = new ResourceSetImpl();
		XMLResource resource = (XMLResource) resourceSet.createResource(getMigratedResourceURI(),
				getMigratedResourceContentType(migratedEObject));
		return resource;
	}

	protected URI getMigratedResourceURI() {
		return URI.createURI("migratedEObject.xmi");
	}

	protected String getMigratedResourceContentType(EObject migratedEObject) {
		return migratedEObject.eClass().getEPackage().getNsURI();
	}

	private void logXMIID(EObject sourceEObject, EObject migratedEObject) {
		if (sourceEObject != null && sourceEObject.eResource() != null) {
			if (sourceEObject.eResource() instanceof XMIResource
					&& migratedEObject.eResource() instanceof XMIResource) {
				// XMIResource sourceResource = (XMIResource) sourceEObject.eResource();
				// XMIResource migratedResource = (XMIResource) migratedEObject.eResource();
				// logger.debug("Upgraded source EObject with root XMI ID = "
				// + sourceResource.getID(sourceEObject) + " to migrated EObject with XMIID = "
				// + migratedResource.getID(migratedEObject));
			}

		}
	}

	@Override
	public void finalize(EObject sourceEObject, EObject targetEObject, VersionCopier versionCopier, Monitor monitor) {
		monitor.subTask("Finalizing model...");
		versionCopier.finalize(sourceEObject, targetEObject);
		monitor.worked(1);
	}

	@Override
	protected void cleanup(VersionCopier versionCopier) {

	}

	public abstract VersionCopier createCopier(EModel targetEModel);

}
