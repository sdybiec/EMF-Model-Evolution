package com.humanfactor.emf.upgrade;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.ResourceSet;

/**
 * Upgrades models from older versions to newer ones: the engine behind {@link UpgradingURIConverter} and the batch
 * tools. {@link com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader} implements it over an
 * {@code EModelEvolution}.
 */
public interface IModelUpgrader {

	InputStream upgradeModel(InputStream inputStream, String sourceContentType, String targetContentType,
			Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException;

	/**
	 * As {@link #upgradeModel(InputStream, String, String, Monitor)}, for the document at {@code uri}, which an
	 * implementation that keeps references to other documents loads and saves it under, so that its relative
	 * references resolve, and are written back, as in the original. {@link UpgradingURIConverter} calls this. The
	 * default ignores {@code uri}.
	 *
	 * @param uri the document's URI, or {@code null} if it has none
	 * @since 1.1.0
	 */
	default InputStream upgradeModel(InputStream inputStream, URI uri, String sourceContentType,
			String targetContentType, Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException {
		return upgradeModel(inputStream, sourceContentType, targetContentType, monitor);
	}

	boolean needsUpgrade(String sourceContentType) throws ModelEvolutionException;

	int getNumberOfUpgradesNeeded(String sourceContentType, String targetContentType) throws ModelEvolutionException;

	int getUpgradedFileSize();

	String getMostRecentContentType();

	/**
	 * The newest content type a document of {@code contentType} upgrades to: for an upgrader whose versions are of
	 * one model, {@link #getMostRecentContentType()}, which the default returns; for one that holds several, the
	 * newest version of {@code contentType}'s own.
	 *
	 * @throws ModelEvolutionException if the upgrader does not know {@code contentType}, where it tells
	 * @since 1.3.0
	 */
	default String getMostRecentContentType(String contentType) throws ModelEvolutionException {
		return getMostRecentContentType();
	}

	void setResourceSet(ResourceSet resourceSet);

	/**
	 * How {@code contentType} relates to the versions this upgrader knows: the current version, an older one it can
	 * upgrade, one newer than any it knows, or none of its model's at all. The default tells newer from unknown only
	 * as far as {@link #needsUpgrade} does, by throwing {@link NewerVersionException}.
	 *
	 * @since 1.1.0
	 */
	default ContentTypeStatus classify(String contentType) {
		if (contentType == null) {
			return ContentTypeStatus.UNKNOWN;
		}
		try {
			return needsUpgrade(contentType) ? ContentTypeStatus.OLDER : ContentTypeStatus.CURRENT;
		} catch (NewerVersionException e) {
			return ContentTypeStatus.NEWER;
		} catch (ModelEvolutionException e) {
			return ContentTypeStatus.UNKNOWN;
		}
	}

	/**
	 * The packages of the version whose content type is {@code contentType}, its root package first, with the
	 * packages it depends on and their subpackages: what a resource set needs registered to load a model at that
	 * version as it is, without upgrading it. The default has none to give.
	 *
	 * @throws NewerVersionException   if {@code contentType} is newer than any version this upgrader knows
	 * @throws ModelEvolutionException if it is no version this upgrader knows, or the upgrader cannot tell
	 * @since 1.1.0
	 */
	default List<EPackage> getEPackages(String contentType) throws ModelEvolutionException {
		throw new ModelEvolutionException(getClass().getName() + " does not give its versions' packages");
	}

	/**
	 * Upgrades a model already loaded, {@code root} at the version whose content type is {@code sourceContentType},
	 * to the version of {@code targetContentType}, and returns the upgraded root, for a caller that loads and saves
	 * the model itself. The default cannot.
	 *
	 * @throws NewerVersionException   if the source is newer than any version this upgrader knows
	 * @throws ModelEvolutionException if a content type is no version this upgrader knows, or a step fails (naming
	 *                                 it)
	 * @since 1.1.0
	 */
	default EObject upgrade(EObject root, String sourceContentType, String targetContentType, Monitor monitor)
			throws ModelEvolutionException {
		throw new ModelEvolutionException(getClass().getName() + " cannot upgrade a loaded model");
	}
}
