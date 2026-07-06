package com.humanfactor.emf.emodel.upgrade;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.ResourceLoadException;

/**
 * Registry-driven upgrade pipeline. Given a serialized model of a known source
 * content type, this walks the {@link EModelEvolution version lineage} one step
 * at a time &mdash; delegating each step to the {@link IMigrator} registered for
 * the current content type &mdash; until the model reaches the requested target
 * content type, then re-serializes it.
 *
 * <p>
 * The identity triangle (root nsURI &harr; content type &harr; {@code EModel})
 * makes the walk purely registry-driven:
 * </p>
 * <ul>
 * <li>the <em>content type</em> is the root package nsURI, so it keys both the
 * {@link IMigrator.Registry} and the {@link EModelEvolution.Registry};</li>
 * <li>{@link IMigrator#getTargetEModelPackageURI()} yields the next step's
 * content type, giving the pipeline its forward-only, linear chain;</li>
 * <li>the target {@link EModel} (resolved from that next content type) supplies
 * the destination {@link EPackage}s the copier migrates into.</li>
 * </ul>
 *
 * <p>
 * This class predates nothing in the model: it deliberately does <em>not</em>
 * use the metamodel's {@code Migrator} containment reference (a Phase&nbsp;1
 * stub). The version graph supplies the lineage; the {@link IMigrator.Registry}
 * supplies the executable migration code contributed by developers (via the
 * {@code emodel_migrator} extension point in Eclipse, or classpath scanning in
 * standalone).
 * </p>
 */
public class EModelEvolutionModelUpgrader implements IModelUpgrader {

	/** Guards against a mis-wired registry producing a cyclic chain. */
	private static final int MAX_STEPS = 1024;

	private ResourceSet resourceSet;

	private int upgradedFileSize;

	private String mostRecentContentType;

	public EModelEvolutionModelUpgrader() {
	}

	public EModelEvolutionModelUpgrader(ResourceSet resourceSet) {
		this.resourceSet = resourceSet;
	}

	@Override
	public void setResourceSet(ResourceSet resourceSet) {
		this.resourceSet = resourceSet;
	}

	@Override
	public int getUpgradedFileSize() {
		return upgradedFileSize;
	}

	@Override
	public String getMostRecentContentType() {
		return mostRecentContentType;
	}

	@Override
	public boolean needsUpgrade(String sourceContentType) throws ModelEvolutionException {
		EModelEvolution evolution = requireEvolution(sourceContentType);
		EModel mostRecent = evolution.getMostRecentEModelVersion();
		if (mostRecent == null) {
			return false;
		}
		EModel source = resolveEModel(evolution, sourceContentType);
		if (source == null) {
			throw new ModelEvolutionException(
					"No EModel version is registered for content type '" + sourceContentType + "'");
		}
		return mostRecent.getVersionId() != null && mostRecent.getVersionId().isGreaterThan(source.getVersionId());
	}

	@Override
	public int getNumberOfUpgradesNeeded(String sourceContentType, String targetContentType)
			throws ModelEvolutionException {
		requireEvolution(sourceContentType);
		int steps = 0;
		String currentContentType = sourceContentType;
		while (!currentContentType.equals(targetContentType)) {
			if (steps > MAX_STEPS) {
				throw new ModelEvolutionException(
						"Migrator chain from '" + sourceContentType + "' exceeded " + MAX_STEPS + " steps (cycle?)");
			}
			IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(currentContentType);
			if (migrator == null) {
				throw new ModelEvolutionException("No migrator is registered for content type '" + currentContentType
						+ "' while walking towards '" + targetContentType + "'");
			}
			currentContentType = migrator.getTargetEModelPackageURI();
			steps++;
		}
		return steps;
	}

