package com.humanfactor.emf.emodel.upgrade;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Diagnostic;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.epackage.util.EModelEvolutionResourceSet;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.MigrationMetrics;
import com.humanfactor.emf.upgrade.MigrationValidator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.ResourceLoadException;
import com.humanfactor.emf.upgrade.ValidationPolicy;
import com.humanfactor.emf.upgrade.VersionIdentifier;
import com.humanfactor.emf.util.EMFUtil;
import com.humanfactor.emf.util.progress.SubMonitor;

/**
 * The runtime migration engine: given an {@link EModelEvolution} lineage, it upgrades a serialized
 * instance from its source version to a target version by walking the migrator chain one step at a
 * time. {@link #upgradeModel(InputStream, String, String, Monitor) upgradeModel} resolves the source
 * and target {@link EModel}s (by content type or version), loads the instance under the source
 * version's packages, then loops: while the target version is newer than the current one it follows
 * {@code sourceEModel.getMigrator().getNextEModel()}, invokes that {@link Migrator} (which delegates
 * to the registered {@link com.humanfactor.emf.emodel.registry.IMigrator}/{@code CopierMigrator}),
 * and feeds the migrated object into the next step — so an N-version jump is N chained single-step
 * copies, not one big transform. The re-serialized result is validated per the configured
 * {@link ValidationPolicy} (default {@link ValidationPolicy#WARN}).
 * <p>
 * This is the {@link IModelUpgrader} that {@code UpgradingURIConverter} drives, so an ordinary
 * {@code resourceSet.getResource(oldInstanceUri, true)} transparently returns current-version
 * objects. It is also what {@code batch-upgrade} and the generated {@code <Model>Upgrade} facade wrap.
 */
public class EModelEvolutionModelUpgrader implements IModelUpgrader {

	private static Logger logger = Logger.getLogger(EModelEvolutionModelUpgrader.class);

	private static final int ONE_UPGRADE_WORK = 100;

	private int upgradedFileSize;
	private ResourceSet resourceSet;
	private EModelEvolution eModelEvolution;

	/** Timing for the most recent {@link #upgradeModel} call; see {@link #getLastRunMetrics()}. */
	private MigrationMetrics lastRunMetrics;

	/** Post-migration validation stage; defaults to {@link ValidationPolicy#WARN}. */
	private final MigrationValidator migrationValidator = new MigrationValidator();

	public EModelEvolutionModelUpgrader(EModelEvolution eModelEvolution) {
		super();
		resourceSet = new ResourceSetImpl();
		// resourceSet = new EModelEvolutionResourceSet();
		// resourceSet.setPackageRegistry(new VersionedEPackageRegistry());
		this.eModelEvolution = eModelEvolution;
	}

	/**
	 * The per-step timing of the most recent {@link #upgradeModel} call on this upgrader, or {@code
	 * null} if none has run. Use it to see which transition in a multi-version upgrade dominates —
	 * see <a href="../../../../../../../docs/EModel-Migration-Performance.md">EModel-Migration-Performance</a>.
	 * (Not thread-safe: reflects the last call on this instance.)
	 */
	public MigrationMetrics getLastRunMetrics() {
		return lastRunMetrics;
	}

	/** Number of EObjects in a tree (root included) — one traversal, used to size a migration run. */
	private static int countObjects(EObject root) {
		int count = 1;
		for (java.util.Iterator<EObject> it = root.eAllContents(); it.hasNext(); it.next()) {
			count++;
		}
		return count;
	}

	public EModel getMostRecentEModel() {
		return eModelEvolution.getMostRecentEModelVersion();
	}

	public VersionIdentifier getMostRecentVersionId() {
		return getMostRecentEModel().getVersionId();
	}

	public String getMostRecentContentType() {
		return getMostRecentEModel().getResourceDescriptor().getContentType();
	}

