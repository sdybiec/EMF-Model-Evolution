package com.humanfactor.emf.emodel.partitioning;

import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EStructuralFeature;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality.Locality;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.BatchUpgradeConfigurer;
import com.humanfactor.emf.upgrade.HeapUsage;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.ResourceBudget;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

/**
 * Migrates a partitioned model from the command line, with {@link PartitionedMigrationDriver}:
 *
 * <pre>
 * java com.humanfactor.emf.emodel.partitioning.PartitionedUpgradeCli \
 *     --configurer com.acme.AcmeBatchUpgradeConfigurer \
 *     --model /data/library [--work /data/library.work] [--target &lt;nsURI&gt;] \
 *     [--resume] [--dry-run] [--no-verify] [--lru-reader] [--neighbour-budget 4] [--undeclared-steps L0|L1] \
 *     [--max-bytes 50m --on-oversize refuse|warn] [--measure-heap]
 * </pre>
 *
 * It takes the evolution from the same {@link BatchUpgradeConfigurer} that {@code BatchUpgradeCli} and the
 * {@code batch-upgrade} goal use: the converter it builds holds the application's
 * {@link EModelEvolutionModelUpgrader}, whose evolution the driver runs, and creating it registers the model's
 * packages and resource factories. The target is the configurer's target content type unless {@code --target}
 * names another version.
 * <p>
 * With {@code --partition <file>}, it first partitions a model that is one XMI file into {@code --model}, with
 * {@link ModelPartitioner}, on the containment references {@code --fragment-on} names ({@code Class.feature},
 * comma-separated) or else those the metamodel marks; {@code --partition-only} stops there.
 * <p>
 * The exit code is 0 on success, 1 if the migration failed (the model is unchanged, and the staged work is kept for
 * {@code --resume}), and 2 for a usage or configuration error. {@link #execute} never calls {@link System#exit},
 * so the {@code partitioned-upgrade} Maven goal can run it in process.
 *
 * @since 1.1.0
 */
public final class PartitionedUpgradeCli {

	public static final int EXIT_OK = 0;
	public static final int EXIT_FAILED = 1;
	public static final int EXIT_USAGE = 2;

	private PartitionedUpgradeCli() {
	}

	/** The parsed command line. */
	static final class Args {
		String configurer;
		Path model;
		Path work;
		String target;
		boolean resume;
		boolean dryRun;
		boolean verify = true;
		boolean lruReader;
		Integer neighbourBudget;
		Locality undeclaredSteps;
		long maxBytes;
		ResourceBudget.Policy onOversize = ResourceBudget.Policy.OFF;
		boolean measureHeap;
		Path partition;
		List<String> fragmentOn = new ArrayList<String>();
		boolean partitionOnly;
	}

	public static void main(String[] args) {
		System.exit(execute(args, System.out));
	}

	/** Runs the command line and returns the exit code, printing to {@code out}; never calls {@link System#exit}. */
	public static int execute(String[] argv, PrintStream out) {
		Args args;
		try {
			args = parse(argv);
		} catch (IllegalArgumentException e) {
			out.println("error: " + e.getMessage());
			out.println();
			printUsage(out);
			return EXIT_USAGE;
		}
		PartitionedMigrationDriver driver;
		BatchUpgradeConfigurer configurer;
		try {
			configurer = (BatchUpgradeConfigurer) Class
					.forName(args.configurer, true, Thread.currentThread().getContextClassLoader())
					.getDeclaredConstructor().newInstance();
			UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
			IModelUpgrader upgrader = converter.getModelUpgrader();
			if (!(upgrader instanceof EModelEvolutionModelUpgrader)) {
				out.println("error: the configurer's converter has a " + upgrader.getClass().getName()
						+ ", not an EModelEvolutionModelUpgrader, so it holds no evolution to run");
				return EXIT_USAGE;
			}
			EModelEvolution evolution = ((EModelEvolutionModelUpgrader) upgrader).getEvolution();
			driver = new PartitionedMigrationDriver(evolution);
		} catch (Exception | LinkageError e) {
			out.println("error: could not load the configurer " + args.configurer + ": " + e);
			return EXIT_USAGE;
		}

		try {
			if (args.partition != null) {
				ModelPartitioner.Result partitioned = ModelPartitioner.partition(args.partition, args.model,
						driver.newResourceSet(), fragmentOn(driver, args));
				out.println("Partitioned " + args.partition + " into " + args.model + ": " + partitioned.partitions
						+ " partitions, " + partitioned.idsAssigned + " IDs assigned");
				if (args.partitionOnly) {
					return EXIT_OK;
				}
			}
			PartitionedMigrationDriver.Options options = new PartitionedMigrationDriver.Options();
			options.resume = args.resume;
			options.dryRun = args.dryRun;
			options.verify = args.verify;
			options.lruReader = args.lruReader;
			options.undeclaredSteps = args.undeclaredSteps;
			if (args.neighbourBudget != null) {
				options.neighbourBudget = args.neighbourBudget.intValue();
			}
			options.budget = ResourceBudget.of(args.onOversize, args.maxBytes);
			options.measurePeakHeap = args.measureHeap;
			options.progress = (pass, partition, migrated) -> {
				if (migrated % 1000 == 0) {
					out.println("  pass " + (pass + 1) + ": " + migrated + " partitions migrated");
				}
			};
			String target = args.target != null ? args.target : configurer.getTargetContentType();
			Path work = args.work != null ? args.work
					: args.model.resolveSibling(args.model.getFileName() + ".work");
			PartitionedMigrationDriver.Report report = driver.migrate(args.model, target, work,
					PartitionedMigrationDriver.directorySwap(args.model), options);
			print(report, out);
			return EXIT_OK;
		} catch (Exception e) {
			out.println("error: " + e.getMessage());
			out.println("The model is unchanged" + (args.dryRun ? "." : "; run again with --resume to continue."));
			return EXIT_FAILED;
		}
	}

