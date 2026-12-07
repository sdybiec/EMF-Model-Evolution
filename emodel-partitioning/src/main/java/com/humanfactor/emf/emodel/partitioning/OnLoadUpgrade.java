package com.humanfactor.emf.emodel.partitioning;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.URIHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.eviction.DefaultEvictionManager;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.ResourceLoadException;

/**
 * Upgrades a partitioned model as an application uses it: each partition is migrated to the target version as
 * Tessera's {@link DefaultPartitionManager} loads it, so the application only ever sees the target version, and
 * the model on disk converges as partitions are saved. {@link #drain} upgrades and saves the partitions nobody has
 * touched, and {@link #status} reports how many partitions are at which version.
 * <p>
 * Only L0 steps run on load: a step that reads another partition (L1) needs that partition at the step's source
 * version, which an application that has already saved it past that version no longer has. {@link #install}
 * refuses a model whose chain, from its oldest partition to the target, holds a step that is not L0; migrate it
 * past that step with the {@link PartitionedMigrationDriver} first.
 * <p>
 * The model is in Tessera's directory layout, {@code <base>/partitions/<id>.xmi}, as for the driver. A partition
 * is upgraded with {@link EModelEvolutionModelUpgrader}'s stream upgrade, which keeps each reference to another
 * partition as it was written, translated to the target version. Reading a partition does not rewrite its file:
 * it is written at the target version when it is next saved, or by {@link #drain}.
 * <p>
 * Install it after {@link DefaultPartitionManager#installStore}, if the model is in a store: the upgrade reads each
 * partition through the URI handler in front of it.
 *
 * @since 1.3.0
 */
public final class OnLoadUpgrade {

	private static final Logger logger = LoggerFactory.getLogger(OnLoadUpgrade.class);

	private final DefaultPartitionManager manager;
	private final Path base;
	private final URI partitionsDirectory;
	private final PartitionedMigrationDriver driver;
	private final EModel target;
	private final String targetNsURI;
	private final EModelEvolutionModelUpgrader upgrader;
	private final Handler handler = new Handler();
	/** By source namespace: whether the chain from it to the target is L0 throughout (null) or its first other step. */
	private final Map<String, CopierMigrator> firstNonLocalStep = new HashMap<String, CopierMigrator>();
	private int upgradedOnLoad;

	private OnLoadUpgrade(DefaultPartitionManager manager, Path base, EModelEvolution evolution, EModel target) {
		this.manager = manager;
		this.base = base.toAbsolutePath();
		this.partitionsDirectory = URI.createFileURI(this.base.resolve(PartitionedMigrationDriver.PARTITIONS).toString());
		this.driver = new PartitionedMigrationDriver(evolution);
		this.target = target;
		this.targetNsURI = target.getRootEPackage().getNsURI();
		this.upgrader = new EModelEvolutionModelUpgrader(evolution);
	}

	/** As {@link #install(DefaultPartitionManager, Path, EModelEvolution, EModel)}, to the most recent version. */
	public static OnLoadUpgrade install(DefaultPartitionManager manager, Path base, EModelEvolution evolution)
			throws IOException, ModelEvolutionException {
		return install(manager, base, evolution, evolution.getMostRecentEModelVersion());
	}

	/**
	 * Puts the upgrade in front of {@code manager}'s loading of the model under {@code base}.
	 *
	 * @param manager   the manager the application loads the model through; the target version's packages must be
	 *                  registered with its resource set, as for any model it loads
	 * @param base      the model's base directory, which holds {@code partitions/}
	 * @param evolution the model's evolution
	 * @param target    the version every partition is loaded at
	 * @throws ModelEvolutionException if a partition is at a version the evolution does not know, or newer than
	 *                                 {@code target}, or the chain from the oldest partition to {@code target} holds
	 *                                 a step that is not L0; the message names the step and what to do
	 */
	public static OnLoadUpgrade install(DefaultPartitionManager manager, Path base, EModelEvolution evolution,
			EModel target) throws IOException, ModelEvolutionException {
		OnLoadUpgrade upgrade = new OnLoadUpgrade(manager, base, evolution, target);
		for (String nsURI : upgrade.namespaces().keySet()) {
			upgrade.checkChainFrom(nsURI);
		}
		URIConverter converter = manager.resourceSet().getURIConverter();
		converter.getURIHandlers().add(0, upgrade.handler);
		logger.info("Upgrading the partitions of {} to {} as they load", base, target.getVersionId());
		return upgrade;
	}

	/** Takes the upgrade out of the manager's loading: partitions load as they are on disk again. */
	public void uninstall() {
		manager.resourceSet().getURIConverter().getURIHandlers().remove(handler);
	}

