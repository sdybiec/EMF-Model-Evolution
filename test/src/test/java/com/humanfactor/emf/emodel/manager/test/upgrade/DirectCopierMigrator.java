package com.humanfactor.emf.emodel.manager.test.upgrade;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.impl.MigratorImpl;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * A metamodel {@code Migrator} that drives a {@link VersionCopier}, set on an {@code EModel} by hand with
 * {@code setMigrator}: the directly-wired style the acceptance harness's {@code testStaticCopier} and
 * {@code testDynamicCopier} keep honest, beside the registry's {@code CopierMigrator}. A test-local copy of
 * {@code CopierMigratorOrig}, which extends the internal {@code MigratorImpl} and is deprecated for removal in 2.0.
 */
abstract class DirectCopierMigrator extends MigratorImpl {

	@Override
	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		EModel targetEModel = getNextEModel();
		if (targetEModel == null) {
			throw new ModelEvolutionException("DirectCopierMigrator has no next EModel to migrate into");
		}
		VersionCopier versionCopier = createCopier(targetEModel);

		monitor.beginTask("Upgrading model...", 2);
		EObject migratedEObject = versionCopier.copy(sourceEObject);
		versionCopier.copyReferences();

		// Give the migrated object a resource so XMI IDs can be transferred.
		ResourceSet resourceSet = new ResourceSetImpl();
		XMLResource resource = new XMIResourceImpl(URI.createURI("migratedInstance.xmi"));
		resourceSet.getResources().add(resource);
		resource.getContents().add(migratedEObject);

		versionCopier.copyXMIIDs();
		monitor.worked(1);

		monitor.subTask("Finalizing model...");
		versionCopier.finalize(sourceEObject, migratedEObject);
		monitor.worked(1);

		return migratedEObject;
	}

	public abstract VersionCopier createCopier(EModel targetEModel);
}