	private static void print(PartitionedMigrationDriver.Report report, PrintStream out) {
		if (report.passes.isEmpty()) {
			out.println("The model is already at " + report.targetVersion + ": nothing to migrate.");
			return;
		}
		out.println((report.dryRun ? "Dry run: migrated " : "Migrated ") + report.partitions + " partitions from "
				+ report.sourceVersion + " to " + report.targetVersion + " in " + report.millis + " ms");
		for (int p = 0; p < report.passes.size(); p++) {
			out.println("  pass " + (p + 1) + ": " + report.passes.get(p));
		}
		out.println("  partitions migrated: " + report.partitionsMigrated + ", skipped on resume: "
				+ report.partitionsSkippedOnResume);
		out.println("  largest partition: " + report.largestPartition + " (" + report.largestPartitionBytes
				+ " bytes)");
		if (report.neighbourReads > 0) {
			out.println("  reads into other partitions: " + report.neighbourReads + ", partition loads: "
					+ report.neighbourLoads);
		}
		if (report.verification != null) {
			out.println("  verified: " + report.verification.objects + " objects, "
					+ report.verification.crossPartitionLinks + " links between partitions, no problems");
		}
		for (String warning : report.warnings) {
			out.println("  warning: " + warning);
		}
		if (report.peakHeapBytes >= 0) {
			out.println("  peak heap: " + HeapUsage.formatBytes(report.peakHeapBytes) + " (approximate)");
		}
		out.println(report.dryRun ? "Nothing was published." : "Published.");
	}

	/** The containment references {@code --fragment-on} names, in the version the file to partition is at. */
	private static EReference[] fragmentOn(PartitionedMigrationDriver driver, Args args) throws Exception {
		if (args.fragmentOn.isEmpty()) {
			return new EReference[0];
		}
		String nsURI = PartitionedMigrationDriver.rootNamespace(args.partition);
		ResourceSet resourceSet = driver.newResourceSet();
		EPackage ePackage = resourceSet.getPackageRegistry().getEPackage(nsURI);
		if (ePackage == null) {
			throw new IllegalArgumentException(args.partition + " is at " + nsURI + ", which is no version in the evolution");
		}
		List<EReference> references = new ArrayList<EReference>();
		for (String name : args.fragmentOn) {
			int dot = name.indexOf('.');
			EClassifier eClass = dot < 0 ? null : ePackage.getEClassifier(name.substring(0, dot));
			EStructuralFeature feature = eClass instanceof EClass
					? ((EClass) eClass).getEStructuralFeature(name.substring(dot + 1))
					: null;
			if (!(feature instanceof EReference) || !((EReference) feature).isContainment()) {
				throw new IllegalArgumentException("--fragment-on " + name + " is not a containment reference of "
						+ nsURI + " (Class.feature)");
			}
			references.add((EReference) feature);
		}
		return references.toArray(new EReference[0]);
	}

