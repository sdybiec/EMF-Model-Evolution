package com.humanfactor.emf.emodel.upgrade;

import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.XMLResource;
import com.humanfactor.emf.emodel.EPackageEvolution;
import java.util.regex.Matcher;
import java.util.TreeSet;
import java.util.Set;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import com.humanfactor.emf.emodel.impl.MigratorImpl;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.ValueCarryPolicy;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.NewerVersionException;
import com.humanfactor.emf.upgrade.ContentTypeStatus;
import com.humanfactor.emf.upgrade.MigrationCancelledException;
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
 * <p>
 * <b>One lineage per upgrader.</b> The evolution must hold one lineage: the versions of one root package, each
 * {@link EModel} carrying the packages that version depends on. Two independent packages in one evolution make
 * "the newest version" the newest of either, so {@link #getMostRecentContentType()}, {@link #needsUpgrade},
 * {@link #classify} and an {@code UpgradingURIConverter}'s default target answer for the wrong package. Build one
 * evolution, and one upgrader, per root package. What the upgrader does when it is given more than one is its
 * {@link Lineages} policy: by default, since 2.0, {@link Lineages#PER_LINEAGE}, which answers each question within
 * the lineage of the model it is about; {@link Lineages#REFUSE} refuses such an evolution, and
 * {@link Lineages#WARN}, the 1.x default, logs a warning and answers with the newest of any lineage.
 */
public class EModelEvolutionModelUpgrader implements IModelUpgrader {

	private static Logger logger = LoggerFactory.getLogger(EModelEvolutionModelUpgrader.class);

	private static final int ONE_UPGRADE_WORK = 100;

	private int upgradedFileSize;
	private ResourceSet resourceSet;
	private EModelEvolution eModelEvolution;

	/** Timing for the most recent {@link #upgradeModel} call; see {@link #getLastRunMetrics()}. */
	private MigrationMetrics lastRunMetrics;

	/** Post-migration validation stage; defaults to {@link ValidationPolicy#WARN}. */
	private final MigrationValidator migrationValidator = new MigrationValidator();

	/**
	 * What an upgrade does with a reference to an object in another document that it does not load.
	 *
	 * @since 1.1.0
	 */
	public enum UnresolvedReferences {
		/**
		 * Keep it, the default: the steps load no other document, and carry each such reference across as a proxy of
		 * the next version's class with the same URI, so that the upgraded document refers where it did. A relative
		 * reference stays relative to the document's own URI, which {@code UpgradingURIConverter} passes in.
		 */
		KEEP,
		/**
		 * Remove it, as Cambium 1.0 did: the document is loaded under a fixed URI, the steps resolve references, and
		 * every reference that is still a proxy after the load is removed before the steps run.
		 */
		REMOVE
	}

	private UnresolvedReferences unresolvedReferences = UnresolvedReferences.KEEP;

	private ValueCarryPolicy valueCarryPolicy = ValueCarryPolicy.OFF;

	/**
	 * Whether each copier step's copy is checked to carry every value across ({@link ValueCarryPolicy}); off unless
	 * set.
	 *
	 * @since 2.0.0
	 */
	public ValueCarryPolicy getValueCarryPolicy() {
		return valueCarryPolicy;
	}

	/**
	 * Sets whether each copier step's copy is checked to carry every value across: {@code WARN} logs each value a
	 * step lost, {@code STRICT} fails the step; {@code null} for {@code OFF}.
	 *
	 * @since 2.0.0
	 */
	public void setValueCarryPolicy(ValueCarryPolicy valueCarryPolicy) {
		this.valueCarryPolicy = valueCarryPolicy == null ? ValueCarryPolicy.OFF : valueCarryPolicy;
	}

	/**
	 * What an upgrader does with an evolution that holds more than one lineage: the versions of more than one root
	 * package. An evolution with one lineage is the same under every policy.
	 *
	 * @since 1.3.0
	 */
	public enum Lineages {
		/**
		 * Log a warning, and answer as for one lineage: the newest version is the newest of any of them. The default in
		 * 1.x; since 2.0, ask for it to keep 1.x's answers.
		 */
		WARN,
		/** Refuse the evolution: the constructor throws {@link IllegalArgumentException}, naming the lineages. */
		REFUSE,
		/**
		 * Answer within the lineage of the model a question is about: {@link #needsUpgrade}, {@link #classify}, the
		 * number of upgrades and an upgrade's default target use the newest version of the source's own lineage, and
		 * an upgrade to a version of another lineage is refused. The questions about no model,
		 * {@link #getMostRecentContentType()} and the like, have no one answer, and throw
		 * {@link IllegalStateException}; {@link #getMostRecentContentType(String)} answers for a given model. The
		 * default since 2.0.
		 */
		PER_LINEAGE
	}

	private final Lineages lineagePolicy;
	/** The lineages the evolution holds, by key, each with its versions. */
	private final java.util.Map<String, List<EModel>> lineageModels = new java.util.TreeMap<String, List<EModel>>();

	/**
	 * What upgrades by this upgrader do with references to other documents; {@link UnresolvedReferences#KEEP} unless
	 * set.
	 *
	 * @since 1.1.0
	 */
	public UnresolvedReferences getUnresolvedReferences() {
		return unresolvedReferences;
	}

	/**
	 * Sets what upgrades do with references to other documents; {@code null} for {@link UnresolvedReferences#KEEP}.
	 *
	 * @since 1.1.0
	 */
	public void setUnresolvedReferences(UnresolvedReferences unresolvedReferences) {
		this.unresolvedReferences = unresolvedReferences == null ? UnresolvedReferences.KEEP : unresolvedReferences;
	}

	/**
	 * An upgrader with the {@link Lineages#PER_LINEAGE} policy, the default since 2.0. With an evolution of one
	 * lineage, every policy answers alike.
	 */
	public EModelEvolutionModelUpgrader(EModelEvolution eModelEvolution) {
		this(eModelEvolution, Lineages.PER_LINEAGE);
	}

	/**
	 * An upgrader that treats an evolution holding more than one lineage as {@code lineagePolicy} says.
	 *
	 * @param lineagePolicy {@code null} for {@link Lineages#PER_LINEAGE}
	 * @throws IllegalArgumentException with {@link Lineages#REFUSE}, if the evolution holds more than one lineage
	 * @since 1.3.0
	 */
	public EModelEvolutionModelUpgrader(EModelEvolution eModelEvolution, Lineages lineagePolicy) {
		super();
		resourceSet = new ResourceSetImpl();
		this.eModelEvolution = eModelEvolution;
		this.lineagePolicy = lineagePolicy == null ? Lineages.PER_LINEAGE : lineagePolicy;
		if (eModelEvolution != null) {
			for (EModel eModel : eModelEvolution.getModels()) {
				String lineage = lineageOf(eModel);
				if (lineage != null) {
					lineageModels.computeIfAbsent(lineage, key -> new java.util.ArrayList<EModel>()).add(eModel);
				}
			}
		}
		if (lineageModels.size() > 1) {
			String evolution = "The evolution" + (eModelEvolution.getName() == null ? "" : " " + eModelEvolution.getName())
					+ " holds " + lineageModels.size() + " lineages, the versions of " + lineageModels.keySet();
			switch (this.lineagePolicy) {
			case REFUSE:
				throw new IllegalArgumentException(evolution + ", but an upgrader handles one. Build one evolution, and"
						+ " one upgrader, per root package, or answer per lineage (Lineages.PER_LINEAGE).");
			case PER_LINEAGE:
				logger.debug(evolution + "; each question is answered within the lineage of its model");
				break;
			default:
				logger.warn(evolution + ", but an upgrader handles one: its newest version is the newest of any of"
						+ " them. Build one evolution, and one upgrader, per root package, or answer per lineage"
						+ " (Lineages.PER_LINEAGE).");
			}
		}
	}

	/** This upgrader's policy for an evolution that holds more than one lineage. @since 1.3.0 */
	public Lineages getLineagePolicy() {
		return lineagePolicy;
	}

	/**
	 * The root packages whose versions {@code evolution} holds, by package ID (or, for a version whose root
	 * package belongs to no package evolution, by its namespace without the version). One for a well-formed
	 * evolution; dependent packages do not count.
	 */
	static Set<String> lineages(EModelEvolution evolution) {
		Set<String> lineages = new TreeSet<String>();
		if (evolution == null) {
			return lineages;
		}
		for (EModel eModel : evolution.getModels()) {
			String lineage = lineageOf(eModel);
			if (lineage != null) {
				lineages.add(lineage);
			}
		}
		return lineages;
	}

	/** The lineage {@code eModel} is a version of, as {@link #lineages} names it; {@code null} if it has no root. */
	static String lineageOf(EModel eModel) {
		VersionedEPackageDescriptor root = eModel == null ? null : eModel.getRootEPackage();
		if (root == null) {
			return null;
		}
		if (root.eContainer() instanceof EPackageEvolution
				&& ((EPackageEvolution) root.eContainer()).getPackageId() != null) {
			return ((EPackageEvolution) root.eContainer()).getPackageId();
		}
		if (root.getNsURI() != null) {
			Matcher versioned = VERSIONED.matcher(root.getNsURI());
			return versioned.matches() ? versioned.group(1) : root.getNsURI();
		}
		return null;
	}

	/**
	 * The newest version an upgrade of {@code source} goes to: the newest of its own lineage under
	 * {@link Lineages#PER_LINEAGE}, of the whole evolution otherwise.
	 */
	private EModel newestFor(EModel source) {
		if (lineagePolicy == Lineages.PER_LINEAGE && source != null) {
			List<EModel> lineage = lineageModels.get(lineageOf(source));
			if (lineage != null) {
				EModel newest = null;
				for (EModel eModel : lineage) {
					if (newest == null || eModel.getVersionId().isGreaterThan(newest.getVersionId())) {
						newest = eModel;
					}
				}
				return newest;
			}
		}
		return eModelEvolution.getMostRecentEModelVersion();
	}

	/** Under {@link Lineages#PER_LINEAGE}, refuses an upgrade from one lineage to another. */
	private void checkSameLineage(EModel source, EModel target) throws ModelEvolutionException {
		if (lineagePolicy == Lineages.PER_LINEAGE && source != null && target != null) {
			String from = lineageOf(source);
			String to = lineageOf(target);
			if (from != null && to != null && !from.equals(to)) {
				throw new ModelEvolutionException("Cannot upgrade a version of " + from + " (" + source.getVersionId()
						+ ") to a version of " + to + " (" + target.getVersionId() + "): they are different lineages");
			}
		}
	}

	/** The newest version, when the evolution holds one lineage or the policy is not {@link Lineages#PER_LINEAGE}. */
	private EModel newest() {
		if (lineagePolicy == Lineages.PER_LINEAGE && lineageModels.size() > 1) {
			throw new IllegalStateException("The evolution holds " + lineageModels.size() + " lineages, the versions of "
					+ lineageModels.keySet() + ", each with its own newest version: ask for a model's"
					+ " (getMostRecentContentType(String))");
		}
		return eModelEvolution.getMostRecentEModelVersion();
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
	/**
	 * The objects in {@code root}'s own document: it and what it contains there. It follows no reference, not even
	 * a containment into another document (a child partition), which {@code eAllContents()} would resolve, loading
	 * that document into the step's resource set to be copied in as if it were this one's.
	 */
	private static int countObjects(EObject root) {
		int count = 0;
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(java.util.Collections.singleton(root),
				false); it.hasNext(); it.next()) {
			count++;
		}
		return count;
	}

	/**
	 * The evolution's newest version.
	 *
	 * @throws IllegalStateException under {@link Lineages#PER_LINEAGE}, if the evolution holds more than one lineage
	 */
	public EModel getMostRecentEModel() {
		return newest();
	}

	public VersionIdentifier getMostRecentVersionId() {
		return getMostRecentEModel().getVersionId();
	}

	public String getMostRecentContentType() {
		return getMostRecentEModel().getResourceDescriptor().getContentType();
	}

	/**
	 * {@inheritDoc} Under {@link Lineages#PER_LINEAGE}, the newest version of {@code contentType}'s own lineage;
	 * otherwise {@link #getMostRecentContentType()}.
	 *
	 * @since 1.3.0
	 */
	@Override
	public String getMostRecentContentType(String contentType) throws ModelEvolutionException {
		if (lineagePolicy != Lineages.PER_LINEAGE) {
			return getMostRecentContentType();
		}
		EModel source = findEModelByContentTypeOrNsURI(contentType);
		if (source == null) {
			throwIfNewer(contentType);
			throw new ModelEvolutionException("No version in the evolution has the content type " + contentType);
		}
		return newestFor(source).getResourceDescriptor().getContentType();
	}

	public InputStream upgradeModel(InputStream inputStream, String sourceContentType, Monitor monitor)
			throws IOException, ModelEvolutionException, ResourceLoadException {
		EModel eModel = findEModelForContentType(sourceContentType, "source");
		return upgradeModel(inputStream, eModel, newestFor(eModel), monitor);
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
		EModel sourceEModel = findEModelForContentType(sourceContentType, "source");
		EModel targetEModel = findEModelForContentType(targetContentType, "target");
		return upgradeModel(inputStream, sourceEModel, targetEModel, monitor);
	}

	/**
	 * As {@link #upgradeModel(InputStream, String, String, Monitor)}, for the document at {@code uri}: it is loaded and
	 * saved under that URI, so its relative references to other documents resolve, and are written back, as in the
	 * original. {@code uri} may be {@code null}.
	 *
	 * @since 1.1.0
	 */
	@Override
	public InputStream upgradeModel(InputStream inputStream, URI uri, String sourceContentType,
			String targetContentType, Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException {
		EModel sourceEModel = findEModelForContentType(sourceContentType, "source");
		EModel targetEModel = findEModelForContentType(targetContentType, "target");
		return upgradeModel(inputStream, uri, sourceEModel, targetEModel, monitor);
	}

	public InputStream upgradeModel(InputStream inputStream, EModel sourceEModel, EModel targetEModel, Monitor monitor)
			throws IOException, ModelEvolutionException, ResourceLoadException {
		return upgradeModel(inputStream, null, sourceEModel, targetEModel, monitor);
	}

	/**
	 * Upgrades the document in {@code inputStream}, at {@code uri} (or {@code null} if it has none), from
	 * {@code sourceEModel}'s version to {@code targetEModel}'s, and returns the upgraded document.
	 *
	 * @since 1.1.0
	 */
	public InputStream upgradeModel(InputStream inputStream, URI uri, EModel sourceEModel, EModel targetEModel,
			Monitor monitor) throws IOException, ModelEvolutionException, ResourceLoadException {
		checkSameLineage(sourceEModel, targetEModel);
		// The load and the save use one URI, so relative references round-trip unchanged.
		URI documentURI = uri != null && unresolvedReferences == UnresolvedReferences.KEEP ? uri
				: URI.createURI("modelInstance.xml");

		VersionIdentifier originalVersionId = sourceEModel.getVersionId();
		VersionIdentifier targetVersionId = targetEModel.getVersionId();

		int numberOfUpgradesNeeded = getNumberOfUpgradesNeeded(sourceEModel, targetEModel);
		int totalWork = numberOfUpgradesNeeded * ONE_UPGRADE_WORK;
		monitor.beginTask("Upgrading model...", totalWork);

		InputStream upgradedInputStream = inputStream;

		try {
			checkCancelled(monitor); // don't even load if already cancelled
			EObject upgradedEObject = null;
			{
				String sourceContentType = sourceEModel.getResourceDescriptor().getContentType();

				// Create a resource set that is capable of loading only this specific content
				// type.
				ResourceSet resourceSet = new EModelEvolutionResourceSet(eModelEvolution,
						new String[] { sourceContentType });

				EObject sourceEObject;
				try {
					Map<String, Object> options = com.humanfactor.emf.upgrade.SecureXml
							.emfLoadOptions(getLoadOptions(sourceEModel));
					Resource resource = resourceSet.createResource(documentURI, sourceContentType);
					resource.load(inputStream, options);
					if (unresolvedReferences == UnresolvedReferences.REMOVE) {
						EMFUtil.removeDanglingReferences(resource);
					}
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
				// Published before the chain runs, so that after a failure they describe this run, failure and all.
				lastRunMetrics = metrics;

				// Walk the migrator chain one step at a time — the format-agnostic core, shared with the
				// EObject-in/EObject-out upgrade(EObject, ...) entry point.
				upgradedEObject = runUpgradeChain(sourceEObject, sourceEModel, targetVersionId, monitor, metrics);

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

				// Under the URI it was loaded under, so references to other documents are written as they were read.
				Resource resource = resourceSet.createResource(documentURI, targetContentType);
				// IDs belong to a resource: carry the ones the copier kept across, or the document is saved without
				// them, and every link that names one of its objects by ID, from another document, breaks.
				Map<EObject, String> ids = idsOf(upgradedEObject);
				resource.getContents().add(upgradedEObject);
				restoreIds(resource, ids);

				// Post-migration validation: the migration produced a structurally valid model
				// (required features set, bounds/enums legal, generated constraints). STRICT
				// throws here; WARN logs; OFF skips.
				migrationValidator.validate(upgradedEObject, unresolvedReferences == UnresolvedReferences.KEEP);

				checkCancelled(monitor); // stop before re-serialization if cancelled during the chain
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

	/**
	 * Upgrades an already-<b>loaded</b> instance object from {@code sourceEModel}'s version to
	 * {@code targetEModel}'s, returning the upgraded object — the <b>format-agnostic</b> entry point.
	 * The stream-based {@link #upgradeModel(InputStream, EModel, EModel, Monitor)} is XMI/XML-bound (it
	 * loads/saves through EMF's XML content handlers and the framework's byte-peeking version detection),
	 * so it cannot carry a non-XMI serialization. This method takes the object and hands one back, leaving
	 * loading and saving to the caller's {@link ResourceSet}. That makes the migration usable with <em>any</em>
	 * EMF-supported serialization — binary ({@code BinaryResourceImpl}), JSON (with an EMF-JSON factory), or a
	 * custom {@code Resource.Factory} — because the copier chain operates purely on {@link EObject}s.
	 *
	 * <p>Post-migration validation still runs (per the configured {@link ValidationPolicy}) and
	 * {@link #getLastRunMetrics()} is populated, exactly as for the stream path.
	 *
	 * @param sourceEObject the loaded root object at the source version (its {@code eClass()} must resolve
	 *                      against the source version's package — use {@link #findEModelForInstance(EObject)}
	 *                      to locate the source EModel from the object's nsURI).
	 * @return the upgraded root object at the target version (the same object if it was already current).
	 */
	public EObject upgrade(EObject sourceEObject, EModel sourceEModel, EModel targetEModel, Monitor monitor)
			throws ModelEvolutionException {
		checkSameLineage(sourceEModel, targetEModel);
		// The copier carries XMI ids across by reading the source's resource URI, so a detached root (one the
		// caller built or copied in memory, not loaded) needs a holder resource. A loaded instance already has
		// one; only wrap when absent, so we never move an object out of the caller's resource.
		if (sourceEObject.eResource() == null) {
			new org.eclipse.emf.ecore.xmi.impl.XMIResourceImpl(URI.createURI("upgrade-input"))
					.getContents().add(sourceEObject);
		}
		VersionIdentifier originalVersionId = sourceEModel.getVersionId();
		VersionIdentifier targetVersionId = targetEModel.getVersionId();
		int totalWork = getNumberOfUpgradesNeeded(sourceEModel, targetEModel) * ONE_UPGRADE_WORK;
		monitor.beginTask("Upgrading model...", totalWork);
		try {
			MigrationMetrics metrics = new MigrationMetrics(originalVersionId.toString(),
					targetVersionId.toString(), countObjects(sourceEObject));
			// Published before the chain runs, so that after a failure they describe this run, failure and all.
			lastRunMetrics = metrics;
			EObject upgraded = runUpgradeChain(sourceEObject, sourceEModel, targetVersionId, monitor, metrics);
			if (logger.isDebugEnabled() && !metrics.getSteps().isEmpty()) {
				logger.debug(metrics.render().trim());
			}
			EObject result = (upgraded != null) ? upgraded : sourceEObject;
			// Post-migration validation (STRICT throws, WARN logs, OFF skips) — same stage as the stream path.
			migrationValidator.validate(result, unresolvedReferences == UnresolvedReferences.KEEP);
			return result;
		} finally {
			monitor.done();
		}
	}

	/**
	 * The {@link EModel} in this evolution whose root package nsURI matches {@code root}'s — i.e. the
	 * source version of an already-loaded instance. Lets a caller of the format-agnostic
	 * {@link #upgrade(EObject, EModel, EModel, Monitor)} identify the source version from a non-XMI instance
	 * (whose bytes the XML version detectors cannot peek) by reading the loaded object's package nsURI.
	 *
	 * @throws ModelEvolutionException if no EModel in the evolution has that root package nsURI.
	 */
	public EModel findEModelForInstance(EObject root) throws ModelEvolutionException {
		String nsURI = root.eClass().getEPackage().getNsURI();
		for (EModel model : eModelEvolution.getModels()) {
			if (!model.getDependentEPackages().isEmpty()
					&& nsURI.equals(model.getDependentEPackages().get(0).getEPackage().getNsURI())) {
				return model;
			}
		}
		throw new ModelEvolutionException("No EModel in the evolution has root package nsURI '" + nsURI + "'");
	}

	/** The evolution lineage this upgrader drives. */
	public EModelEvolution getEvolution() {
		return eModelEvolution;
	}

	/**
	 * Walks the migrator chain one single-version step at a time from {@code sourceEModel}'s version up to
	 * {@code targetVersionId}, recording each step's timing into {@code metrics}. Returns the upgraded object,
	 * or {@code null} if the source was already at (or past) the target — the shared core of both the
	 * stream-based and object-based upgrade paths.
	 */
	private EObject runUpgradeChain(EObject sourceEObject, EModel sourceEModel, VersionIdentifier targetVersionId,
			Monitor monitor, MigrationMetrics metrics) throws ModelEvolutionException {
		EObject upgradedEObject = null;
		VersionIdentifier sourceVersionId = sourceEModel.getVersionId();
		while (targetVersionId.isGreaterThan(sourceVersionId)) {
			// Cancellation checkpoint: a chained upgrade of a large instance can run for a long time, so we
			// honour monitor.setCanceled(true) between single-version steps and stop promptly.
			checkCancelled(monitor);
			Migrator migrator = sourceEModel.getMigrator();
			if (migrator == null) {
				throw new ModelEvolutionException("No migrator found for version '" + sourceVersionId + "'");
			}
			EModel upgradedEModel = migrator.getNextEModel();
			if (upgradedEModel == null) {
				throw new ModelEvolutionException(
						"Couldn't find next model in upgrade chain after version '" + sourceVersionId + "'");
			}
			VersionIdentifier upgradedVersionId = upgradedEModel.getVersionId();
			logger.debug("Upgrading from version '" + sourceVersionId + "' to '" + upgradedVersionId + "'");
			monitor.subTask("Upgrading from version '" + sourceVersionId + "' to '" + upgradedVersionId + "'");
			SubMonitor migrationSubMonitor = new SubMonitor(monitor, ONE_UPGRADE_WORK);
			long stepStartNanos = System.nanoTime();
			upgradedEObject = runStep(migrator, sourceEObject, sourceVersionId.toString(),
					upgradedVersionId.toString(), migrationSubMonitor, metrics);
			metrics.addStep(sourceVersionId.toString(), upgradedVersionId.toString(),
					System.nanoTime() - stepStartNanos);
			// The previous target becomes the source for the next upgrade iteration.
			sourceEObject = upgradedEObject;
			sourceVersionId = upgradedVersionId;
			sourceEModel = upgradedEModel;
		}
		return upgradedEObject;
	}

	/**
	 * Runs one step, naming it in any failure: a {@link ModelEvolutionException} keeps its type and gains the step
	 * ({@link ModelEvolutionException#inStep}); anything else becomes the cause of one. The failure is recorded in
	 * {@code metrics} too. A {@link CopierMigrator} step keeps references to other documents unless this upgrader is
	 * set to remove them.
	 */
	private EObject runStep(Migrator migrator, EObject sourceEObject, String from, String to, Monitor monitor,
			MigrationMetrics metrics) throws ModelEvolutionException {
		String migratorName = migrator.getMigratorClassName();
		try {
			IMigrator step = migrator instanceof MigratorImpl ? ((MigratorImpl) migrator).getStepMigrator() : null;
			if (step != null) {
				migratorName = step.getClass().getName();
			}
			if (step instanceof CopierMigrator) {
				return ((CopierMigrator) step).migrate(sourceEObject, monitor,
						unresolvedReferences == UnresolvedReferences.KEEP, valueCarryPolicy);
			}
			return step != null ? step.migrate(sourceEObject, monitor) : migrator.migrate(sourceEObject, monitor);
		} catch (ModelEvolutionException e) {
			metrics.recordFailure(from, to, migratorName, e);
			throw e.inStep(from, to, migratorName);
		} catch (RuntimeException | LinkageError e) {
			metrics.recordFailure(from, to, migratorName, e);
			throw new ModelEvolutionException("The migration step failed: " + e, e).inStep(from, to, migratorName);
		}
	}

	/** The XML IDs of {@code root} and everything it contains in its own resource, without resolving proxies. */
	private static Map<EObject, String> idsOf(EObject root) {
		Map<EObject, String> ids = new java.util.LinkedHashMap<EObject, String>();
		if (!(root.eResource() instanceof XMLResource)) {
			return ids;
		}
		XMLResource from = (XMLResource) root.eResource();
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(java.util.Collections.singleton(root),
				false); it.hasNext();) {
			EObject object = it.next();
			String id = from.getID(object);
			if (id != null) {
				ids.put(object, id);
			}
		}
		return ids;
	}

	private static void restoreIds(Resource resource, Map<EObject, String> ids) {
		if (!(resource instanceof XMLResource) || ids.isEmpty()) {
			return;
		}
		XMLResource to = (XMLResource) resource;
		for (Map.Entry<EObject, String> entry : ids.entrySet()) {
			if (entry.getKey().eResource() == resource) {
				to.setID(entry.getKey(), entry.getValue());
			}
		}
	}

	/** The version whose content type is {@code contentType}; {@code role} names it in the error. */
	private EModel findEModelForContentType(String contentType, String role) throws ModelEvolutionException {
		EModel eModel = findEModelByContentTypeOrNsURI(contentType);
		if (eModel == null) {
			throwIfNewer(contentType);
			throw new ModelEvolutionException("EModel not found with " + role + " content type '" + contentType + "'");
		}
		return eModel;
	}

	/** The version whose content type, or else whose root package namespace, is {@code contentType}; or null. */
	private EModel findEModelByContentTypeOrNsURI(String contentType) throws ModelEvolutionException {
		if (contentType == null) {
			return null;
		}
		EModel eModel = eModelEvolution.findEModel(contentType);
		if (eModel != null) {
			return eModel;
		}
		for (EModel model : eModelEvolution.getModels()) {
			if (model.getRootEPackage() != null && contentType.equals(model.getRootEPackage().getNsURI())) {
				return model;
			}
		}
		return null;
	}

	private void throwIfNewer(String contentType) throws NewerVersionException {
		if (isNewer(contentType)) {
			throw new NewerVersionException(contentType, newestOfPrefix(contentType).getResourceDescriptor()
					.getContentType());
		}
	}

	/** A content type, or namespace, ending in a version: {@code http://acme.com/Library/2.5.0}. */
	private static final java.util.regex.Pattern VERSIONED = java.util.regex.Pattern
			.compile("^(.*?)(\\d+\\.\\d+\\.\\d+)$");

	/**
	 * The newest version whose content type or namespace is {@code contentType} but for the version at its end: under
	 * {@link Lineages#PER_LINEAGE}, of that lineage; otherwise, or if none matches, the evolution's newest.
	 */
	private EModel newestOfPrefix(String contentType) {
		java.util.regex.Matcher unknown = contentType == null ? null : VERSIONED.matcher(contentType);
		if (lineagePolicy == Lineages.PER_LINEAGE && unknown != null && unknown.matches()) {
			for (EModel model : eModelEvolution.getModels()) {
				for (String known : new String[] {
						model.getResourceDescriptor() == null ? null : model.getResourceDescriptor().getContentType(),
						model.getRootEPackage() == null ? null : model.getRootEPackage().getNsURI() }) {
					java.util.regex.Matcher m = known == null ? null : VERSIONED.matcher(known);
					if (m != null && m.matches() && m.group(1).equals(unknown.group(1))) {
						return newestFor(model);
					}
				}
			}
		}
		return eModelEvolution.getMostRecentEModelVersion();
	}

	/**
	 * Whether {@code contentType}, which is no version this evolution has, is a newer version of its model: the same
	 * as a known version's content type or namespace but for a version, at its end, above the most recent one's.
	 */
	private boolean isNewer(String contentType) {
		java.util.regex.Matcher unknown = contentType == null ? null : VERSIONED.matcher(contentType);
		if (unknown == null || !unknown.matches()) {
			return false;
		}
		VersionIdentifier version;
		try {
			version = new VersionIdentifier(unknown.group(2));
		} catch (VersionException e) {
			return false;
		}
		EModel newest = lineagePolicy == Lineages.PER_LINEAGE ? newestOfPrefix(contentType)
				: eModelEvolution.getMostRecentEModelVersion();
		if (newest == null || !version.isGreaterThan(newest.getVersionId())) {
			return false;
		}
		for (EModel model : eModelEvolution.getModels()) {
			for (String known : new String[] {
					model.getResourceDescriptor() == null ? null : model.getResourceDescriptor().getContentType(),
					model.getRootEPackage() == null ? null : model.getRootEPackage().getNsURI() }) {
				java.util.regex.Matcher m = known == null ? null : VERSIONED.matcher(known);
				if (m != null && m.matches() && m.group(1).equals(unknown.group(1))) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * {@inheritDoc} Content types are matched as {@link #getEPackages} matches them; an unknown one that is the same
	 * as a known version's but for a higher version at its end is {@link ContentTypeStatus#NEWER}.
	 *
	 * @since 1.1.0
	 */
	@Override
	public ContentTypeStatus classify(String contentType) {
		try {
			EModel eModel = findEModelByContentTypeOrNsURI(contentType);
			if (eModel == null) {
				return isNewer(contentType) ? ContentTypeStatus.NEWER : ContentTypeStatus.UNKNOWN;
			}
			EModel newest = newestFor(eModel);
			return newest.getVersionId().isGreaterThan(eModel.getVersionId()) ? ContentTypeStatus.OLDER
					: ContentTypeStatus.CURRENT;
		} catch (ModelEvolutionException e) {
			return ContentTypeStatus.UNKNOWN;
		}
	}

	/**
	 * {@inheritDoc} {@code contentType} may be the version's content type or its root package's namespace.
	 *
	 * @since 1.1.0
	 */
	@Override
	public List<EPackage> getEPackages(String contentType) throws ModelEvolutionException {
		EModel eModel = findEModelForContentType(contentType, "the");
		java.util.Set<EPackage> packages = new java.util.LinkedHashSet<EPackage>();
		if (eModel.getRootEPackage() != null) {
			addWithSubpackages(eModel.getRootEPackage().getEPackage(), packages);
		}
		for (VersionedEPackageDescriptor descriptor : eModel.getDependentEPackages()) {
			addWithSubpackages(descriptor.getEPackage(), packages);
		}
		return new java.util.ArrayList<EPackage>(packages);
	}

	private static void addWithSubpackages(EPackage ePackage, java.util.Set<EPackage> packages) {
		if (ePackage != null && packages.add(ePackage)) {
			for (EPackage sub : ePackage.getESubpackages()) {
				addWithSubpackages(sub, packages);
			}
		}
	}

	/**
	 * {@inheritDoc} As {@link #upgrade(EObject, EModel, EModel, Monitor)}, the versions named by content type or
	 * root package namespace.
	 *
	 * @since 1.1.0
	 */
	@Override
	public EObject upgrade(EObject root, String sourceContentType, String targetContentType, Monitor monitor)
			throws ModelEvolutionException {
		return upgrade(root, findEModelForContentType(sourceContentType, "source"),
				findEModelForContentType(targetContentType, "target"), monitor);
	}

	/** Throws {@link MigrationCancelledException} if the monitor has been cancelled. */
	private static void checkCancelled(Monitor monitor) throws MigrationCancelledException {
		if (monitor != null && monitor.isCanceled()) {
			throw new MigrationCancelledException("Migration cancelled");
		}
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
			resource.load(inputStream, com.humanfactor.emf.upgrade.SecureXml.emfLoadOptions(null));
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

		if (sourceEModel == null) {
			throwIfNewer(sourceContentType);
			throw new ModelEvolutionException("Unable to find an EModel for content type: " + sourceContentType);
		}
		EModel targetEModel = newestFor(sourceEModel);

		if (targetEModel.getVersionId().isGreaterThan(sourceEModel.getVersionId())) {
			needsUpgrade = true;
		} else {
			needsUpgrade = false;
		}
		return needsUpgrade;
	}

	public int getNumberOfUpgradesNeeded(String sourceContentType) throws ModelEvolutionException {
		return getNumberOfUpgradesNeeded(sourceContentType, getMostRecentContentType(sourceContentType));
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