	public InputStream upgradeModel(InputStream inputStream, String sourceContentType, Monitor monitor)
			throws IOException, ModelEvolutionException, ResourceLoadException {
		EModel eModel = eModelEvolution.findEModel(sourceContentType);
		if (eModel == null) {
			throw new ModelEvolutionException("EModel not found with content type '" + sourceContentType + "'");
		}
		return upgradeModel(inputStream, eModel, eModelEvolution.getMostRecentEModelVersion(), monitor);
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.humanfactor.emf.emodel.upgrade.IModelUpgrader#upgradeModel(java.io.
	 * InputStream, java.lang.String, java.lang.String,
	 * org.eclipse.emf.common.util.Monitor)
	 */
	public InputStream upgradeModel(InputStream inputStream, String sourceContentType, String targetContentType,
			Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException {
		EModel sourceEModel = eModelEvolution.findEModel(sourceContentType);
		if (sourceEModel == null) {
			throw new ModelEvolutionException("EModel not found with source content type '" + sourceContentType + "'");
		}
		EModel targetEModel = eModelEvolution.findEModel(targetContentType);
		if (targetEModel == null) {
			throw new ModelEvolutionException("EModel not found with target content type '" + targetContentType + "'");
		}
		return upgradeModel(inputStream, sourceEModel, targetEModel, monitor);
	}

	public InputStream upgradeModel(InputStream inputStream, EModel sourceEModel, EModel targetEModel, Monitor monitor)
			throws IOException, ModelEvolutionException, ResourceLoadException {

		VersionIdentifier originalVersionId = sourceEModel.getVersionId();
		VersionIdentifier targetVersionId = targetEModel.getVersionId();

		int numberOfUpgradesNeeded = getNumberOfUpgradesNeeded(sourceEModel, targetEModel);
		int totalWork = numberOfUpgradesNeeded * ONE_UPGRADE_WORK;
		monitor.beginTask("Upgrading model...", totalWork);

		InputStream upgradedInputStream = inputStream;
		VersionIdentifier sourceVersionId = originalVersionId;

		try {
			EObject upgradedEObject = null;
			{
				String sourceContentType = sourceEModel.getResourceDescriptor().getContentType();

				// Create a resource set that is capable of loading only this specific content
				// type.
				ResourceSet resourceSet = new EModelEvolutionResourceSet(eModelEvolution,
						new String[] { sourceContentType });

				EObject sourceEObject;
				try {
					Map<String, Object> options = getLoadOptions(sourceEModel);
					Resource resource = resourceSet.createResource(URI.createURI("modelInstance.xml"),
							sourceContentType);
					resource.load(inputStream, options);
					EMFUtil.removeDanglingReferences(resource);
					sourceEObject = resource.getContents().get(0);
				} finally {
					// resourceSet.getPackageRegistry().remove(nsURI);
				}
				// EObject sourceEObject = loadModelInstance(inputStream,
				// sourceEPackage);

				// Collect per-step timing for a performance-analysis view. Counting the source tree is
				// one O(n) traversal — negligible against the O(n)-per-step copy — and characterizes the
				// scale a chained upgrade runs against. See MigrationMetrics / EModel-Migration-Performance.
				MigrationMetrics metrics = new MigrationMetrics(originalVersionId.toString(),
						targetVersionId.toString(), countObjects(sourceEObject));

				/*
				 * Iterate through the series of upgrading model transformations until we arrive
				 * at the target version.
				 */
				while (targetVersionId.isGreaterThan(sourceVersionId)) {

					// versionedModel = findVersionedModel(sourceVersionId);
					Migrator migrator = sourceEModel.getMigrator();
					EModel upgradedEModel = migrator.getNextEModel();

					if (upgradedEModel == null) {
						throw new ModelEvolutionException(
								"Couldn't find next model in upgrade chain after version '" + sourceVersionId + "'");
					}

					VersionIdentifier upgradedVersionId = upgradedEModel.getVersionId();
					// VersionIdentifier upgradedVersionId =
					// getNextVersionId(sourceVersionId);

					logger.debug("Upgrading from version '" + sourceVersionId + "' to '" + upgradedVersionId + "'");
					monitor.subTask("Upgrading from version '" + sourceVersionId + "' to '" + upgradedVersionId + "'");
					SubMonitor migrationSubMonitor = new SubMonitor(monitor, ONE_UPGRADE_WORK);
					long stepStartNanos = System.nanoTime();
					upgradedEObject = migrator.migrate(sourceEObject, migrationSubMonitor);
					metrics.addStep(sourceVersionId.toString(), upgradedVersionId.toString(),
							System.nanoTime() - stepStartNanos);
					// VersionCopier copier = eModel.getVersionCopier();
					// upgradedEObject = copier.copy(sourceEObject);
					// copier.copyReferences();
					// copier.copyXMIIDs();
					// monitor.worked(1);
					// monitor.subTask("Finalizing model...");
					// copier.finalize(sourceEObject, upgradedEObject);
					// monitor.worked(1);

					/*
					 * The previous target becomes the source for the next upgrade iteration.
					 */
					sourceEObject = upgradedEObject;
					sourceVersionId = upgradedVersionId;
					sourceEModel = upgradedEModel;

				}

				lastRunMetrics = metrics;
				if (logger.isDebugEnabled() && !metrics.getSteps().isEmpty()) {
					logger.debug(metrics.render().trim());
				}
			}

			/*
			 * Recreate the input stream with the upgraded model.
			 */
			if (upgradedEObject != null) {
				EModel eModel = eModelEvolution.findEModel(targetVersionId);
				String targetContentType = eModel.getResourceDescriptor().getContentType();
				// VersionedModel versionedModel =
				// findVersionedModel(targetVersionId);
				EPackage targetEPackage = eModel.getDependentEPackages().get(0).getEPackage();
				String nsURI = targetEPackage.getNsURI();
				ResourceSet resourceSet = new EModelEvolutionResourceSet(eModelEvolution,
						new String[] { targetContentType });
				resourceSet.getPackageRegistry().put(nsURI, targetEPackage);

				// TODO preserve the original URI?
				Resource resource = resourceSet.createResource(URI.createURI("modelInstance.xml"), targetContentType);
				resource.getContents().add(upgradedEObject);

				// Post-migration validation: the migration produced a structurally valid model
				// (required features set, bounds/enums legal, generated constraints). STRICT
				// throws here; WARN logs; OFF skips.
				migrationValidator.validate(upgradedEObject);

				Map<String, Object> options = getSaveOptions(eModel);
				ByteArrayOutputStream baos = new ByteArrayOutputStream();
				resource.save(baos, options);
				upgradedFileSize = baos.size();
				upgradedInputStream = new ByteArrayInputStream(baos.toByteArray());
			} else {
				logger.error("Model did not need to be upgraded.");
				throw new ModelEvolutionException("Model did not need to be upgraded.");
			}

		} finally {
			monitor.done();
		}

		return upgradedInputStream;

	}

	public Map<String, Object> getSaveOptions(EModel eModel) {
		return getOptions(eModel, false, true);
	}

	public Map<String, Object> getLoadOptions(EModel eModel) {
		return getOptions(eModel, true, false);
	}

	public Map<String, Object> getOptions(EModel eModel, boolean isLoadOption, boolean isSaveOption) {
		Map<String, Object> options = new HashMap<String, Object>();
		List<SerializationOption> loadOptions = eModel.getResourceDescriptor().getSerializationOptions();
		for (SerializationOption serializationOption : loadOptions) {
			if (serializationOption.getKey().isLoadOption() == isLoadOption
					|| serializationOption.getKey().isSaveOption() == isSaveOption) {
				String literal = serializationOption.getKey().getLiteral();
				Object optionValue = serializationOption.getValueObject();
				options.put(literal, optionValue);
				// logger.debug("Option key: " + literal + ", value: " + optionValue);
			}
		}
		return options;
	}

	public EObject loadResource(InputStream inputStream, Resource.Factory resourceFactory, VersionIdentifier versionId)
			throws ResourceLoadException {
		Resource resource = resourceFactory.createResource(null);
		EObject eObject;
		try {
			resource.load(inputStream, null);
			if (resource.getContents().size() > 0) {
				eObject = resource.getContents().get(0);
			} else {
				eObject = null;
				logger.error("No contents in resource");
			}
		} catch (IOException e) {
			e.printStackTrace();
			eObject = null;
		}

		if (eObject == null) {
			List<Diagnostic> errors = resource.getErrors();
			for (Diagnostic diagnostic : errors) {
				logger.error(diagnostic.getMessage());
			}
			List<Diagnostic> warnings = resource.getWarnings();
			for (Diagnostic diagnostic : warnings) {
				logger.warn(diagnostic.getMessage());
			}

			Diagnostic[] errorDiagnostics = errors.toArray(new Diagnostic[errors.size()]);
			throw new ResourceLoadException(errorDiagnostics, versionId);
		}

		return eObject;
	}

	/*
	 * public EObject loadModelInstance(InputStream inputStream, EPackage ePackage)
	 * throws IOException {
	 *
	 * String nsURI = ePackage.getNsURI(); //
	 * resourceSet.getPackageRegistry().put(nsURI, ePackage); //
	 * logger.debug("Registering nsURI " + nsURI + " for ePackage " + //
	 * ePackage.getName());
	 *
	 * // EPackage.Registry.INSTANCE.put(nsURI, ePackage);
	 *
	 * EObject eObject; try { // ResourceSet resourceSet = new ResourceSetImpl(); //
	 * Resource resource = //
	 * resourceSet.createResource(URI.createURI("modelInstance.library")); Resource
	 * resource = resourceSet.createResource(URI.createURI("modelInstance.xml"),
	 * nsURI); resource.load(inputStream, null); eObject =
	 * resource.getContents().get(0); } finally { //
	 * resourceSet.getPackageRegistry().remove(nsURI); }
	 *
	 * return eObject; }
	 */

	/*
	 * (non-Javadoc)
	 *
	 * @see
	 * com.humanfactor.emf.emodel.upgrade.IModelUpgrader#needsUpgrade(java.lang.
	 * String)
	 */
	public boolean needsUpgrade(String sourceContentType) throws ModelEvolutionException {
		boolean needsUpgrade;
		EModel sourceEModel = eModelEvolution.findEModel(sourceContentType);
		EModel targetEModel = eModelEvolution.getMostRecentEModelVersion();

		if (sourceEModel == null) {
			throw new ModelEvolutionException("Unable to find an EModel for content type: " + sourceContentType);
		}

		if (targetEModel.getVersionId().isGreaterThan(sourceEModel.getVersionId())) {
			needsUpgrade = true;
		} else {
			needsUpgrade = false;
		}
		return needsUpgrade;
	}

	public int getNumberOfUpgradesNeeded(String sourceContentType) throws ModelEvolutionException {
		return getNumberOfUpgradesNeeded(sourceContentType, getMostRecentContentType());
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see
	 * com.humanfactor.emf.emodel.upgrade.IModelUpgrader#getNumberOfUpgradesNeeded(
	 * java.lang.String, java.lang.String)
	 */
	public int getNumberOfUpgradesNeeded(String sourceContentType, String targetContentType)
			throws ModelEvolutionException {
		EModel sourceEModel = eModelEvolution.findEModel(sourceContentType);
		EModel targetEModel = eModelEvolution.findEModel(targetContentType);
		return getNumberOfUpgradesNeeded(sourceEModel, targetEModel);
	}

	public int getNumberOfUpgradesNeeded(EModel sourceEModel, EModel targetEModel) throws ModelEvolutionException {
		int totalWork = 0;

		VersionIdentifier sourceVersionId = sourceEModel.getVersionId();
		VersionIdentifier targetVersionId = targetEModel.getVersionId();

		EModel eModel = eModelEvolution.findEModel(sourceVersionId);
		while (targetVersionId.isGreaterThan(sourceVersionId)) {
			Migrator migrator = eModel.getMigrator();
			if (migrator != null) {
				eModel = migrator.getNextEModel();
				if (eModel != null) {
					sourceVersionId = eModel.getVersionId();
					totalWork++;
				} else {
					throw new ModelEvolutionException(
							"Couldn't find next model in upgrade chain after version '" + sourceVersionId + "'");
				}
			} else {
				throw new ModelEvolutionException("No migrator found for version '" + sourceVersionId + "'-->'"
						+ targetVersionId + " migration.");
			}
		}
		return totalWork;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see com.humanfactor.emf.emodel.upgrade.IModelUpgrader#getUpgradedFileSize()
	 */
	public int getUpgradedFileSize() {
		return upgradedFileSize;
	}

	/** The post-migration validation stage (configure its {@link ValidationPolicy}). */
	public MigrationValidator getMigrationValidator() {
		return migrationValidator;
	}

	/** Shorthand for {@code getMigrationValidator().setPolicy(policy)}. */
	public void setValidationPolicy(ValidationPolicy policy) {
		migrationValidator.setPolicy(policy);
	}

	public ResourceSet getResourceSet() {
		return resourceSet;
	}

	public void setResourceSet(ResourceSet resourceSet) {
		this.resourceSet = resourceSet;
	}

}