	static Args parse(String[] argv) {
		Args args = new Args();
		for (int i = 0; i < argv.length; i++) {
			String arg = argv[i];
			switch (arg) {
			case "--configurer":
				args.configurer = value(argv, ++i, arg);
				break;
			case "--model":
				args.model = Paths.get(value(argv, ++i, arg));
				break;
			case "--work":
				args.work = Paths.get(value(argv, ++i, arg));
				break;
			case "--target":
				args.target = value(argv, ++i, arg);
				break;
			case "--resume":
				args.resume = true;
				break;
			case "--dry-run":
				args.dryRun = true;
				break;
			case "--no-verify":
				args.verify = false;
				break;
			case "--lru-reader":
				args.lruReader = true;
				break;
			case "--neighbour-budget":
				try {
					args.neighbourBudget = Integer.valueOf(value(argv, ++i, arg));
				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("--neighbour-budget must be a number");
				}
				break;
			case "--undeclared-steps":
				args.undeclaredSteps = parseUndeclaredSteps(value(argv, ++i, arg));
				break;
			case "--max-bytes":
				args.maxBytes = parseBytes(value(argv, ++i, arg));
				if (args.onOversize == ResourceBudget.Policy.OFF) {
					args.onOversize = ResourceBudget.Policy.REFUSE;
				}
				break;
			case "--on-oversize":
				args.onOversize = ResourceBudget.parsePolicy(value(argv, ++i, arg));
				break;
			case "--measure-heap":
				args.measureHeap = true;
				break;
			case "--partition":
				args.partition = Paths.get(value(argv, ++i, arg));
				break;
			case "--fragment-on":
				for (String name : value(argv, ++i, arg).split(",")) {
					if (!name.trim().isEmpty()) {
						args.fragmentOn.add(name.trim());
					}
				}
				break;
			case "--partition-only":
				args.partitionOnly = true;
				break;
			case "--help":
			case "-h":
				throw new IllegalArgumentException("help requested");
			default:
				throw new IllegalArgumentException("unknown argument: " + arg);
			}
		}
		if (args.configurer == null) {
			throw new IllegalArgumentException("--configurer is required");
		}
		if (args.model == null) {
			throw new IllegalArgumentException("--model is required");
		}
		if (args.partitionOnly && args.partition == null) {
			throw new IllegalArgumentException("--partition-only needs --partition");
		}
		if (!args.fragmentOn.isEmpty() && args.partition == null) {
			throw new IllegalArgumentException("--fragment-on needs --partition");
		}
		return args;
	}

	private static String value(String[] argv, int index, String option) {
		if (index >= argv.length) {
			throw new IllegalArgumentException(option + " requires a value");
		}
		return argv[index];
	}

	/** A byte count with an optional {@code k}, {@code m} or {@code g} (powers of 1024) suffix. */
	static long parseBytes(String value) {
		String text = value.trim().toLowerCase(Locale.ROOT);
		long multiplier = 1;
		if (text.endsWith("k")) {
			multiplier = 1024L;
		} else if (text.endsWith("m")) {
			multiplier = 1024L * 1024L;
		} else if (text.endsWith("g")) {
			multiplier = 1024L * 1024L * 1024L;
		}
		String number = multiplier == 1 ? text : text.substring(0, text.length() - 1);
		try {
			long parsed = Long.parseLong(number.trim());
			if (parsed < 0) {
				throw new IllegalArgumentException("--max-bytes must not be negative: " + value);
			}
			return parsed * multiplier;
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("--max-bytes is not a byte count: " + value + " (e.g. 5000000 or 50m)");
		}
	}

	static Locality parseUndeclaredSteps(String value) {
		if ("L0".equalsIgnoreCase(value)) {
			return Locality.L0;
		}
		if ("L1".equalsIgnoreCase(value)) {
			return Locality.L1;
		}
		throw new IllegalArgumentException("--undeclared-steps must be L0 or L1, not " + value);
	}

	static void printUsage(PrintStream out) {
		out.println("Usage: PartitionedUpgradeCli --configurer <FQN> --model <dir> [options]");
		out.println();
		out.println("  --configurer        a BatchUpgradeConfigurer the application provides (its evolution is run)");
		out.println("  --model             the model's base directory, which holds partitions/");
		out.println("  --work              staging directory (default: <model>.work, beside it)");
		out.println("  --target            the namespace of the version to migrate to (default: the configurer's)");
		out.println("  --resume            keep the partitions a failed run staged");
		out.println("  --dry-run           migrate, stage and verify, but publish nothing");
		out.println("  --no-verify         publish without checking the staged model");
		out.println("  --lru-reader        read other partitions through a plain LRU reader, not Tessera's");
		out.println("  --neighbour-budget  partitions an L1 step may hold resident (default 4)");
		out.println("  --undeclared-steps  L0 or L1: run steps that declare no @MigrationLocality at that locality");
		out.println("                      (default: refuse them)");
		out.println("  --max-bytes         size guard on each partition file (e.g. 50m)");
		out.println("  --on-oversize       refuse (default with --max-bytes) or warn");
		out.println("  --measure-heap      report the run's peak heap");
		out.println("  --partition <file>  first partition this one-file model into --model");
		out.println("  --fragment-on       Class.feature[,...]: the containments to partition on (default: those the");
		out.println("                      metamodel marks with http://humanfactor.com/emf/partitioning)");
		out.println("  --partition-only    partition, and do not migrate");
		out.println();
		out.println("Exit code: 0 done, 1 the migration failed (the model is unchanged), 2 usage or configuration.");
	}
}
