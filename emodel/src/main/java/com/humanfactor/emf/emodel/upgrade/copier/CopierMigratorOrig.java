package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.impl.MigratorImpl;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The <em>original</em> copier migrator: a metamodel {@link Migrator} whose
 * {@link #migrate} drives a {@link VersionCopier}. Unlike the registry-based
 * {@link CopierMigrator} (an {@code IMigrator}), this one <b>is</b> the EMF
 * metamodel {@code Migrator} set on an {@code EModel} via {@code setMigrator},
 * so the {@code EModelEvolutionModelUpgrader} walks the {@code getMigrator()} /
 * {@code getNextEModel()} chain and calls {@code migrate()} at each step.
 *
 * <p>
 * Subclasses supply the copier for the transition into {@code getNextEModel()}
 * via {@link #createCopier(EModel)}.
 * </p>
 *
 * <p>
 * <b>Which to use.</b> Production code uses {@link CopierMigrator}: an
 * {@code IMigrator} discovered by {@code ClasspathMigratorScanner} and looked up
 * by nsURI in {@code IMigrator.Registry}, so a migrator joins the lineage simply
 * by existing in the scanned package. {@code CopierMigratorOrig} is the earlier,
 * <em>directly-set</em> mechanism — no registry, the migrator is attached to its
 * {@code EModel} by hand — and is retained because the acceptance harness's
 * {@code testStaticCopier}/{@code testDynamicCopier} exercise this path to keep
 * both wiring styles honest. Prefer {@code CopierMigrator} for new work.
 * </p>
 *
 * @deprecated since 1.3.0, for removal in 2.0: it extends {@code MigratorImpl}, of the internal {@code impl}
 *             package, the one type of Cambium's API that does. Use {@link CopierMigrator}, registered in
 *             {@code IMigrator.Registry}, which the upgrader runs through the {@code EModel}'s migrator.
 */
@Deprecated(since = "1.3.0", forRemoval = true)
public abstract class CopierMigratorOrig extends MigratorImpl {

	@Override
	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		EModel targetEModel = getNextEModel();
		if (targetEModel == null) {
			throw new ModelEvolutionException("CopierMigratorOrig has no next EModel to migrate into");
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
