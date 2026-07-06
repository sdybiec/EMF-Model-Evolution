package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Root of the evolution graph. Captures every version ({@link EModel}) of a
 * model family, the evolution of each dependent EPackage
 * ({@link EPackageEvolution}), and the metadata (resource descriptors, option
 * keys, content handlers) needed to load and upgrade instances.
 */
public interface EModelEvolution extends EObject {

	String getName();

	void setName(String value);

	EList<EModel> getModels();

	EList<EPackageEvolution> getPackageEvolutions();

	/**
	 * @return the {@link EModel} with the greatest {@code versionId}; the default
	 *         upgrade target. Derived.
	 */
	EModel getMostRecentEModelVersion();

	EList<ResourceDescriptor> getResourceDescriptors();

	EList<OptionKey> getOptionKeys();

	EList<ContentHandlerDescriptor> getContentHandlers();

	/**
	 * Finds the descriptor for the given package ID / version / form by delegating
	 * to the matching {@link EPackageEvolution}.
	 */
	VersionedEPackageDescriptor findEPackageDescriptor(String packageId, VersionIdentifier versionId,
			EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException;

	/**
	 * @return the {@link EModel} whose {@code versionId} equals {@code versionId},
	 *         or {@code null} if none.
	 */
	EModel findEModel(VersionIdentifier versionId) throws ModelEvolutionException;

	/**
	 * @return the {@link EModel} whose resource descriptor declares
	 *         {@code contentType}, or {@code null} if none.
	 */
	EModel findEModel(String contentType) throws ModelEvolutionException;
}
