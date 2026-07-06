package com.humanfactor.emf.emodel.registry;

import java.util.Map;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public interface IMigrator {
	/**
	 * A map from {@link IMigrator#getName() namespace} to {@link IMigrator}.
	 */
	public interface Registry extends Map<String, Object> {
		/**
		 * Looks up the value in the map, converting <code>IMigrator.Descriptor</code>
		 * objects to <code>IMigrator</code> objects on demand.
		 */
		IMigrator getMigrator(String id);

		Registry INSTANCE = IMigratorRegistry.createGlobalRegistry();
	}

	/**
	 * An <code>IMigrator</code> wrapper that is used by the
	 * {@link IMigrator.Registry}.
	 */
	public interface Descriptor {
		IMigrator getMigrator();

		String getSourceEModelPackageURI();

		String getTargetEModelPackageURI();
	}

	String getSourceEModelPackageURI();

	String getTargetEModelPackageURI();

	EModel getNextEModel();

	void setNextEModel(EModel eModel);

	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException;
}
