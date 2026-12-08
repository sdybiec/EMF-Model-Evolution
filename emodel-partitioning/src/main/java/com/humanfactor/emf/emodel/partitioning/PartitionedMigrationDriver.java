package com.humanfactor.emf.emodel.partitioning;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAnnotation;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.util.InternalEList;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.XMIResource;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality;
import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.upgrade.copier.MovePlan;
import com.humanfactor.emf.emodel.upgrade.copier.MovePlanner;
import com.humanfactor.emf.emodel.upgrade.copier.NeighbourReader;
import com.humanfactor.emf.emodel.upgrade.copier.ValueCarryPolicy;
import com.humanfactor.emf.emodel.upgrade.copier.VersionCopier;
import com.humanfactor.emf.partitioning.store.ManifestCommit;
import com.humanfactor.emf.upgrade.HeapUsage;
import com.humanfactor.emf.upgrade.MigrationCancelledException;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.ResourceBudget;
import com.humanfactor.emf.upgrade.SecureXml;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Migrates a model that Tessera has partitioned, one partition at a time, so that peak memory follows the largest
 * partition rather than the whole model. The model is in Tessera's directory layout,
 * {@code <base>/partitions/<fragmentRootId>.xmi}, with its sidecars ({@code *.properties} in Tessera 1.x, {@code *.sxmi}
 * in 2.0) beside it.
 * <p>
 * A run:
 * <ol>
 * <li>{@linkplain DirectorySwap#recover recovers} from a swap an earlier run died in;</li>
 * <li>detects the version every partition is at, from its root element's namespace, and refuses a model whose
 * partitions disagree;</li>
 * <li>finds the chain of steps from that version to the target in the {@link EModelEvolution}, and groups it into
 * <em>passes</em> ({@link #planPasses}): each step must be a {@link CopierMigrator} that declares its
 * {@link MigrationLocality}, L0, L1 or L2;</li>
 * <li>for each pass, migrates every partition alone, in its own {@link ResourceSet}, with each step's copier in
 * {@linkplain VersionCopier#enterPartitionScope partition scope}, and stages the result in the work directory with
 * a journal; an L1 or L2 step reads other partitions through a bounded {@link NeighbourReader};</li>
 * <li>for an L2 pass, one step that moves objects between partitions, first asks the step's {@link MovePlanner}
 * which objects move where, partition by partition; copies every partition in place, noting which partitions link
 * into a move; then moves each object through a Tessera {@code DefaultPartitionManager} on the staged model, with
 * those partitions held, whose save rewrites the partitions that refer to it, found through Tessera's
 * reverse-reference index or by the copy, and its catalog and indexes;</li>
 * <li>checks the staged model with a {@link PartitionVerifier} ({@link Options#verify});</li>
 * <li>and publishes every partition at once with a {@link Publisher}: {@link #directorySwap} or
 * {@link #manifestCommit}.</li>
 * </ol>
 * The model at {@code base} is not touched before the publish. A run that fails keeps its staged work, so a run
 * with {@link Options#resume} continues from it, or {@link #abort} discards it.
 * <p>
 * A step that loses an object's ID fails the run, naming the object, because Tessera's links between partitions
 * name objects by ID. So does a step that reads another partition without being declared L1, and copying a
 * partition that loads any other.
 * <p>
 * Not yet supported: L3 steps (refused, naming the step), models whose partitions are at different versions
 * (refused), stores other than a local directory (though {@link #manifestCommit} publishes to any Tessera
 * {@link ManifestCommit}), and running partitions in parallel.
 *
 * @since 1.1.0
 */
public final class PartitionedMigrationDriver {

	private static final Logger logger = LoggerFactory.getLogger(PartitionedMigrationDriver.class);

	/** The directory, under a model's base, that holds its partitions. */
	public static final String PARTITIONS = "partitions";

	/** Options for one run. The defaults suit a first run. */
	public static final class Options {
		/** How many other partitions an L1 step may hold resident at once. */
		public int neighbourBudget = 4;
		/**
		 * Read other partitions for an L1 step through a plain LRU resource set ({@link LruNeighbourReader})
		 * rather than Tessera's {@code PartitionManager} ({@link TesseraNeighbourReader}, the default).
		 */
		public boolean lruReader;
		/** Keep the partitions the work directory's journals record as staged, instead of migrating them again. */
		public boolean resume;
		/** Migrate, stage and verify, but publish nothing; the staged work is deleted. */
		public boolean dryRun;
		/**
		 * Check the staged model before publishing it, and fail the run, publishing nothing, if the check finds a
		 * problem. On by default; the check reads every partition twice, alone.
		 */
		public boolean verify = true;
		/**
		 * The check {@link #verify} runs; {@code null} for {@link PartitionedMigrationDriver#newVerifier()}, which
		 * checks links, opposites and versions. Supply one with {@link PartitionVerifier#join joins} to check
		 * values an L1 step copied across partitions.
		 */
		public PartitionVerifier verifier;
		/** A size guard on each partition's file, checked before it is loaded. */
		public ResourceBudget budget = ResourceBudget.unlimited();
		/** If not {@code null}, the run stops when it is cancelled, between partitions; the staged work is kept. */
		public Monitor monitor;
		/** Told of each partition staged, after its journal entry is written. May be {@code null}. */
		public Progress progress;
		/**
		 * Record the run's peak heap in the {@link Report}. It resets the JVM-wide peak counters, so leave it off
		 * when something else measures them.
		 */
		public boolean measurePeakHeap;
		/**
		 * The locality to run a step at that declares no {@link MigrationLocality}: {@link Locality#L0} or
		 * {@link Locality#L1}, or {@code null}, the default, to refuse such a step. A step that in fact moves objects
		 * between partitions is still caught: a child partition it drops or moves fails its partition, and an object
		 * it copies from another partition fails verification, as an ID in two partitions. L1 is the safer choice
		 * when unsure, since it lets the step read other partitions. Each step run this way is listed in the
		 * report's warnings.
		 *
		 * @since 1.2.0
		 */
		public Locality undeclaredSteps;
		/**
		 * Whether each step's copy of each partition is checked to carry every value across
		 * ({@link VersionCopier#checkValuesCarried}): {@code WARN} logs each value a step lost, {@code STRICT} fails
		 * the run. Off by default. References to other partitions count as carried when they are kept as proxies.
		 *
		 * @since 2.0.0
		 */
		public ValueCarryPolicy valueCarry = ValueCarryPolicy.OFF;
	}

	/** Progress, partition by partition. */
	public interface Progress {
		/**
		 * @param pass      the pass, from 0
		 * @param partition the partition's file name
		 * @param migrated  partitions migrated so far in this run, over all passes
		 */
		void staged(int pass, String partition, int migrated);
	}

	/** What a run did. */
	public static final class Report {
		/** The version the model was at, and the version it was migrated to. */
		public String sourceVersion;
		public String targetVersion;
		/** How many partitions the model has. */
		public int partitions;
		/** Each pass, as its steps: {@code 1.0.0 -> 1.1.0 (L1) -> 2.0.0 (L0)}. */
		public final List<String> passes = new ArrayList<String>();
		/** Partitions migrated in this run, over all passes. */
		public int partitionsMigrated;
		/** Partitions a resumed run found already staged. */
		public int partitionsSkippedOnResume;
		public long objectsCopied;
		/** References into other partitions, translated into the next version. */
		public long proxiesTranslated;
		/** Objects the steps created without an ID, which the driver gave a new one. */
		public long idsAssigned;
		/**
		 * Moves the L2 steps planned, and objects they moved: a move whose object is under its new parent already
		 * moves nothing.
		 *
		 * @since 1.3.0
		 */
		public long movesPlanned;
		public long objectsMoved;
		/** The most resources one partition's migration held: 1, since it never loads another partition. */
		public int maxResourcesPerPartition;
		/** Reads by L1 steps into other partitions, and the partition loads they needed. */
		public long neighbourReads;
		public long neighbourLoads;
		public int maxNeighboursResident;
		/** The largest partition file, in bytes, and its name. */
		public long largestPartitionBytes;
		public String largestPartition;
		/** The check of the staged model, or {@code null} if none ran. */
		public PartitionVerifier.Result verification;
		/** Whether this was a dry run, which published nothing. */
		public boolean dryRun;
		/** Whether the model was published. */
		public boolean published;
		/** Warnings, such as partitions over a warning budget. */
		public final List<String> warnings = new ArrayList<String>();
		/** The peak heap, in bytes, with {@link Options#measurePeakHeap}; otherwise -1. */
		public long peakHeapBytes = -1;
		public long millis;

		@Override
		public String toString() {
			return "from=" + sourceVersion + " to=" + targetVersion + " partitions=" + partitions + " passes="
					+ passes + " migrated=" + partitionsMigrated + " skippedOnResume=" + partitionsSkippedOnResume
					+ " objectsCopied=" + objectsCopied + " proxiesTranslated=" + proxiesTranslated + " idsAssigned="
					+ idsAssigned + (movesPlanned == 0 ? "" : " movesPlanned=" + movesPlanned + " objectsMoved="
							+ objectsMoved)
					+ " maxResourcesPerPartition=" + maxResourcesPerPartition + " neighbourReads=" + neighbourReads
					+ " neighbourLoads=" + neighbourLoads + " maxNeighboursResident=" + maxNeighboursResident
					+ " largestPartition=" + largestPartition + " (" + largestPartitionBytes + " bytes)"
					+ (verification == null ? "" : " verificationProblems=" + verification.problemCount)
					+ " published=" + published + (dryRun ? " dryRun" : "")
					+ (peakHeapBytes < 0 ? "" : " peakHeap=" + HeapUsage.formatBytes(peakHeapBytes)) + " millis="
					+ millis;
		}
	}

	/**
	 * Publishes the staged partitions, all or nothing. After a run that moved objects between partitions (an L2
	 * step), the staged directory also holds {@link #STAGED_SIDECARS}: Tessera's sidecars, which belong beside
	 * {@code partitions/} and must be published with it.
	 */
	public interface Publisher {
		/** @param stagedPartitions the staged {@code partitions/} directory, every partition migrated */
		void publish(Path stagedPartitions) throws IOException;
	}

	private final EModelEvolution evolution;

	/**
	 * @param evolution the model's evolution, built, with its steps registered in the migrator registry, and a
	 *                  resource factory for each version's content type, as the full-DOM path needs
	 */
	public PartitionedMigrationDriver(EModelEvolution evolution) {
		if (evolution == null) {
			throw new IllegalArgumentException("evolution is null");
		}
		this.evolution = evolution;
	}

	/** Migrates the model at {@code base} to the evolution's most recent version. */
	public Report migrate(Path base, Path work, Publisher publisher, Options options)
			throws IOException, ModelEvolutionException {
		return migrate(base, evolution.getMostRecentEModelVersion(), work, publisher, options);
	}

	/**
	 * Migrates the model at {@code base} to the version whose root package has the namespace
	 * {@code targetNsURI}.
	 */
	public Report migrate(Path base, String targetNsURI, Path work, Publisher publisher, Options options)
			throws IOException, ModelEvolutionException {
		EModel target = findEModel(targetNsURI);
		if (target == null) {
			throw new ModelEvolutionException("No version in the evolution has the namespace " + targetNsURI);
		}
		return migrate(base, target, work, publisher, options);
	}

	/**
	 * Migrates the model at {@code base} to {@code target}, staging in {@code work}, then publishes with
	 * {@code publisher} and deletes {@code work}. On failure {@code work} is kept, for a run with
	 * {@link Options#resume} or for {@link #abort}, and the model at {@code base} is unchanged.
	 *
	 * @param base      the model's base directory, which holds {@code partitions/}
	 * @param target    the version to migrate to
	 * @param work      a directory for staged partitions, created if absent; on the same file system as
	 *                  {@code base} for {@link #directorySwap}
	 * @param publisher how to make the migrated model visible
	 * @param options   the run's options
	 * @throws MigrationCancelledException if {@link Options#monitor} was cancelled
	 * @throws ModelEvolutionException     if the chain cannot run out-of-core, a step fails, or the migrated model
	 *                                     fails verification
	 * @throws IOException                 if a file cannot be read or written, or a partition cannot be loaded
	 */
	public Report migrate(Path base, EModel target, Path work, Publisher publisher, Options options)
			throws IOException, ModelEvolutionException {
		long start = System.nanoTime();
		if (options.measurePeakHeap) {
			HeapUsage.resetPeak();
		}
		Report report = new Report();
		report.dryRun = options.dryRun;
		report.targetVersion = String.valueOf(target.getVersionId());
		DirectorySwap.Recovery recovery = DirectorySwap.recover(base);
		if (recovery != DirectorySwap.Recovery.NONE) {
			logger.warn("Recovered an interrupted publish in {}: {}", base, recovery);
		}
		List<Path> partitions = listPartitions(base);
		report.partitions = partitions.size();
		EModel source = detectVersion(partitions);
		report.sourceVersion = String.valueOf(source.getVersionId());
		List<CopierMigrator> chain = chain(source, target);
		List<List<CopierMigrator>> passes = planPasses(chain, options.undeclaredSteps);
		for (CopierMigrator step : chain) {
			if (!Locality.isDeclared(step)) {
				String warning = "The step " + version(step.getSourceEModelPackageURI()) + " -> "
						+ version(step.getTargetEModelPackageURI()) + " (" + step.getClass().getName()
						+ ") declares no @MigrationLocality and runs as " + options.undeclaredSteps
						+ ", as Options.undeclaredSteps says";
				logger.warn(warning);
				report.warnings.add(warning);
			}
		}
		if (passes.isEmpty()) {
			logger.info("{} is already at {}: nothing to migrate", base, report.targetVersion);
			deleteRecursively(work);
			return finish(report, start, options);
		}
		Path input = base;
		for (int p = 0; p < passes.size(); p++) {
			List<CopierMigrator> pass = passes.get(p);
			report.passes.add(describe(pass, options.undeclaredSteps));
			logger.info("Pass {} of {}: {}", p + 1, passes.size(), report.passes.get(p));
			Path passDir = work.resolve("pass-" + p);
			runPass(p, pass, input, passDir, report, options);
			input = passDir;
		}
		if (options.verify) {
			PartitionVerifier verifier = options.verifier != null ? options.verifier : newVerifier();
			PartitionVerifier.Result result = verifier.check(input, work.resolve("verify-spill"));
			report.verification = result;
			if (result.problemCount > 0) {
				throw new ModelEvolutionException("The migrated model failed verification, so nothing was published: "
						+ result.problemCount + " problems, among them " + result.problems + ". The staged model is in "
						+ input);
			}
		}
		checkCancelled(options, report);
		if (options.dryRun) {
			deleteRecursively(work);
			return finish(report, start, options);
		}
		if (movesObjects(passes, options)) {
			stageSidecars(input);
		}
		publisher.publish(input.resolve(PARTITIONS));
		report.published = true;
		logger.info("Published {} partitions of {} at {}", report.partitions, base, report.targetVersion);
		deleteRecursively(work);
		return finish(report, start, options);
	}

	private static Report finish(Report report, long start, Options options) {
		if (options.measurePeakHeap) {
			report.peakHeapBytes = HeapUsage.peakUsedBytes();
		}
		report.millis = (System.nanoTime() - start) / 1_000_000;
		return report;
	}

	/** Discards a failed run's staged work. */
	public static void abort(Path work) throws IOException {
		deleteRecursively(work);
	}

	/**
	 * Finishes or undoes a {@link #directorySwap} that a dead process interrupted; see {@link DirectorySwap#recover}.
	 * {@link #migrate} calls it first.
	 */
	public static DirectorySwap.Recovery recover(Path base) throws IOException {
		return DirectorySwap.recover(base);
	}

	/**
	 * Groups a chain of steps into passes, refusing L3 and undeclared steps: an L1 step starts a new pass, because
	 * it reads other partitions at its own source version, which only a finished pass leaves them at; an L0 step
	 * joins the current pass; an L2 step, which moves objects between partitions, is a pass of its own, as its moves
	 * are applied once every partition is copied, and must be a {@link MovePlanner}.
	 *
	 * @throws ModelEvolutionException naming the first step the out-of-core path cannot run
	 */
	public static List<List<CopierMigrator>> planPasses(List<CopierMigrator> chain) throws ModelEvolutionException {
		return planPasses(chain, null);
	}

	/**
	 * As {@link #planPasses(List)}, running each step that declares no {@link MigrationLocality} at
	 * {@code undeclaredSteps} (L0 or L1), or refusing it if that is {@code null}.
	 *
	 * @throws IllegalArgumentException if {@code undeclaredSteps} is L2 or L3: a step that moves objects must say so
	 * @since 1.2.0
	 */
	public static List<List<CopierMigrator>> planPasses(List<CopierMigrator> chain, Locality undeclaredSteps)
			throws ModelEvolutionException {
		checkUndeclaredSteps(undeclaredSteps);
		List<List<CopierMigrator>> passes = new ArrayList<List<CopierMigrator>>();
		List<CopierMigrator> current = null;
		for (CopierMigrator step : chain) {
			Locality locality = locality(step, undeclaredSteps);
			if (locality == Locality.L3) {
				throw inStep(new ModelEvolutionException("The step " + step.getSourceEModelPackageURI() + " -> "
						+ step.getTargetEModelPackageURI() + " (" + step.getClass().getName() + ") is " + locality
						+ (Locality.isDeclared(step) ? "" : ", since it declares no @MigrationLocality")
						+ ", and the out-of-core path runs only L0, L1 and L2 steps. Migrate this model full-DOM, or,"
						+ " if the step only reads and writes the partition it is given, declare it"
						+ " @MigrationLocality(Locality.L0)"
						+ (Locality.isDeclared(step) ? ""
								: " (or run steps that declare nothing as L0 or L1: Options.undeclaredSteps,"
										+ " --undeclared-steps)")), step);
			}
			if (locality == Locality.L2) {
				if (!(step instanceof MovePlanner)) {
					throw inStep(new ModelEvolutionException("The step " + step.getSourceEModelPackageURI() + " -> "
							+ step.getTargetEModelPackageURI() + " (" + step.getClass().getName() + ") is L2, but"
							+ " does not say which objects it moves: implement MovePlanner, so the out-of-core path"
							+ " can move them between partitions, or migrate this model full-DOM"), step);
				}
				passes.add(new ArrayList<CopierMigrator>(Collections.singletonList(step)));
				current = null; // the next step starts a pass of its own
				continue;
			}
			if (current == null || locality == Locality.L1) {
				current = new ArrayList<CopierMigrator>();
				passes.add(current);
			}
			current.add(step);
		}
		return passes;
	}

	/** The locality {@code step} runs at: its declared one, or else {@code undeclaredSteps}, or else L3. */
	static Locality locality(CopierMigrator step, Locality undeclaredSteps) {
		return Locality.isDeclared(step) || undeclaredSteps == null ? Locality.of(step) : undeclaredSteps;
	}

	private static void checkUndeclaredSteps(Locality undeclaredSteps) {
		if (undeclaredSteps == Locality.L2 || undeclaredSteps == Locality.L3) {
			throw new IllegalArgumentException("Steps that declare no locality can run as L0 or L1, not "
					+ undeclaredSteps + ": a step that moves objects between partitions must declare it, and say"
					+ " which it moves (MovePlanner)");
		}
	}

	/**
	 * The steps from {@code source} to {@code target}, in order, from the migrator registry, each with its next
	 * version set. Empty if {@code source} is {@code target}.
	 *
	 * @throws ModelEvolutionException if a step is missing, is not a {@link CopierMigrator}, or {@code target} is
	 *                                 older than {@code source}
	 */
	public List<CopierMigrator> chain(EModel source, EModel target) throws ModelEvolutionException {
		VersionIdentifier targetVersion = target.getVersionId();
		if (source.getVersionId().isGreaterThan(targetVersion)) {
			throw new ModelEvolutionException("The model is at " + source.getVersionId() + ", newer than "
					+ targetVersion + "; the out-of-core path does not downgrade");
		}
		List<CopierMigrator> steps = new ArrayList<CopierMigrator>();
		EModel current = source;
		while (current != target) {
			String nsURI = current.getRootEPackage().getNsURI();
			IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(nsURI);
			if (migrator == null) {
				throw new ModelEvolutionException("No migrator is registered from " + current.getVersionId() + " ("
						+ nsURI + ") towards " + targetVersion);
			}
			if (!(migrator instanceof CopierMigrator)) {
				throw new ModelEvolutionException("The step from " + current.getVersionId() + " ("
						+ migrator.getClass().getName() + ") is not a CopierMigrator; the out-of-core path runs"
						+ " CopierMigrator steps only").inStep(String.valueOf(current.getVersionId()),
								migrator.getTargetEModelPackageURI(), migrator.getClass().getName());
			}
			EModel next = findEModel(migrator.getTargetEModelPackageURI());
			if (next == null) {
				throw new ModelEvolutionException("The step from " + current.getVersionId() + " ("
						+ migrator.getClass().getName() + ") migrates to " + migrator.getTargetEModelPackageURI()
						+ ", which is no version in the evolution").inStep(String.valueOf(current.getVersionId()),
								migrator.getTargetEModelPackageURI(), migrator.getClass().getName());
			}
			if (targetVersion.isGreaterThan(next.getVersionId()) || next == target) {
				migrator.setNextEModel(next);
				steps.add((CopierMigrator) migrator);
				current = next;
			} else {
				throw new ModelEvolutionException("The chain from " + source.getVersionId() + " passes "
						+ targetVersion + " without reaching it: the step from " + current.getVersionId()
						+ " migrates to " + next.getVersionId());
			}
		}
		return steps;
	}

	/**
	 * A resource set that loads any version of the evolution as XMI, keeping the files' IDs, with the hardened
	 * parser options the rest of Cambium loads with.
	 */
	public ResourceSet newResourceSet() {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.put(Resource.Factory.Registry.DEFAULT_EXTENSION, new XMIResourceFactoryImpl());
		for (EModel eModel : evolution.getModels()) {
			for (EPackage ePackage : packages(eModel)) {
				resourceSet.getPackageRegistry().put(ePackage.getNsURI(), ePackage);
			}
		}
		resourceSet.getLoadOptions().put(XMLResource.OPTION_PARSER_FEATURES, SecureXml.parserFeatures());
		return resourceSet;
	}

	/** A verifier of this evolution's models, without joins or local checks. */
	public PartitionVerifier newVerifier() {
		return new PartitionVerifier(this::newResourceSet);
	}

	/** A version's packages, its root package's subpackages among them. */
	private static Collection<EPackage> packages(EModel eModel) {
		Set<EPackage> packages = new LinkedHashSet<EPackage>();
		for (VersionedEPackageDescriptor descriptor : eModel.getDependentEPackages()) {
			addWithSubpackages(descriptor.getEPackage(), packages);
		}
		if (eModel.getRootEPackage() != null) {
			addWithSubpackages(eModel.getRootEPackage().getEPackage(), packages);
		}
		return packages;
	}

	private static void addWithSubpackages(EPackage ePackage, Set<EPackage> packages) {
		if (ePackage != null && packages.add(ePackage)) {
			for (EPackage sub : ePackage.getESubpackages()) {
				addWithSubpackages(sub, packages);
			}
		}
	}

	/** The version whose root package has the namespace {@code nsURI}, or whose content type is {@code nsURI}. */
	EModel findEModel(String nsURI) throws ModelEvolutionException {
		for (EModel eModel : evolution.getModels()) {
			if (eModel.getRootEPackage() != null && nsURI.equals(eModel.getRootEPackage().getNsURI())) {
				return eModel;
			}
		}
		return evolution.findEModel(nsURI);
	}

	private void runPass(int passIndex, List<CopierMigrator> pass, Path input, Path passDir, Report report,
			Options options) throws IOException, ModelEvolutionException {
		Path staged = passDir.resolve(PARTITIONS);
		Path journal = passDir.resolve("journal.txt");
		CopierMigrator first = pass.get(0);
		boolean moves = locality(first, options.undeclaredSteps) == Locality.L2;
		Path movesStarted = passDir.resolve(MOVES_STARTED);
		Path movesDone = passDir.resolve(MOVES_DONE);
		boolean resume = options.resume;
		if (moves && resume && Files.exists(movesDone)) {
			report.partitionsSkippedOnResume += listPartitions(input).size();
			return; // the pass finished, moves and all
		}
		if (moves && resume && Files.exists(movesStarted)) {
			// Its moves were being saved partition by partition: start the pass again from its input.
			logger.warn("Pass {} died while moving objects between partitions; running it again", passIndex + 1);
			resume = false;
		}
		Set<String> done = new HashSet<String>();
		if (resume && Files.exists(journal)) {
			// A partition is done if the journal names it and its staged file is there. A run killed while appending
			// can leave a partial last line; rewriting the journal from the entries that hold drops it.
			for (String name : Files.readAllLines(journal, StandardCharsets.UTF_8)) {
				if (Files.isRegularFile(staged.resolve(name))) {
					done.add(name);
				}
			}
			List<String> entries = new ArrayList<String>(done);
			Collections.sort(entries);
			Files.write(journal, entries, StandardCharsets.UTF_8);
		} else {
			deleteRecursively(passDir);
		}
		Files.createDirectories(staged);
		copySidecars(input, passDir);

		TesseraMoves.Schedule schedule = null;
		if (moves) {
			schedule = planMoves(first, input, passDir.resolve(TesseraMoves.PLAN), resume, report, options);
		}
		NeighbourReader reader = null;
		if (locality(first, options.undeclaredSteps) != Locality.L0) { // L1, or L2, which may read as L1 does
			EModel stepSource = findEModel(first.getSourceEModelPackageURI());
			reader = options.lruReader ? new LruNeighbourReader(newResourceSet(), options.neighbourBudget)
					: new TesseraNeighbourReader(input, packages(stepSource), options.neighbourBudget);
		}

		for (Path partition : listPartitions(input)) {
			String name = partition.getFileName().toString();
			if (done.contains(name)) {
				report.partitionsSkippedOnResume++;
				continue;
			}
			checkCancelled(options, report);
			checkBudget(partition, options, report);
			Path temp = staged.resolve(name + ".tmp");
			Map<String, String> referrers = migratePartition(partition, pass, reader, temp, report, options.valueCarry,
					schedule == null ? null : schedule.moved);
			if (schedule != null) {
				writeReferrers(passDir.resolve(REFERRERS), name, referrers);
			}
			Files.move(temp, staged.resolve(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			Files.write(journal, Collections.singletonList(name), StandardCharsets.UTF_8, StandardOpenOption.CREATE,
					StandardOpenOption.APPEND);
			report.partitionsMigrated++;
			if (options.progress != null) {
				options.progress.staged(passIndex, name, report.partitionsMigrated);
			}
		}
		if (reader != null) {
			report.neighbourReads += reader.getResolves();
			report.neighbourLoads += reader.getLoads();
			report.maxNeighboursResident = Math.max(report.maxNeighboursResident, reader.getMaxResident());
		}
		if (moves) {
			checkCancelled(options, report);
			Files.write(movesStarted, new byte[0]);
			EModel stepTarget = findEModel(first.getTargetEModelPackageURI());
			try {
				report.objectsMoved += TesseraMoves.apply(passDir, packages(stepTarget), schedule,
						readReferrers(passDir.resolve(REFERRERS)), options.neighbourBudget);
			} catch (ModelEvolutionException e) {
				throw inStep(e, first);
			}
			Files.write(movesDone, new byte[0]);
		}
	}

	/** Marks, in an L2 pass's directory, that its moves began, and that they were all saved. */
	private static final String MOVES_STARTED = "moves.started";
	private static final String MOVES_DONE = "moves.done";

	/**
	 * The directory, in an L2 pass's directory, that holds, for each staged partition that links to an object the
	 * pass moves, a file naming the moves it links into, and an object of its that holds such a link.
	 */
	private static final String REFERRERS = "referrers";

	/**
	 * Records that the partition {@code name} links into the moves that are the keys of {@code referrers}, through
	 * the objects of its that are their values, before the partition is journalled: a resumed run reads it.
	 */
	private static void writeReferrers(Path directory, String name, Map<String, String> referrers)
			throws IOException {
		Path file = directory.resolve(name + ".txt");
		if (referrers.isEmpty()) {
			Files.deleteIfExists(file);
			return;
		}
		Files.createDirectories(directory);
		List<String> lines = new ArrayList<String>();
		for (Map.Entry<String, String> entry : referrers.entrySet()) {
			lines.add(entry.getKey() + "\t" + entry.getValue());
		}
		Path temp = directory.resolve(name + ".txt.tmp");
		Files.write(temp, lines, StandardCharsets.UTF_8);
		Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
	}

	/**
	 * What {@link #writeReferrers} recorded: for each move, by the moved object's ID, the staged partitions that link
	 * into what it moves, each with an object of theirs that holds such a link.
	 */
	private static Map<String, Map<String, String>> readReferrers(Path directory) throws IOException {
		Map<String, Map<String, String>> referrers = new HashMap<String, Map<String, String>>();
		if (!Files.isDirectory(directory)) {
			return referrers;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "*.txt")) {
			for (Path file : files) {
				String name = file.getFileName().toString();
				name = name.substring(0, name.length() - ".txt".length());
				for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
					String[] f = line.split("\t", -1);
					if (f.length != 2) {
						throw new IOException("The file " + file + " has a line it cannot read: " + line);
					}
					referrers.computeIfAbsent(f[0], k -> new TreeMap<String, String>()).put(name, f[1]);
				}
			}
		}
		return referrers;
	}

	/**
	 * The links in {@code output}, a staged partition, to objects the pass moves, which {@code moved} gives, by ID,
	 * with the IDs of the moves that take them: for each such move, an object of the partition that links into it.
	 * Tessera's reverse-reference index names only the links that were on disk when Tessera last saved the model; a
	 * link an earlier step of the run made, or an application that bypassed Tessera, is found here, and the moves load
	 * its partition, so Tessera rewrites it.
	 */
	private static Map<String, String> referrersIn(Resource output, Map<String, Set<String>> moved) {
		Map<String, String> referrers = new TreeMap<String, String>();
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(output, false); it.hasNext();) {
			EObject object = it.next();
			for (EReference reference : object.eClass().getEAllReferences()) {
				if (reference.isContainment() || reference.isContainer() || reference.isDerived()
						|| reference.isTransient() || !object.eIsSet(reference)) {
					continue;
				}
				Object value = object.eGet(reference, false);
				Collection<?> values = value instanceof InternalEList ? ((InternalEList<?>) value).basicList()
						: Collections.singletonList(value);
				for (Object each : values) {
					if (!(each instanceof org.eclipse.emf.ecore.InternalEObject)
							|| !((EObject) each).eIsProxy()) {
						continue; // a link within the partition, which the moves load anyway
					}
					URI proxy = ((org.eclipse.emf.ecore.InternalEObject) each).eProxyURI();
					Set<String> moves = proxy == null ? null : moved.get(proxy.fragment());
					if (moves != null) {
						String id = MovePlan.idOf(object);
						for (String move : moves) {
							referrers.putIfAbsent(move, id != null ? id : MovePlan.idOf(output.getContents().get(0)));
						}
					}
				}
			}
		}
		return referrers;
	}

	/**
	 * An L2 pass's plan: each partition of {@code input} loaded alone, at the step's source version, and given to the
	 * step's {@link MovePlanner}, which must not load any other; with the model's roots, and the containments that
	 * hold partitions, which the moves through Tessera need. Kept in {@code planFile}, which a resumed run reads.
	 */
	private TesseraMoves.Schedule planMoves(CopierMigrator step, Path input, Path planFile, boolean resume,
			Report report, Options options) throws IOException, ModelEvolutionException {
		if (resume && Files.exists(planFile)) {
			TesseraMoves.Schedule schedule = TesseraMoves.Schedule.read(planFile);
			report.movesPlanned += schedule.moves.size();
			return schedule;
		}
		TesseraMoves.Schedule schedule = new TesseraMoves.Schedule();
		Map<String, String[]> holders = new HashMap<String, String[]>();
		Map<String, String> rootIds = new TreeMap<String, String>();
		for (Path partition : listPartitions(input)) {
			checkCancelled(options, report);
			String name = partition.getFileName().toString();
			ResourceSet resourceSet = newResourceSet();
			Resource resource;
			try {
				resource = resourceSet.getResource(URI.createFileURI(partition.toAbsolutePath().toString()), true);
			} catch (RuntimeException e) {
				throw new IOException("Could not read the partition " + name + ": " + e.getMessage(), e);
			}
			EObject root = resource.getContents().get(0);
			rootIds.put(name, MovePlan.idOf(root));
			childPartitions(root, name, holders, schedule.fragmenting);
			MovePlan plan;
			try {
				plan = step.planMoves(root);
			} catch (ModelEvolutionException e) {
				throw inStep(e, step);
			} catch (RuntimeException e) {
				throw inStep(new ModelEvolutionException("Planning the moves of the partition " + name + " with "
						+ step.getClass().getName() + ": " + e, e), step);
			}
			if (resourceSet.getResources().size() != 1) {
				throw inStep(new ModelEvolutionException("Planning the moves of the partition " + name + " with "
						+ step.getClass().getName() + " loaded " + resourceSet.getResources().size()
						+ " resources, not only the partition: a MovePlanner reads other partitions' objects as"
						+ " proxies, and must not resolve them"), step);
			}
			if (plan != null) {
				for (MovePlan.Move move : plan.getMoves()) {
					TesseraMoves.Move scheduled = scheduled(move, resource, name, step);
					schedule.moves.add(scheduled);
					// What it moves: itself and what it holds in its partition, which links elsewhere may name.
					schedule.moved(scheduled.objectId, scheduled.objectId);
					for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(move.getObject(), false); it
							.hasNext();) {
						String id = MovePlan.idOf(it.next());
						if (id != null) {
							schedule.moved(id, scheduled.objectId);
						}
					}
				}
			}
			resource.unload();
		}
		for (Map.Entry<String, String> entry : rootIds.entrySet()) {
			if (!holders.containsKey(entry.getKey())) {
				schedule.rootIds.add(entry.getValue());
			}
		}
		for (TesseraMoves.Move move : schedule.moves) {
			String[] holder = holders.get(move.objectFile);
			if (holder != null && move.objectId.equals(rootIds.get(move.objectFile))) {
				schedule.holders.put(move.objectId, holder); // it roots its partition: what holds it
			}
		}
		schedule.sort();
		schedule.write(planFile);
		report.movesPlanned += schedule.moves.size();
		return schedule;
	}

	/** A move the step planned for the partition {@code name}, as file names and IDs. */
	private static TesseraMoves.Move scheduled(MovePlan.Move move, Resource partition, String name,
			CopierMigrator step) throws ModelEvolutionException {
		EObject object = move.getObject();
		String id = MovePlan.idOf(object);
		if (object.eIsProxy() || object.eResource() != partition || id == null) {
			throw inStep(new ModelEvolutionException("Planning the moves of the partition " + name + " with "
					+ step.getClass().getName() + ": it moves the " + object.eClass().getName() + " " + id
					+ (id == null ? ", which has no ID" : ", which is not in the partition")
					+ "; a step plans the moves of the objects in the partition it is given"), step);
		}
		boolean containerOf = move.getNewParent() == null;
		EObject target = containerOf ? move.getAnchor() : move.getNewParent();
		String targetId = MovePlan.idOf(target);
		String targetFile = target.eIsProxy()
				? ((org.eclipse.emf.ecore.InternalEObject) target).eProxyURI().trimFragment().lastSegment()
				: target.eResource() == partition ? name : null;
		if (targetId == null || targetFile == null) {
			throw inStep(new ModelEvolutionException("Planning the moves of the partition " + name + " with "
					+ step.getClass().getName() + ": it moves the " + object.eClass().getName() + " " + id
					+ " under " + (containerOf ? "the container of " : "") + "a " + target.eClass().getName()
					+ " that is neither in the partition nor a link to another, with an ID"), step);
		}
		return new TesseraMoves.Move(name, id, containerOf, targetFile, targetId, move.getTargetFeature());
	}

	/**
	 * Finds the child partitions under {@code root}, of the partition {@code name}, without resolving anything: puts
	 * what holds each in {@code holders}, by the child's file (this partition's file, the holder's ID and the
	 * containment), and adds the containments that hold one to {@code features}, as {@code Class.feature}.
	 */
	private static void childPartitions(EObject root, String name, Map<String, String[]> holders,
			Set<String> features) {
		Deque<EObject> todo = new ArrayDeque<EObject>();
		todo.push(root);
		while (!todo.isEmpty()) {
			EObject object = todo.pop();
			for (EReference reference : object.eClass().getEAllContainments()) {
				if (!object.eIsSet(reference)) {
					continue;
				}
				Object value = object.eGet(reference, false);
				List<EObject> children = value instanceof InternalEList ? ((InternalEList<EObject>) value).basicList()
						: Collections.singletonList((EObject) value);
				for (EObject child : children) {
					if (child.eIsProxy()) {
						features.add(reference.getEContainingClass().getName() + "." + reference.getName());
						holders.put(((org.eclipse.emf.ecore.InternalEObject) child).eProxyURI().trimFragment()
								.lastSegment(), new String[] { name, MovePlan.idOf(object), reference.getName() });
					} else {
						todo.push(child);
					}
				}
			}
		}
	}

	private static void checkCancelled(Options options, Report report) throws MigrationCancelledException {
		if (options.monitor != null && options.monitor.isCanceled()) {
			throw new MigrationCancelledException("Migration cancelled after " + report.partitionsMigrated
					+ " partitions; the staged work is kept for a resumed run");
		}
	}

	private static void checkBudget(Path partition, Options options, Report report)
			throws IOException, ModelEvolutionException {
		long size = Files.size(partition);
		if (size > report.largestPartitionBytes) {
			report.largestPartitionBytes = size;
			report.largestPartition = partition.getFileName().toString();
		}
		ResourceBudget.Decision decision = options.budget.evaluate(size);
		if (!decision.isAllowed()) {
			throw new ModelEvolutionException("The partition " + partition.getFileName() + " is over the budget: "
					+ decision.getMessage());
		}
		if (decision.isWarning()) {
			String warning = "The partition " + partition.getFileName() + ": " + decision.getMessage();
			logger.warn(warning);
			report.warnings.add(warning);
		}
	}

	/** Migrates one partition through the pass's steps and saves it to {@code target}. */
	/**
	 * Migrates one partition through {@code pass} and writes it to {@code target}. With {@code moved}, an L2 pass's
	 * moved objects, returns the links the partition holds to them ({@link #referrersIn}); else nothing.
	 */
	private Map<String, String> migratePartition(Path partition, List<CopierMigrator> pass, NeighbourReader reader,
			Path target, Report report, ValueCarryPolicy valueCarry, Map<String, Set<String>> moved)
			throws IOException, ModelEvolutionException {
		String name = partition.getFileName().toString();
		ResourceSet resourceSet = newResourceSet();
		URI uri = URI.createFileURI(partition.toAbsolutePath().toString());
		Resource input;
		try {
			input = resourceSet.getResource(uri, true);
		} catch (RuntimeException e) {
			throw new IOException("Could not read the partition " + name + ": " + e.getMessage(), e);
		}
		if (input.getContents().size() != 1) {
			throw new IOException("The partition " + name + " holds " + input.getContents().size()
					+ " roots, not one");
		}
		EObject current = input.getContents().get(0);
		if (input instanceof XMLResource && ((XMLResource) input).getID(current) == null) {
			throw new ModelEvolutionException("The root of the partition " + name + ", a " + current.eClass().getName()
					+ ", has no ID; Tessera names partitions, and the links between them, by ID");
		}
		for (CopierMigrator step : pass) {
			boolean first = step == pass.get(0);
			try {
				current = migrateStep(name, step, first, first ? reader : null, current, input, report, valueCarry);
			} catch (ModelEvolutionException e) {
				throw inStep(e, step);
			} catch (RuntimeException | LinkageError e) {
				throw inStep(new ModelEvolutionException("Migrating the partition " + name + " with "
						+ step.getClass().getName() + ": "
						+ (e instanceof IllegalStateException ? e.getMessage() : e.toString()), e), step);
			}
		}
		// Under the partition's own URI, so every href is written relative to it, as in the input.
		Resource output = current.eResource();
		report.idsAssigned += assignMissingIds(output);
		output.setURI(uri);
		Map<Object, Object> saveOptions = new HashMap<Object, Object>();
		saveOptions.put(XMLResource.OPTION_ENCODING, "UTF-8");
		try (OutputStream out = Files.newOutputStream(target)) {
			output.save(out, saveOptions);
		}
		Map<String, String> referrers = moved == null || moved.isEmpty() ? Collections.<String, String>emptyMap()
				: referrersIn(output, moved);
		output.unload();
		return referrers;
	}

	/**
	 * Migrates one partition, {@code bytes} as read from {@code uri}, through {@code chain} in partition scope, as the
	 * driver migrates a partition, each step reading other partitions through {@code readers} (which may give
	 * {@code null} for a step that reads none); for upgrade on load. Returns the migrated partition, written relative
	 * to {@code uri}.
	 */
	byte[] migratePartition(URI uri, byte[] bytes, List<CopierMigrator> chain,
			java.util.function.Function<CopierMigrator, NeighbourReader> readers, ValueCarryPolicy valueCarry)
			throws IOException, ModelEvolutionException {
		String name = uri.lastSegment();
		ResourceSet resourceSet = newResourceSet();
		Resource input = resourceSet.createResource(uri);
		try {
			input.load(new java.io.ByteArrayInputStream(bytes), resourceSet.getLoadOptions());
		} catch (RuntimeException e) {
			throw new IOException("Could not read the partition " + name + ": " + e.getMessage(), e);
		}
		if (input.getContents().size() != 1) {
			throw new IOException("The partition " + name + " holds " + input.getContents().size()
					+ " roots, not one");
		}
		Report report = new Report();
		EObject current = input.getContents().get(0);
		for (CopierMigrator step : chain) {
			try {
				current = migrateStep(name, step, step == chain.get(0), readers.apply(step), current, input, report,
						valueCarry);
			} catch (ModelEvolutionException e) {
				throw inStep(e, step);
			} catch (RuntimeException | LinkageError e) {
				throw inStep(new ModelEvolutionException("Migrating the partition " + name + " with "
						+ step.getClass().getName() + ": "
						+ (e instanceof IllegalStateException ? e.getMessage() : e.toString()), e), step);
			}
		}
		Resource output = current.eResource();
		assignMissingIds(output);
		output.setURI(uri);
		Map<Object, Object> saveOptions = new HashMap<Object, Object>();
		saveOptions.put(XMLResource.OPTION_ENCODING, "UTF-8");
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(bytes.length + bytes.length / 4);
		output.save(out, saveOptions);
		output.unload();
		return out.toByteArray();
	}

	/**
	 * Runs one step on one partition: copies it to the next version and checks what an L0 or L1 step must leave as
	 * it was. {@code first} is the pass's first step, which reads the partition as loaded and may read other
	 * partitions through {@code reader}; the steps after it read the previous step's copy.
	 */
	private EObject migrateStep(String name, CopierMigrator step, boolean first, NeighbourReader reader,
			EObject current, Resource input, Report report, ValueCarryPolicy valueCarry) throws ModelEvolutionException {
		List<String> childPartitionsBefore = childPartitions(current);
		BasicMonitor monitor = new BasicMonitor();
		VersionCopier copier = step.prepare(current, monitor);
		copier.enterPartitionScope(reader);
		EObject migrated = step.upgrade(current, copier, monitor);
		step.finalize(current, migrated, copier, monitor);
		copier.checkValuesCarried(valueCarry, "Migrating the partition " + name + " with " + step.getClass().getName());
		if (!copier.getErrors().isEmpty()) {
			throw new ModelEvolutionException("Migrating the partition " + name + " with "
					+ step.getClass().getName() + ": " + copier.getErrors());
		}
		checkIds(copier, name, step);
		report.objectsCopied += copier.size();
		report.proxiesTranslated += copier.getTranslatedProxyCount();
		if (first) {
			// Copying this partition must load no other (the copier never resolves a proxy).
			ResourceSet resourceSet = input.getResourceSet();
			int resources = resourceSet.getResources().size();
			report.maxResourcesPerPartition = Math.max(report.maxResourcesPerPartition, resources);
			if (resources != 1) {
				throw new ModelEvolutionException("Migrating the partition " + name + " with "
						+ step.getClass().getName() + " loaded " + resources + " resources, not only the partition: "
						+ resourceSet.getResources());
			}
			// The source is no longer needed: later steps read the previous step's copy.
			input.unload();
		}
		checkPartitionStructure(name, step, childPartitionsBefore, migrated);
		return migrated;
	}

	/**
	 * Names {@code step} in {@code e} ({@link ModelEvolutionException#inStep}): the versions it migrates from and to,
	 * and its class. The versions are the evolution's, or, for a step whose next version is not set, its namespaces.
	 */
	static ModelEvolutionException inStep(ModelEvolutionException e, CopierMigrator step) {
		EModel next = step.getNextEModel();
		String to = next != null ? String.valueOf(next.getVersionId()) : step.getTargetEModelPackageURI();
		String from = step.getSourceEModelPackageURI();
		if (next != null && next.eContainer() instanceof EModelEvolution) {
			for (EModel eModel : ((EModelEvolution) next.eContainer()).getModels()) {
				if (eModel.getRootEPackage() != null && from != null
						&& from.equals(eModel.getRootEPackage().getNsURI())) {
					from = String.valueOf(eModel.getVersionId());
					break;
				}
			}
		}
		return e.inStep(from, to, step.getClass().getName());
	}

	/** The annotation, and its key, with which a metamodel marks a containment reference that starts partitions. */
	public static final String PARTITIONING_ANNOTATION = "http://humanfactor.com/emf/partitioning";
	private static final String FRAGMENTS = "fragments";

	/**
	 * The child partitions a partition holds, as their URIs, sorted: each proxy in a containment reference, found
	 * without resolving anything.
	 */
	static List<String> childPartitions(EObject root) {
		List<String> children = new ArrayList<String>();
		Deque<EObject> todo = new ArrayDeque<EObject>();
		todo.push(root);
		while (!todo.isEmpty()) {
			EObject object = todo.pop();
			for (EObject child : containedChildren(object)) {
				if (child.eIsProxy()) {
					children.add(EcoreUtil.getURI(child).toString());
				} else {
					todo.push(child);
				}
			}
		}
		Collections.sort(children);
		return children;
	}

	/** {@code object}'s children in every containment reference, proxies included, without resolving. */
	private static List<EObject> containedChildren(EObject object) {
		List<EObject> children = new ArrayList<EObject>();
		for (EReference reference : object.eClass().getEAllContainments()) {
			if (!object.eIsSet(reference)) {
				continue;
			}
			Object value = object.eGet(reference, false);
			if (value instanceof InternalEList) {
				children.addAll(((InternalEList<EObject>) value).basicList());
			} else if (value instanceof EObject) {
				children.add((EObject) value);
			}
		}
		return children;
	}

	/**
	 * A step that changes which partition an object belongs to is L2, which the out-of-core path does not run; this
	 * catches the ways a step declared L0 or L1 can do so within the one partition it sees:
	 * <ul>
	 * <li>the partition must hold the same child partitions after each step as before: a child partition the step
	 * dropped, or turned into something other than a contained proxy, would be orphaned;</li>
	 * <li>if the target metamodel marks containment references as fragmenting ({@link #PARTITIONING_ANNOTATION}),
	 * every child partition must be held by a marked reference, and no real object by one, since it would need a
	 * partition of its own.</li>
	 * </ul>
	 * An object a step copies into its partition from another is caught by the {@link PartitionVerifier}, as an ID
	 * in two partitions.
	 */
	private static void checkPartitionStructure(String partition, CopierMigrator step, List<String> before,
			EObject migrated) throws ModelEvolutionException {
		String stepName = step.getClass().getName();
		List<String> after = childPartitions(migrated);
		if (!before.equals(after)) {
			List<String> lost = new ArrayList<String>(before);
			for (String uri : after) {
				lost.remove(uri);
			}
			List<String> gained = new ArrayList<String>(after);
			for (String uri : before) {
				gained.remove(uri);
			}
			throw new ModelEvolutionException("Migrating the partition " + partition + " with " + stepName
					+ " changed which partitions it contains: " + (lost.isEmpty() ? "" : "lost " + shown(lost))
					+ (lost.isEmpty() || gained.isEmpty() ? "" : ", ") + (gained.isEmpty() ? "" : "gained " + shown(gained))
					+ ". A step that moves objects between partitions is L2, which the out-of-core path does not run;"
					+ " a child partition dropped from its parent would be orphaned");
		}
		if (!usesPartitioningAnnotation(migrated.eClass().getEPackage())) {
			return;
		}
		Deque<EObject> todo = new ArrayDeque<EObject>();
		todo.push(migrated);
		while (!todo.isEmpty()) {
			EObject object = todo.pop();
			for (EReference reference : object.eClass().getEAllContainments()) {
				if (!object.eIsSet(reference)) {
					continue;
				}
				boolean fragmenting = isFragmenting(reference);
				Object value = object.eGet(reference, false);
				List<EObject> children = value instanceof InternalEList ? ((InternalEList<EObject>) value).basicList()
						: Collections.singletonList((EObject) value);
				for (EObject child : children) {
					if (child.eIsProxy() && !fragmenting) {
						throw new ModelEvolutionException("Migrating the partition " + partition + " with "
								+ stepName + ": " + object.eClass().getName() + "." + reference.getName()
								+ " holds the child partition " + EcoreUtil.getURI(child) + ", but the target version"
								+ " does not mark it as fragmenting (" + PARTITIONING_ANNOTATION + "). Mark it, or, if"
								+ " the step merges partitions, it is L2");
					}
					if (!child.eIsProxy() && fragmenting) {
						throw new ModelEvolutionException("Migrating the partition " + partition + " with "
								+ stepName + ": a " + child.eClass().getName() + " is now held by "
								+ object.eClass().getName() + "." + reference.getName() + ", which the target version"
								+ " marks as fragmenting, so it needs a partition of its own: the step is L2");
					}
					if (!child.eIsProxy()) {
						todo.push(child);
					}
				}
			}
		}
	}

	/** Whether {@code reference} carries {@link #PARTITIONING_ANNOTATION} with {@code fragments=true}. */
	static boolean isFragmenting(EReference reference) {
		EAnnotation annotation = reference.getEAnnotation(PARTITIONING_ANNOTATION);
		return annotation != null && "true".equalsIgnoreCase(annotation.getDetails().get(FRAGMENTS));
	}

	/** Whether any containment in {@code ePackage}, or a package it nests, is marked as fragmenting. */
	private static boolean usesPartitioningAnnotation(EPackage ePackage) {
		EPackage root = ePackage;
		while (root.getESuperPackage() != null) {
			root = root.getESuperPackage();
		}
		Deque<EPackage> packages = new ArrayDeque<EPackage>();
		packages.push(root);
		while (!packages.isEmpty()) {
			EPackage p = packages.pop();
			packages.addAll(p.getESubpackages());
			for (EClassifier classifier : p.getEClassifiers()) {
				if (classifier instanceof EClass) {
					for (EReference reference : ((EClass) classifier).getEReferences()) {
						if (reference.isContainment() && isFragmenting(reference)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static String shown(List<String> uris) {
		List<String> names = new ArrayList<String>();
		for (String uri : uris.subList(0, Math.min(3, uris.size()))) {
			names.add(URI.createURI(uri).trimFragment().lastSegment());
		}
		return uris.size() + " (" + String.join(", ", names) + (uris.size() > 3 ? ", …" : "") + ")";
	}

	/**
	 * Gives each object without an ID, one a step created, a new UUID, as Tessera gives every object one: links
	 * between partitions, and the {@link PartitionVerifier}, name objects by ID. Returns how many it gave.
	 */
	private static int assignMissingIds(Resource resource) {
		if (!(resource instanceof XMLResource)) {
			return 0;
		}
		XMLResource xml = (XMLResource) resource;
		int assigned = 0;
		for (java.util.Iterator<EObject> it = EcoreUtil.getAllProperContents(resource, false); it.hasNext();) {
			EObject object = it.next();
			if (!object.eIsProxy() && xml.getID(object) == null) {
				xml.setID(object, EcoreUtil.generateUUID());
				assigned++;
			}
		}
		return assigned;
	}

	/**
	 * Every object that had an ID before the step has the same ID after it, if the step kept it. Tessera's links
	 * between partitions name objects by ID, so a lost ID would leave links into this partition dangling.
	 */
	private static void checkIds(VersionCopier copier, String partition, CopierMigrator step)
			throws ModelEvolutionException {
		for (Map.Entry<EObject, EObject> entry : copier.entrySet()) {
			EObject source = entry.getKey();
			EObject copy = entry.getValue();
			if (copy == null || source.eIsProxy() || !(source.eResource() instanceof XMLResource)) {
				continue;
			}
			String id = ((XMLResource) source.eResource()).getID(source);
			Resource copyResource = copy.eResource();
			if (id == null || copyResource == null) {
				continue; // no ID to keep, or the step dropped the object
			}
			String copyId = copyResource instanceof XMLResource ? ((XMLResource) copyResource).getID(copy) : null;
			if (!id.equals(copyId)) {
				throw new ModelEvolutionException("Migrating the partition " + partition + " with "
						+ step.getClass().getName() + ": the " + source.eClass().getName() + " with ID " + id
						+ (copyId == null ? " lost its ID" : " has the ID " + copyId + " after it")
						+ ", and links from other partitions name it by that ID");
			}
		}
	}

	/** The single version every partition is at, from its root element's namespace. */
	EModel detectVersion(List<Path> partitions) throws IOException, ModelEvolutionException {
		Map<String, Integer> versions = new TreeMap<String, Integer>();
		for (Path partition : partitions) {
			versions.merge(rootNamespace(partition), 1, Integer::sum);
		}
		if (versions.isEmpty()) {
			throw new ModelEvolutionException("The model has no partitions");
		}
		if (versions.size() != 1) {
			throw new ModelEvolutionException("The partitions are at " + versions.size()
					+ " versions (namespace=partitions: " + versions
					+ "); the out-of-core path migrates a model whose partitions are all at one version");
		}
		String nsURI = versions.keySet().iterator().next();
		EModel eModel = findEModel(nsURI);
		if (eModel == null) {
			throw new ModelEvolutionException("The partitions are at " + nsURI + ", which is no version in the evolution");
		}
		return eModel;
	}

	/** The namespace of a partition's root element: of its first element, or the first inside an XMI wrapper. */
	static String rootNamespace(Path partition) throws IOException {
		try (InputStream in = Files.newInputStream(partition)) {
			return rootNamespace(in, partition.getFileName().toString());
		}
	}

	/** The namespace of the root element in {@code in}, the partition {@code name}, read without loading it. */
	static String rootNamespace(InputStream in, String name) throws IOException {
		XMLInputFactory factory = XMLInputFactory.newFactory();
		factory.setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, Boolean.TRUE);
		factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
		factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
		try {
			XMLStreamReader reader = factory.createXMLStreamReader(in);
			try {
				while (reader.hasNext()) {
					if (reader.next() == XMLStreamConstants.START_ELEMENT) {
						String namespace = reader.getNamespaceURI();
						if (XMIResource.XMI_URI.equals(namespace) && XMIResource.XMI_TAG_NAME.equals(reader.getLocalName())) {
							continue;
						}
						if (namespace == null || namespace.isEmpty()) {
							throw new IOException("The root element of the partition " + name + " has no namespace");
						}
						return namespace;
					}
				}
			} finally {
				reader.close();
			}
		} catch (XMLStreamException e) {
			throw new IOException("Could not read the partition " + name + ": " + e.getMessage(), e);
		}
		throw new IOException("The partition " + name + " has no root element");
	}

	/** The partition files under {@code base}, in name order. */
	public static List<Path> listPartitions(Path base) throws IOException {
		List<Path> partitions = new ArrayList<Path>();
		try (DirectoryStream<Path> files = Files.newDirectoryStream(base.resolve(PARTITIONS), "*.xmi")) {
			for (Path file : files) {
				partitions.add(file);
			}
		}
		Collections.sort(partitions);
		return partitions;
	}

	/**
	 * Tessera's sidecars, the files beside {@code partitions/}: the shards of its catalog and indexes, which name
	 * objects by ID only, so they carry over unchanged. Tessera 1.x stores them as {@code .properties} files; 2.0 as
	 * {@code .sxmi} files with a {@code sidecar-format.properties} marker, and reads a store whose marker it finds but
	 * whose shards are missing as empty.
	 */
	static final String SIDECARS = "*.{properties,sxmi}";

	private static void copySidecars(Path from, Path to) throws IOException {
		if (from.equals(to)) {
			return;
		}
		try (DirectoryStream<Path> files = Files.newDirectoryStream(from, SIDECARS)) {
			for (Path file : files) {
				Files.copy(file, to.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}

	/**
	 * The directory, in the staged {@code partitions/} a {@link Publisher} is given, that holds Tessera's sidecars
	 * when the run moved objects between partitions: the moves changed its catalog and indexes, so they are published
	 * with the partitions, beside {@code partitions/}. Absent when the run moved nothing.
	 *
	 * @since 1.3.0
	 */
	public static final String STAGED_SIDECARS = ".sidecars";

	private static boolean movesObjects(List<List<CopierMigrator>> passes, Options options) {
		for (List<CopierMigrator> pass : passes) {
			if (locality(pass.get(0), options.undeclaredSteps) == Locality.L2) {
				return true;
			}
		}
		return false;
	}

	/** Copies the staged model's sidecars into {@code partitions/.sidecars}, for the publisher. */
	private static void stageSidecars(Path staged) throws IOException {
		Path sidecars = staged.resolve(PARTITIONS).resolve(STAGED_SIDECARS);
		deleteRecursively(sidecars);
		Files.createDirectories(sidecars);
		copySidecars(staged, sidecars);
	}

	private String describe(List<CopierMigrator> pass, Locality undeclaredSteps) throws ModelEvolutionException {
		StringBuilder s = new StringBuilder();
		for (CopierMigrator step : pass) {
			if (s.length() == 0) {
				s.append(version(step.getSourceEModelPackageURI()));
			}
			s.append(" -> ").append(version(step.getTargetEModelPackageURI())).append(" (")
					.append(locality(step, undeclaredSteps)).append(Locality.isDeclared(step) ? "" : ", undeclared")
					.append(')');
		}
		return s.toString();
	}

	private String version(String nsURI) throws ModelEvolutionException {
		EModel eModel = findEModel(nsURI);
		return eModel == null ? nsURI : String.valueOf(eModel.getVersionId());
	}

	/** Swaps the staged {@code partitions/} directory in for the live one; see {@link DirectorySwap}. */
	public static Publisher directorySwap(Path base) {
		return new DirectorySwap(base);
	}

	/**
	 * Stages every partition into a Tessera {@link ManifestCommit} and commits once: the new version becomes visible
	 * with a single compare-and-set of the manifest, or not at all. A commit that loses the compare-and-set to a
	 * concurrent writer publishes nothing and fails the run.
	 */
	public static Publisher manifestCommit(final ManifestCommit commit) {
		return new Publisher() {
			@Override
			public void publish(Path stagedPartitions) throws IOException {
				try {
					for (Path partition : listPartitions(stagedPartitions.getParent())) {
						commit.stage(URI.createFileURI(partition.toAbsolutePath().toString()),
								Files.readAllBytes(partition));
					}
					Path sidecars = stagedPartitions.resolve(STAGED_SIDECARS);
					if (Files.isDirectory(sidecars)) {
						// Named as they are stored, beside partitions/.
						try (DirectoryStream<Path> files = Files.newDirectoryStream(sidecars, SIDECARS)) {
							for (Path file : files) {
								commit.stage(URI.createFileURI(stagedPartitions.getParent()
										.resolve(file.getFileName()).toAbsolutePath().toString()),
										Files.readAllBytes(file));
							}
						}
					}
					commit.commit();
				} catch (IOException | RuntimeException e) {
					commit.abort();
					throw e;
				}
			}
		};
	}

	static void deleteRecursively(Path path) throws IOException {
		if (!Files.exists(path)) {
			return;
		}
		Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
				Files.delete(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult postVisitDirectory(Path dir, IOException e) throws IOException {
				Files.delete(dir);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
