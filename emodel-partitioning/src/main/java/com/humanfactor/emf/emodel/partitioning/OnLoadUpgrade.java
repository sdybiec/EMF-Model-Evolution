package com.humanfactor.emf.emodel.partitioning;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
import com.humanfactor.emf.emodel.upgrade.copier.NeighbourReader;
import com.humanfactor.emf.emodel.upgrade.copier.ValueCarryPolicy;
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
 * <h2>Which steps run on load</h2>
 * <ul>
 * <li><b>L0</b> steps run as each partition loads.</li>
 * <li><b>L1</b> steps run as each partition loads too, reading the partitions they look into at the step's source
 * version. Those are read from the model as it was before the upgrade: while the chain holds an L1 step, the
 * upgrade keeps a copy of each partition, in {@code .cambium/originals/} beside the model's {@code partitions/}, so in
 * its store if it has one, before it is first overwritten or deleted, and brings it to the version a step reads, migrating it there too if it is older. A partition so
 * migrated sees the model as it was before the application changed it, as the driver would have. The copies are
 * deleted by the {@link #drain} that leaves every partition at the target version.</li>
 * <li><b>L2</b> steps, which move objects between partitions, cannot run one partition at a time:
 * {@link #install} runs the {@link PartitionedMigrationDriver} on the whole model, up to and including the last L2
 * step on the way to the target, before the application loads anything; the steps after it run on load.</li>
 * <li>L3 steps, and steps that declare no locality, are refused.</li>
 * </ul>
 * <p>
 * The model is in Tessera's directory layout, {@code <base>/partitions/<id>.xmi}, as for the driver. A partition
 * whose chain is L0 throughout is upgraded with {@link EModelEvolutionModelUpgrader}'s stream upgrade, and one whose
 * chain holds an L1 step as the driver migrates a partition; either keeps each reference to another partition as
 * it was written, translated to the target version. Reading a partition does not rewrite its file: it is written
 * at the target version when it is next saved, or by {@link #drain}.
 * <p>
 * Install it after {@link DefaultPartitionManager#installStore}, if the model is in a store: the upgrade finds the
 * partitions with {@link DefaultPartitionManager#storedPartitions()}, and reads and writes each through the URI
 * handler in front of it, so its status, drain and checks see what the store holds. An L2 step is refused for a
 * model in a store, as the driver run it needs works on the local file system.
 * <p>
 * The copies an L1 step reads are read and written through the same URI handlers as the partitions, so for a model
 * in a store they are in the store, where every process that opens the model with the upgrade installed finds them.
 * A partition saved without the upgrade installed has no copy: an L1 step that reads it fails, and so does loading
 * the partition it migrates.
 *
 * @since 1.3.0
 */
public final class OnLoadUpgrade {

	private static final Logger logger = LoggerFactory.getLogger(OnLoadUpgrade.class);

	private final DefaultPartitionManager manager;
	private final Path base;
	/** Where the model's partitions are: under {@code base} on disk, or in the manager's store. */
	private URI partitionsDirectory;
	private final PartitionedMigrationDriver driver;
	private final EModel target;
	private final String targetNsURI;
	private final EModelEvolutionModelUpgrader upgrader;
	private final Handler handler = new Handler();
	/** By source namespace: whether the chain from it to the target runs on load (null) or the step that cannot. */
	private final Map<String, CopierMigrator> firstNonLocalStep = new HashMap<String, CopierMigrator>();
	/** By source namespace: the chain from it to the target, once checked. */
	private final Map<String, List<CopierMigrator>> chains = new HashMap<String, List<CopierMigrator>>();
	/** By namespace: a reader of the model's partitions at that version, for the L1 steps that read them there. */
	private final Map<String, NeighbourReader> readers = new HashMap<String, NeighbourReader>();
	private final Options options;
	/** Where the partitions are kept as they were before the upgrade, for L1 steps to read. */
	/** The partitions whose originals this upgrade kept, by file name, for the drain to delete. */
	private final java.util.Set<String> keptHere = new java.util.TreeSet<String>();
	/** Whether a chain holds an L1 step, so the partitions' originals are kept. */
	private boolean keepOriginals;
	private PartitionedMigrationDriver.Report driverReport;
	private int upgradedOnLoad;

	private OnLoadUpgrade(DefaultPartitionManager manager, Path base, EModelEvolution evolution, EModel target,
			Options options) {
		this.manager = manager;
		this.base = base.toAbsolutePath();
		this.partitionsDirectory = localPartitions();
		this.driver = new PartitionedMigrationDriver(evolution);
		this.target = target;
		this.targetNsURI = target.getRootEPackage().getNsURI();
		this.upgrader = new EModelEvolutionModelUpgrader(evolution);
		this.options = options;
	}

	/**
	 * The directory where the upgrade keeps what it needs: beside the model's {@code partitions/}, so in its store if
	 * it has one, the partitions' originals; in the local {@code base}, the work of the driver run that
	 * {@link #install} makes for L2 steps.
	 *
	 * @since 2.0.0
	 */
	public static final String STATE = ".cambium";

	/**
	 * How an upgrade on load runs.
	 *
	 * @since 2.0.0
	 */
	public static final class Options {
		/** How many partitions each version's reader for L1 steps holds resident, at least 1. */
		public int neighbourBudget = 8;
		/**
		 * The work directory of the driver run {@link #install} makes when the chain holds an L2 step; by default
		 * {@code <base>/.cambium/work}.
		 */
		public Path work;
		/** The options of that driver run; by default the driver's own. */
		public PartitionedMigrationDriver.Options driver = new PartitionedMigrationDriver.Options();
		/** The value-carry check of the steps run on load; see {@link ValueCarryPolicy}. */
		public ValueCarryPolicy valueCarry = ValueCarryPolicy.OFF;
	}

	/** As {@link #install(DefaultPartitionManager, Path, EModelEvolution, EModel)}, to the most recent version. */
	public static OnLoadUpgrade install(DefaultPartitionManager manager, Path base, EModelEvolution evolution)
			throws IOException, ModelEvolutionException {
		return install(manager, base, evolution, evolution.getMostRecentEModelVersion());
	}

	/** As {@link #install(DefaultPartitionManager, Path, EModelEvolution, EModel, Options)}, with default options. */
	public static OnLoadUpgrade install(DefaultPartitionManager manager, Path base, EModelEvolution evolution,
			EModel target) throws IOException, ModelEvolutionException {
		return install(manager, base, evolution, target, new Options());
	}

	/**
	 * Puts the upgrade in front of {@code manager}'s loading of the model under {@code base}. If the chain from a
	 * partition to {@code target} holds an L2 step, first migrates the whole model past the last such step with the
	 * {@link PartitionedMigrationDriver}, before the application loads anything.
	 *
	 * @param manager   the manager the application loads the model through; the target version's packages must be
	 *                  registered with its resource set, as for any model it loads
	 * @param base      the model's base directory, which holds {@code partitions/}; for a model in a store, a local
	 *                  directory, where the upgrade keeps its state. The partitions are those
	 *                  {@link DefaultPartitionManager#storedPartitions()} lists, through the store if one is
	 *                  installed
	 * @param evolution the model's evolution
	 * @param target    the version every partition is loaded at
	 * @param options   how it runs
	 * @throws ModelEvolutionException if a partition is at a version the evolution does not know, or newer than
	 *                                 {@code target}, or the chain from it to {@code target} holds an L3 step or one
	 *                                 that declares no locality, or an L2 step while partitions are at versions on
	 *                                 both sides of it or {@code manager} has loaded partitions already; the message
	 *                                 names the step and what to do
	 * @since 2.0.0
	 */
	public static OnLoadUpgrade install(DefaultPartitionManager manager, Path base, EModelEvolution evolution,
			EModel target, Options options) throws IOException, ModelEvolutionException {
		OnLoadUpgrade upgrade = new OnLoadUpgrade(manager, base, evolution, target, options);
		DirectorySwap.recover(upgrade.base);
		List<URI> partitions = upgrade.partitions();
		if (!partitions.isEmpty()) {
			upgrade.partitionsDirectory = partitions.get(0).trimSegments(1);
		}
		upgrade.migratePastMoves();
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

	/**
	 * What the driver run {@link #install} made for the chain's L2 steps reported, or {@code null} if it made none.
	 *
	 * @since 2.0.0
	 */
	public PartitionedMigrationDriver.Report getDriverReport() {
		return driverReport;
	}

	/**
	 * If a partition's chain to the target holds an L2 step, migrates the whole model with the driver to the target
	 * of the last one, so the steps left run on load.
	 */
	private void migratePastMoves() throws IOException, ModelEvolutionException {
		Map<String, Integer> namespaces = namespaces();
		EModel lastMoveTarget = null;
		CopierMigrator lastMove = null;
		for (String nsURI : namespaces.keySet()) {
			if (targetNsURI.equals(nsURI)) {
				continue;
			}
			EModel source = driver.findEModel(nsURI);
			if (source == null) {
				throw new ModelEvolutionException("A partition is at " + nsURI + ", which is no version in the evolution");
			}
			// The chains to the target are each other's tails: the last L2 step of the longest is the last of all.
			for (CopierMigrator step : driver.chain(source, target)) {
				if (Locality.isDeclared(step) && Locality.of(step) == Locality.L2) {
					EModel stepTarget = driver.findEModel(step.getTargetEModelPackageURI());
					if (lastMoveTarget == null || driver.chain(stepTarget, target).size() < driver
							.chain(lastMoveTarget, target).size()) {
						lastMoveTarget = stepTarget;
						lastMove = step;
					}
				}
			}
		}
		if (lastMove == null) {
			return;
		}
		// Every partition must be on the same side of it, and those before it at one version, for the driver.
		List<String> before = new ArrayList<String>();
		List<String> after = new ArrayList<String>();
		for (String nsURI : namespaces.keySet()) {
			boolean moves = false;
			if (!targetNsURI.equals(nsURI)) {
				for (CopierMigrator step : driver.chain(driver.findEModel(nsURI), target)) {
					moves |= step == lastMove;
				}
			}
			(moves ? before : after).add(versionOf(nsURI));
		}
		if (before.size() > 1 || !after.isEmpty()) {
			throw PartitionedMigrationDriver.inStep(new ModelEvolutionException("The step "
					+ lastMove.getSourceEModelPackageURI() + " -> " + lastMove.getTargetEModelPackageURI() + " ("
					+ lastMove.getClass().getName() + ") on the way to " + target.getVersionId()
					+ " is L2: it moves objects between partitions, so the whole model is migrated past it first, with"
					+ " the PartitionedMigrationDriver, which needs every partition at one version. Partitions are at "
					+ before + (after.isEmpty() ? "" : ", and past the step at " + after)
					+ ". Bring them to one version first: for instance, drain an upgrade on load to "
					+ versionOf(lastMove.getSourceEModelPackageURI())), lastMove);
		}
		if (!partitionsDirectory.equals(localPartitions())) {
			throw PartitionedMigrationDriver.inStep(new ModelEvolutionException("The step "
					+ lastMove.getSourceEModelPackageURI() + " -> " + lastMove.getTargetEModelPackageURI() + " ("
					+ lastMove.getClass().getName() + ") on the way to " + target.getVersionId()
					+ " is L2, so install migrates the whole model past it first with the PartitionedMigrationDriver,"
					+ " which works on a model on the local file system, and this one is in " + partitionsDirectory
					+ ". Migrate a local copy of the model past the step with the driver, and store that"), lastMove);
		}
		if (!manager.resourceSet().getResources().isEmpty()) {
			throw PartitionedMigrationDriver.inStep(new ModelEvolutionException("The step "
					+ lastMove.getSourceEModelPackageURI() + " -> " + lastMove.getTargetEModelPackageURI() + " ("
					+ lastMove.getClass().getName() + ") on the way to " + target.getVersionId()
					+ " is L2, so install migrates the whole model past it first, which it must do before the manager"
					+ " loads anything; it has loaded " + manager.resourceSet().getResources().size()
					+ " resources. Install the upgrade before loading the model"), lastMove);
		}
		Path work = options.work != null ? options.work : base.resolve(STATE).resolve("work");
		logger.info("Migrating {} to {} with the PartitionedMigrationDriver before upgrading on load: the step {} -> {}"
				+ " moves objects between partitions", base, lastMoveTarget.getVersionId(),
				lastMove.getSourceEModelPackageURI(), lastMove.getTargetEModelPackageURI());
		driverReport = driver.migrate(base, lastMoveTarget, work, PartitionedMigrationDriver.directorySwap(base),
				options.driver);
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
		for (URI uri : partitions()) {
			if (monitor != null && monitor.isCanceled()) {
				report.cancelled = true;
				break;
			}
			String name = uri.lastSegment();
			if (targetNsURI.equals(namespaceOf(uri))) {
				report.alreadyAtTarget++;
				continue;
			}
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
		if (!report.cancelled && report.leftToTheApplication.isEmpty() && status().isComplete()) {
			deleteOriginals(); // no L1 step has a partition left to read for
		}
		logger.info("Drained {} partitions of {}: {}", report.drained, partitionsDirectory, report);
		return report;
	}

	private Map<String, Integer> namespaces() throws IOException {
		Map<String, Integer> counts = new TreeMap<String, Integer>();
		for (URI partition : partitions()) {
			counts.merge(namespaceOf(partition), 1, Integer::sum);
		}
		return counts;
	}

	/** {@code <base>/partitions}, where a model on the local file system keeps its partitions. */
	private URI localPartitions() {
		return URI.createFileURI(base.resolve(PartitionedMigrationDriver.PARTITIONS).toString());
	}

	/**
	 * The model's partitions, as the manager lists them ({@link DefaultPartitionManager#storedPartitions()}): through
	 * its store, if one is installed, or on the file system.
	 */
	private List<URI> partitions() throws IOException {
		try {
			return manager.storedPartitions();
		} catch (UnsupportedOperationException e) {
			throw new IOException("Cannot list the partitions of the model to upgrade on load: " + e.getMessage(), e);
		} catch (java.io.UncheckedIOException e) {
			throw e.getCause();
		}
	}

	/** The namespace of the partition {@code uri}'s root, read as the manager would read it, from its root element. */
	private String namespaceOf(URI uri) throws IOException {
		try (InputStream in = handler.next(uri).createInputStream(uri, Collections.emptyMap())) {
			return PartitionedMigrationDriver.rootNamespace(in, uri.lastSegment());
		}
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
			List<CopierMigrator> chain = driver.chain(source, target);
			for (CopierMigrator step : chain) {
				Locality locality = Locality.isDeclared(step) ? Locality.of(step) : null;
				if (locality == Locality.L1) {
					keepOriginals = true;
				} else if (locality != Locality.L0) {
					blocking = step;
					break;
				}
			}
			firstNonLocalStep.put(nsURI, blocking);
			chains.put(nsURI, chain);
		}
		CopierMigrator blocking = firstNonLocalStep.get(nsURI);
		if (blocking != null) {
			boolean declared = Locality.isDeclared(blocking);
			Locality locality = Locality.of(blocking);
			throw PartitionedMigrationDriver.inStep(new ModelEvolutionException("A partition is at "
					+ source.getVersionId() + ", and the step " + blocking.getSourceEModelPackageURI() + " -> "
					+ blocking.getTargetEModelPackageURI() + " (" + blocking.getClass().getName() + ") on the way to "
					+ target.getVersionId() + (declared ? " is " + locality : " declares no @MigrationLocality")
					+ (locality == Locality.L2 ? ", and the partition was not migrated past it when the upgrade was"
							+ " installed" : "")
					+ ". Upgrade on load runs L0, L1 and L2 steps that say so. "
					+ (declared ? "Migrate the model past that step with the PartitionedMigrationDriver first, to "
							+ blocking.getTargetEModelPackageURI() + " or later; on load can take it from there"
							: "Declare the step's @MigrationLocality")), blocking);
		}
		return source;
	}

	/** Whether the chain from {@code nsURI} to the target runs only L0 steps. */
	private boolean isLocal(String nsURI) {
		for (CopierMigrator step : chains.get(nsURI)) {
			if (Locality.of(step) != Locality.L0) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The partition {@code uri} as it was before the upgrade: the copy kept of it, or, if none was, the file, which
	 * must then not be at the target version yet.
	 */
	private byte[] original(URI uri) throws IOException {
		URI kept = originalOf(uri);
		if (converter().exists(kept, Collections.emptyMap())) {
			try (InputStream in = converter().createInputStream(kept, Collections.emptyMap())) {
				return in.readAllBytes();
			}
		}
		byte[] bytes;
		try (InputStream in = handler.next(uri).createInputStream(uri, Collections.emptyMap())) {
			bytes = in.readAllBytes();
		}
		if (targetNsURI.equals(PartitionedMigrationDriver.rootNamespace(new ByteArrayInputStream(bytes),
				uri.lastSegment()))) {
			throw new IOException("An L1 step reads the partition " + uri.lastSegment() + " as it was before the"
					+ " upgrade, but it is at " + target.getVersionId() + " on disk, and no copy of it as it was is kept"
					+ " at " + kept + ": it was saved, or written, without this upgrade installed");
		}
		return bytes;
	}

	/**
	 * Keeps a copy of the partition {@code uri} as it is on disk, if it is not at the target version and no copy is
	 * kept yet, before it is overwritten or deleted.
	 */
	private synchronized void keepOriginal(URI uri) throws IOException {
		URI kept = originalOf(uri);
		URIHandler next = handler.next(uri);
		if (converter().exists(kept, Collections.emptyMap()) || !next.exists(uri, Collections.emptyMap())) {
			return;
		}
		byte[] bytes;
		try (InputStream in = next.createInputStream(uri, Collections.emptyMap())) {
			bytes = in.readAllBytes();
		}
		if (targetNsURI.equals(PartitionedMigrationDriver.rootNamespace(new ByteArrayInputStream(bytes),
				uri.lastSegment()))) {
			return;
		}
		if (kept.isFile()) {
			// Written whole or not at all: a copy cut short would be read as the original.
			Path file = Path.of(kept.toFileString());
			Files.createDirectories(file.getParent());
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.write(temp, bytes);
			Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} else {
			// Through the store, beside the model: Tessera's stores publish an object whole when it is closed.
			try (OutputStream out = converter().createOutputStream(kept, Collections.emptyMap())) {
				out.write(bytes);
			}
		}
		keptHere.add(uri.lastSegment());
	}

	/**
	 * Where the original of the partition {@code uri} is kept: {@code .cambium/originals/} beside the model's
	 * {@code partitions/}, so in the model's store if it has one, where every process that opens the model finds it.
	 */
	private URI originalOf(URI uri) {
		return originals().appendSegment(uri.lastSegment());
	}

	/** {@code <model>/.cambium/originals}, the model being the directory that holds {@code partitions/}. */
	URI originals() {
		return partitionsDirectory.trimSegments(1).appendSegment(STATE).appendSegment("originals");
	}

	/** The manager's URI converter, through which the originals are read and written, as the partitions are. */
	private URIConverter converter() {
		return manager.resourceSet().getURIConverter();
	}

	/**
	 * Deletes the originals of the model's partitions, and of any this upgrade kept that are no longer in the model.
	 * An original kept by another process, of a partition deleted since, is not listed anywhere, and stays.
	 */
	private void deleteOriginals() throws IOException {
		java.util.Set<String> names = new java.util.TreeSet<String>(keptHere);
		for (URI partition : partitions()) {
			names.add(partition.lastSegment());
		}
		for (String name : names) {
			URI kept = originals().appendSegment(name);
			if (converter().exists(kept, Collections.emptyMap())) {
				converter().delete(kept, Collections.emptyMap());
			}
		}
		keptHere.clear();
		URI directory = originals();
		if (directory.isFile()) {
			Path path = Path.of(directory.toFileString());
			try (java.util.stream.Stream<Path> left = Files.isDirectory(path) ? Files.list(path) : null) {
				if (left != null && !left.findAny().isPresent()) {
					Files.delete(path);
				}
			}
		}
	}

	/** The partition {@code uri} at the version {@code nsURI}, from its original, migrated there if it is older. */
	private byte[] partitionAt(URI uri, String nsURI) throws IOException {
		byte[] bytes = original(uri);
		String name = uri.lastSegment();
		String version = PartitionedMigrationDriver.rootNamespace(new ByteArrayInputStream(bytes), name);
		if (nsURI.equals(version)) {
			return bytes;
		}
		try {
			EModel from = driver.findEModel(version);
			EModel to = driver.findEModel(nsURI);
			List<CopierMigrator> chain;
			try {
				chain = from == null || to == null ? null : driver.chain(from, to);
			} catch (ModelEvolutionException e) {
				chain = null;
			}
			if (chain == null) {
				throw new IOException("An L1 step reads the partition " + name + " at " + versionOf(nsURI)
						+ ", but it was at " + versionOf(version) + " before the upgrade, which does not migrate to "
						+ versionOf(nsURI));
			}
			for (CopierMigrator step : chain) {
				Locality locality = Locality.isDeclared(step) ? Locality.of(step) : null;
				if (locality != Locality.L0 && locality != Locality.L1) {
					throw new IOException("An L1 step reads the partition " + name + " at " + versionOf(nsURI)
							+ ", and it was at " + versionOf(version) + " before the upgrade; the step "
							+ step.getClass().getName() + " on the way there cannot run on load");
				}
			}
			return driver.migratePartition(uri, bytes, chain, this::readerFor, options.valueCarry);
		} catch (ModelEvolutionException e) {
			throw new IOException("Could not read the partition " + name + " at " + versionOf(nsURI) + ": "
					+ e.getMessage(), e);
		}
	}

	/**
	 * The reader {@code step} reads other partitions through: for an L1 step, one that reads them at its source
	 * version, as they were before the upgrade; else none.
	 */
	private NeighbourReader readerFor(CopierMigrator step) {
		if (Locality.of(step) != Locality.L1) {
			return null;
		}
		return readers.computeIfAbsent(step.getSourceEModelPackageURI(), nsURI -> {
			ResourceSet resourceSet = driver.newResourceSet();
			resourceSet.getURIConverter().getURIHandlers().add(0, new AtVersion(nsURI));
			return new LruNeighbourReader(resourceSet, Math.max(1, options.neighbourBudget));
		});
	}

	/** Serves the model's partitions, read-only, at one version, as they were before the upgrade. */
	private final class AtVersion extends org.eclipse.emf.ecore.resource.impl.URIHandlerImpl {

		private final String nsURI;

		AtVersion(String nsURI) {
			this.nsURI = nsURI;
		}

		@Override
		public boolean canHandle(URI uri) {
			return isPartition(uri);
		}

		@Override
		public InputStream createInputStream(URI uri, Map<?, ?> options) throws IOException {
			return new ByteArrayInputStream(partitionAt(uri, nsURI));
		}

		@Override
		public OutputStream createOutputStream(URI uri, Map<?, ?> options) throws IOException {
			throw new IOException("The partitions an L1 step reads are read-only: " + uri);
		}

		@Override
		public void delete(URI uri, Map<?, ?> options) throws IOException {
			throw new IOException("The partitions an L1 step reads are read-only: " + uri);
		}

		@Override
		public boolean exists(URI uri, Map<?, ?> options) {
			return converter().exists(originalOf(uri), Collections.emptyMap()) || handler.next(uri).exists(uri, options);
		}
	}

	/** Whether {@code uri} is a partition file of this model. */
	private boolean isPartition(URI uri) {
		return uri != null && "xmi".equals(uri.fileExtension()) && partitionsDirectory.equals(uri.trimSegments(1));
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
				if (isLocal(nsURI)) {
					upgraded = upgrader.upgradeModel(new ByteArrayInputStream(bytes), uri, source, target,
							new BasicMonitor());
				} else {
					upgraded = new ByteArrayInputStream(driver.migratePartition(uri, bytes, chains.get(nsURI),
							this::readerFor, options.valueCarry));
				}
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

		URIHandler next(URI uri) {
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
			if (keepOriginals) {
				keepOriginal(uri); // an L1 step may yet read it as it was
			}
			return next(uri).createOutputStream(uri, options);
		}

		@Override
		public void delete(URI uri, Map<?, ?> options) throws IOException {
			if (keepOriginals) {
				keepOriginal(uri);
			}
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