	/** How many partitions have been upgraded as they loaded, since install. */
	public synchronized int getPartitionsUpgradedOnLoad() {
		return upgradedOnLoad;
	}

	/** How many of the model's partitions are at each version on disk, read without loading any of them. */
	public Status status() throws IOException {
		Status status = new Status();
		status.targetVersion = String.valueOf(target.getVersionId());
		for (Map.Entry<String, Integer> entry : namespaces().entrySet()) {
			String version = versionOf(entry.getKey());
			status.partitionsByVersion.merge(version, entry.getValue(), Integer::sum);
			status.partitions += entry.getValue();
			if (!targetNsURI.equals(entry.getKey())) {
				status.remaining += entry.getValue();
			}
		}
		return status;
	}

	/**
	 * Upgrades and saves every partition that is not yet at the target version on disk, one at a time, each in its
	 * own {@linkplain DefaultPartitionManager#operation() operation} of the manager. A partition the application
	 * has loaded and changed is left to the application's own save, which writes it at the target version; it is
	 * listed in the report. A partition this loads only for the drain is unloaded again.
	 *
	 * @param progress told of each partition drained; may be {@code null}
	 * @param monitor  stops the drain between partitions when cancelled; may be {@code null}
	 */
	public DrainReport drain(Progress progress, Monitor monitor) throws IOException {
		DrainReport report = new DrainReport();
		ResourceSet resourceSet = manager.resourceSet();
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			if (monitor != null && monitor.isCanceled()) {
				report.cancelled = true;
				break;
			}
			String name = partition.getFileName().toString();
			if (targetNsURI.equals(PartitionedMigrationDriver.rootNamespace(partition))) {
				report.alreadyAtTarget++;
				continue;
			}
			URI uri = URI.createFileURI(partition.toAbsolutePath().toString());
			try (DefaultEvictionManager.Operation operation = manager.operation()) {
				Resource loaded = resourceSet.getResource(uri, false);
				boolean wasLoaded = loaded != null && loaded.isLoaded();
				if (wasLoaded && loaded.isModified()) {
					report.leftToTheApplication.add(name);
					continue;
				}
				Resource resource = resourceSet.getResource(uri, true);
				resource.save(null);
				resource.setModified(false);
				if (!wasLoaded) {
					resource.unload();
				}
			}
			report.drained++;
			if (progress != null) {
				progress.drained(name, report.drained);
			}
		}
		logger.info("Drained {} partitions of {}: {}", report.drained, base, report);
		return report;
	}

	private Map<String, Integer> namespaces() throws IOException {
		Map<String, Integer> counts = new TreeMap<String, Integer>();
		for (Path partition : PartitionedMigrationDriver.listPartitions(base)) {
			counts.merge(PartitionedMigrationDriver.rootNamespace(partition), 1, Integer::sum);
		}
		return counts;
	}

	private String versionOf(String nsURI) {
		try {
			EModel eModel = driver.findEModel(nsURI);
			return eModel == null ? nsURI : String.valueOf(eModel.getVersionId());
		} catch (ModelEvolutionException e) {
			return nsURI;
		}
	}

	/** The source version's EModel, having checked that the chain from it to the target runs on load. */
	private synchronized EModel checkChainFrom(String nsURI) throws ModelEvolutionException {
		EModel source = driver.findEModel(nsURI);
		if (source == null) {
			throw new ModelEvolutionException("A partition is at " + nsURI + ", which is no version in the evolution");
		}
		if (!firstNonLocalStep.containsKey(nsURI)) {
			CopierMigrator blocking = null;
			for (CopierMigrator step : driver.chain(source, target)) {
				if (Locality.of(step) != Locality.L0) {
					blocking = step;
					break;
				}
			}
			firstNonLocalStep.put(nsURI, blocking);
		}
		CopierMigrator blocking = firstNonLocalStep.get(nsURI);
		if (blocking != null) {
			Locality locality = Locality.of(blocking);
			throw PartitionedMigrationDriver.inStep(new ModelEvolutionException("A partition is at "
					+ source.getVersionId() + ", and the step " + blocking.getSourceEModelPackageURI() + " -> "
					+ blocking.getTargetEModelPackageURI() + " (" + blocking.getClass().getName() + ") on the way to "
					+ target.getVersionId() + " is " + locality
					+ (Locality.isDeclared(blocking) ? "" : ", since it declares no @MigrationLocality")
					+ ". Upgrade on load runs L0 steps only. Migrate the model past that step with the"
					+ " PartitionedMigrationDriver first, to " + blocking.getTargetEModelPackageURI()
					+ " or later; on load can take it from there"), blocking);
		}
		return source;
	}

	/** Whether {@code uri} is a partition file of this model. */
	private boolean isPartition(URI uri) {
		return uri != null && uri.isFile() && "xmi".equals(uri.fileExtension())
				&& partitionsDirectory.equals(uri.trimSegments(1));
	}

	/** Upgrades the partition {@code bytes}, read from {@code uri}, to the target version if it is older. */
	private InputStream upgrade(URI uri, byte[] bytes) throws IOException {
		String name = uri.lastSegment();
		String nsURI = PartitionedMigrationDriver.rootNamespace(new ByteArrayInputStream(bytes), name);
		if (targetNsURI.equals(nsURI)) {
			return new ByteArrayInputStream(bytes);
		}
		try {
			EModel source = checkChainFrom(nsURI);
			InputStream upgraded;
			synchronized (this) {
				upgraded = upgrader.upgradeModel(new ByteArrayInputStream(bytes), uri, source, target,
						new BasicMonitor());
				upgradedOnLoad++;
			}
			logger.debug("Upgraded the partition {} from {} to {} on load", name, source.getVersionId(),
					target.getVersionId());
			return upgraded;
		} catch (ModelEvolutionException | ResourceLoadException e) {
			throw new IOException("Could not upgrade the partition " + name + " on load: " + e.getMessage(), e);
		}
	}

	/**
	 * The URI handler in front of the manager's: reads a partition file through the handler that would have read
	 * it, then upgrades it. Everything else goes to that handler unchanged.
	 */
	private final class Handler implements URIHandler {

		private URIHandler next(URI uri) {
			for (URIHandler candidate : manager.resourceSet().getURIConverter().getURIHandlers()) {
				if (candidate != this && candidate.canHandle(uri)) {
					return candidate;
				}
			}
			throw new IllegalStateException("No URI handler for " + uri);
		}

		@Override
		public boolean canHandle(URI uri) {
			return isPartition(uri);
		}

		@Override
		public InputStream createInputStream(URI uri, Map<?, ?> options) throws IOException {
			byte[] bytes;
			try (InputStream in = next(uri).createInputStream(uri, options)) {
				bytes = in.readAllBytes();
			}
			return upgrade(uri, bytes);
		}

		@Override
		public OutputStream createOutputStream(URI uri, Map<?, ?> options) throws IOException {
			return next(uri).createOutputStream(uri, options);
		}

		@Override
		public void delete(URI uri, Map<?, ?> options) throws IOException {
			next(uri).delete(uri, options);
		}

		@Override
		public Map<String, ?> contentDescription(URI uri, Map<?, ?> options) throws IOException {
			return next(uri).contentDescription(uri, options);
		}

		@Override
		public boolean exists(URI uri, Map<?, ?> options) {
			return next(uri).exists(uri, options);
		}

		@Override
		public Map<String, ?> getAttributes(URI uri, Map<?, ?> options) {
			return next(uri).getAttributes(uri, options);
		}

		@Override
		public void setAttributes(URI uri, Map<String, ?> attributes, Map<?, ?> options) throws IOException {
			next(uri).setAttributes(uri, attributes, options);
		}
	}

	/** How far the model on disk has converged. */
	public static final class Status {
		/** The version partitions are loaded at. */
		public String targetVersion;
		/** How many partitions are at each version on disk, by version. */
		public final Map<String, Integer> partitionsByVersion = new TreeMap<String, Integer>();
		/** How many partitions the model has. */
		public int partitions;
		/** How many are not at the target version on disk yet. */
		public int remaining;

		/** Whether every partition is at the target version on disk. */
		public boolean isComplete() {
			return remaining == 0;
		}

		@Override
		public String toString() {
			return partitions + " partitions, " + remaining + " not yet at " + targetVersion + ": "
					+ partitionsByVersion;
		}
	}

	/** What a {@link #drain} did. */
	public static final class DrainReport {
		/** Partitions upgraded and saved. */
		public int drained;
		/** Partitions already at the target version on disk. */
		public int alreadyAtTarget;
		/** Partitions the application had loaded and changed, left to its own save. */
		public final List<String> leftToTheApplication = new ArrayList<String>();
		/** Whether the drain was cancelled before it finished. */
		public boolean cancelled;

		@Override
		public String toString() {
			return drained + " drained, " + alreadyAtTarget + " already at the target"
					+ (leftToTheApplication.isEmpty() ? "" : ", " + leftToTheApplication.size()
							+ " left to the application's save " + leftToTheApplication)
					+ (cancelled ? ", cancelled" : "");
		}
	}

	/** Told of each partition a {@link #drain} saves. */
	public interface Progress {
		/**
		 * @param partition the partition's file name
		 * @param drained   how many partitions the drain has saved so far
		 */
		void drained(String partition, int drained);
	}

	/** Unmodifiable view, for tests and tools. */
	Map<String, CopierMigrator> checkedChains() {
		return Collections.unmodifiableMap(firstNonLocalStep);
	}
}