	@Override
	public InputStream upgradeModel(InputStream inputStream, String sourceContentType, String targetContentType,
			Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException {

		EModelEvolution evolution = requireEvolution(sourceContentType);
		EModel sourceEModel = resolveEModel(evolution, sourceContentType);
		if (sourceEModel == null) {
			throw new ModelEvolutionException(
					"No EModel version is registered for content type '" + sourceContentType + "'");
		}

		int totalSteps = getNumberOfUpgradesNeeded(sourceContentType, targetContentType);
		if (monitor != null) {
			monitor.beginTask("Upgrading model...", Math.max(totalSteps, 1));
		}

		EObject current = load(inputStream, sourceContentType, sourceEModel);
		String currentContentType = sourceContentType;

		int steps = 0;
		while (!currentContentType.equals(targetContentType)) {
			if (steps > MAX_STEPS) {
				throw new ModelEvolutionException(
						"Migrator chain from '" + sourceContentType + "' exceeded " + MAX_STEPS + " steps (cycle?)");
			}
			IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(currentContentType);
			if (migrator == null) {
				throw new ModelEvolutionException("No migrator is registered for content type '" + currentContentType
						+ "' while upgrading towards '" + targetContentType + "'");
			}
			String nextContentType = migrator.getTargetEModelPackageURI();
			EModel nextEModel = resolveEModel(evolution, nextContentType);
			if (nextEModel == null) {
				throw new ModelEvolutionException("Migrator for '" + currentContentType
						+ "' targets content type '" + nextContentType + "', but no EModel is registered for it");
			}
			// CopierMigrator re-serializes into a fresh ResourceSet that only sees the
			// global content-type→factory map, so make sure the next step's factory is
			// discoverable there.
			ensureResourceFactory(nextContentType);

			migrator.setNextEModel(nextEModel);
			current = migrator.migrate(current, new com.humanfactor.emf.util.progress.SubMonitor(monitor, 1));
			currentContentType = nextContentType;
			steps++;
		}

		if (monitor != null) {
			monitor.done();
		}

		byte[] upgraded = serialize(current, currentContentType);
		this.upgradedFileSize = upgraded.length;
		this.mostRecentContentType = currentContentType;
		return new ByteArrayInputStream(upgraded);
	}

	// ---- internals ----------------------------------------------------------

	private EModelEvolution requireEvolution(String contentType) throws ModelEvolutionException {
		EModelEvolution evolution = EModelEvolution.Registry.INSTANCE.getEModelEvolution(contentType);
		if (evolution == null) {
			throw new ModelEvolutionException(
					"No EModelEvolution is registered for content type '" + contentType + "'");
		}
		return evolution;
	}

	/**
	 * Resolves the {@link EModel} for a content type. Prefers the
	 * {@link ResourceDescriptor}-based {@code findEModel(contentType)} lookup, then
	 * falls back to matching a version's dependent package nsURI &mdash; the two are
	 * the same string under the identity triangle, but not every evolution declares
	 * resource descriptors.
	 */
	private EModel resolveEModel(EModelEvolution evolution, String contentType) throws ModelEvolutionException {
		EModel byContentType = evolution.findEModel(contentType);
		if (byContentType != null) {
			return byContentType;
		}
		for (EModel model : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {
				if (contentType.equals(descriptor.getNsURI())) {
					return model;
				}
			}
		}
		return null;
	}

	private EObject load(InputStream inputStream, String sourceContentType, EModel sourceEModel)
			throws IOException, ResourceLoadException {
		ResourceSet loadSet = resourceSet != null ? resourceSet : new ResourceSetImpl();
		registerPackages(loadSet, sourceEModel);
		loadSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(sourceContentType,
				new XMIResourceFactoryImpl());

		Resource resource = loadSet.createResource(
				org.eclipse.emf.common.util.URI.createURI("upgrade-source.xmi"), sourceContentType);
		if (resource == null) {
			throw new ResourceLoadException(
					"Could not create a resource for content type '" + sourceContentType + "'", null,
					new Resource.Diagnostic[0], sourceEModel.getVersionId());
		}
		Map<Object, Object> options = new HashMap<Object, Object>();
		resource.load(inputStream, options);
		if (!resource.getErrors().isEmpty()) {
			throw new ResourceLoadException(
					"Failed to load source model of content type '" + sourceContentType + "'", sourceEModel.getVersionId(),
					resource.getErrors().toArray(new Resource.Diagnostic[0]));
		}
		if (resource.getContents().isEmpty()) {
			throw new ResourceLoadException(
					"Source model of content type '" + sourceContentType + "' is empty", sourceEModel.getVersionId(),
					new Resource.Diagnostic[0]);
		}
		return resource.getContents().get(0);
	}

	private void registerPackages(ResourceSet loadSet, EModel eModel) {
		for (VersionedEPackageDescriptor descriptor : eModel.getDependentEPackages()) {
			EPackage ePackage = descriptor.getEPackage();
			if (ePackage != null) {
				loadSet.getPackageRegistry().put(ePackage.getNsURI(), ePackage);
			}
		}
	}

	private void ensureResourceFactory(String contentType) {
		Map<String, Object> globalMap = Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap();
		if (!globalMap.containsKey(contentType)) {
			globalMap.put(contentType, new XMIResourceFactoryImpl());
		}
	}

	private byte[] serialize(EObject root, String contentType) throws IOException {
		Resource resource = root.eResource();
		if (resource == null) {
			ResourceSet saveSet = new ResourceSetImpl();
			saveSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(contentType,
					new XMIResourceFactoryImpl());
			resource = saveSet.createResource(
					org.eclipse.emf.common.util.URI.createURI("upgrade-target.xmi"), contentType);
			resource.getContents().add(root);
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		resource.save(out, Collections.emptyMap());
		return out.toByteArray();
	}
}
