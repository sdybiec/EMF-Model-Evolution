package com.humanfactor.emf.upgrade;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;

/**
 * A thin command-line entry point that upgrades a <b>single</b> instance to the tip and prints a
 * per-instance report: the {@link MigrationMetrics} (versions traversed, object count, per-step timing)
 * and the post-migration validation summary. The directory sibling is {@link BatchUpgradeCli}; both load
 * an application-supplied {@link BatchUpgradeConfigurer} by fully-qualified class name so they never hard-code
 * a model's pipeline.
 *
 * <pre>
 *   java com.humanfactor.emf.upgrade.SingleUpgradeCli \
 *       --configurer com.acme.AcmeBatchUpgradeConfigurer \
 *       --input  ./old-instance.acme \
 *       [--output ./new-instance.acme] [--strict]
 * </pre>
 *
 * <p>A live {@link BasicMonitor.Printing} progress monitor is wired to the output stream, so a long chained
 * upgrade reports progress as it runs. Without {@code --output} the upgraded bytes are counted and discarded
 * (a dry run). Exit code is {@code 0} on success, {@code 1} if strict validation fails, {@code 2} on a
 * usage/configuration error — so it composes into a script.
 */
public class SingleUpgradeCli {

	private static final Logger logger = LoggerFactory.getLogger(SingleUpgradeCli.class);

	public static final int EXIT_OK = 0;
	public static final int EXIT_FAILURES = 1;
	public static final int EXIT_USAGE = 2;

	/** Parsed invocation arguments. */
	public static class Args {
		public String configurerClassName;
		public File inputFile;
		public File outputFile; // null -> dry run (count and discard)
		public boolean strict;
		public File metricsFile; // null -> no machine-readable metrics export
		public long maxBytes; // 0 -> no size guard
		public ResourceBudget.Policy onOversize = ResourceBudget.Policy.REFUSE; // used only when maxBytes > 0
		public boolean measureHeap; // report approximate peak heap for the run
	}

	/** The outcome of a run: the per-instance metrics + validation diagnostic (may be null) and the exit code. */
	public static class Result {
		public final MigrationMetrics metrics;
		public final Diagnostic diagnostic;
		public final int exitCode;

		Result(MigrationMetrics metrics, Diagnostic diagnostic, int exitCode) {
			this.metrics = metrics;
			this.diagnostic = diagnostic;
			this.exitCode = exitCode;
		}
	}

	public static void main(String[] args) {
		System.exit(execute(args, System.out, System.err));
	}

	/** As {@link #execute(String[], PrintStream, PrintStream)} with one stream for both output and errors. */
	public static int execute(String[] argv, PrintStream out) {
		return execute(argv, out, out);
	}

	/**
	 * Parses {@code argv}, runs the single upgrade, and returns the exit code <b>without</b> calling
	 * {@link System#exit} — the embeddable entry point. Never throws for an expected error.
	 */
	public static int execute(String[] argv, PrintStream out, PrintStream err) {
		Args parsed;
		try {
			parsed = parse(argv);
		} catch (IllegalArgumentException e) {
			err.println("error: " + e.getMessage());
			err.println();
			printUsage(err);
			return EXIT_USAGE;
		}
		return run(parsed, out, err).exitCode;
	}

	/** As {@link #run(Args, PrintStream, PrintStream)} with one stream for both the report and errors. */
	public static Result run(Args args, PrintStream out) {
		return run(args, out, out);
	}

	public static Result run(Args args, PrintStream out, PrintStream err) {
		BatchUpgradeConfigurer configurer;
		try {
			configurer = BatchUpgradeCli.loadConfigurer(args.configurerClassName);
		} catch (Exception e) {
			err.println("error: could not load configurer '" + args.configurerClassName + "': "
					+ rootCauseMessage(e));
			logger.error("Could not load configurer '" + args.configurerClassName + "'", e);
			return new Result(null, null, EXIT_USAGE);
		}

		if (!args.inputFile.isFile()) {
			err.println("error: --input is not a readable file: " + args.inputFile);
			return new Result(null, null, EXIT_USAGE);
		}

		// Pre-flight size guard: a full-DOM migration needs several times the serialized size in heap.
		ResourceBudget budget = ResourceBudget.of(args.onOversize, args.maxBytes);
		ResourceBudget.Decision decision = budget.evaluate(args.inputFile.length());
		if (decision.isWarning()) {
			out.println("warning: " + decision.getMessage());
		} else if (!decision.isAllowed()) {
			err.println("error: refusing to load — " + decision.getMessage());
			return new Result(null, null, EXIT_FAILURES);
		}

		if (args.measureHeap) {
			HeapUsage.resetPeak();
		}
		ValidationPolicy policy = args.strict ? ValidationPolicy.STRICT : ValidationPolicy.WARN;
		try {
			UpgradingURIConverter converter = configurer.createConverter(policy);
			Map<String, Object> options = new HashMap<String, Object>();
			options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, configurer.getTargetContentType());
			options.put(UpgradingURIConverter.OPTION_PROGRESS_MONITOR, new BasicMonitor.Printing(out));

			URI sourceURI = URI.createFileURI(args.inputFile.getAbsolutePath());
			InputStream upgraded = converter.createInputStream(sourceURI, options);
			long bytes = writeOrCount(upgraded, args.outputFile);

			MigrationMetrics metrics = null;
			Diagnostic diagnostic = null;
			if (converter.getModelUpgrader() instanceof EModelEvolutionModelUpgrader) {
				EModelEvolutionModelUpgrader upgrader = (EModelEvolutionModelUpgrader) converter.getModelUpgrader();
				metrics = upgrader.getLastRunMetrics();
				if (upgrader.getMigrationValidator() != null) {
					diagnostic = upgrader.getMigrationValidator().getLastDiagnostic();
				}
			}

			printReport(out, args, bytes, metrics, diagnostic);
			if (args.measureHeap) {
				out.println("Peak heap: " + HeapUsage.formatBytes(HeapUsage.peakUsedBytes()) + " (approximate; JVM-wide)");
			}
			if (args.metricsFile != null && metrics != null) {
				writeMetrics(args.metricsFile, metrics, out, err);
			}

			int severity = diagnostic == null ? Diagnostic.OK : diagnostic.getSeverity();
			int exit = (args.strict && severity >= Diagnostic.ERROR) ? EXIT_FAILURES : EXIT_OK;
			return new Result(metrics, diagnostic, exit);
		} catch (Exception e) {
			err.println("error: upgrade did not run: " + rootCauseMessage(e));
			logger.error("Single upgrade did not run", e);
			return new Result(null, null, EXIT_USAGE);
		}
	}

	/** Writes the run's machine-readable metrics — CSV if the target ends {@code .csv}, else JSON. */
	private static void writeMetrics(File target, MigrationMetrics metrics, PrintStream out, PrintStream err) {
		boolean csv = target.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".csv");
		String content = csv ? MetricsExporter.toCsv(metrics) : MetricsExporter.toJson(metrics);
		try {
			if (target.getParentFile() != null) {
				target.getParentFile().mkdirs();
			}
			Files.write(target.toPath(), content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
			out.println("Metrics: " + target + " (" + (csv ? "CSV" : "JSON") + ")");
		} catch (java.io.IOException e) {
			err.println("warning: could not write metrics to " + target + ": " + e.getMessage());
		}
	}

	/** Copies the upgraded stream to {@code output} (or counts and discards it for a dry run); returns bytes. */
	private static long writeOrCount(InputStream in, File output) throws java.io.IOException {
		try (InputStream stream = in) {
			if (output != null) {
				if (output.getParentFile() != null) {
					output.getParentFile().mkdirs();
				}
				try (OutputStream fileOut = Files.newOutputStream(output.toPath())) {
					return copy(stream, fileOut);
				}
			}
			return copy(stream, null);
		}
	}

	private static long copy(InputStream in, OutputStream out) throws java.io.IOException {
		byte[] buffer = new byte[8192];
		long total = 0;
		int read;
		while ((read = in.read(buffer)) >= 0) {
			if (out != null) {
				out.write(buffer, 0, read);
			}
			total += read;
		}
		return total;
	}

	private static void printReport(PrintStream out, Args args, long bytes, MigrationMetrics metrics,
			Diagnostic diagnostic) {
		out.println();
		out.println("Upgraded: " + args.inputFile.getName());
		if (metrics != null) {
			out.println(metrics.render().trim());
		} else {
			out.println("(already at the target version — no migration was needed)");
		}
		out.println("Output: " + (args.outputFile != null ? args.outputFile + " (" + bytes + " bytes)" : "(dry run, "
				+ bytes + " bytes)"));
		out.println("Validation: " + describeValidation(diagnostic));
	}

	private static String describeValidation(Diagnostic diagnostic) {
		if (diagnostic == null) {
			return "not run";
		}
		int errors = 0;
		int warnings = 0;
		for (Diagnostic child : diagnostic.getChildren()) {
			if (child.getSeverity() >= Diagnostic.ERROR) {
				errors++;
			} else if (child.getSeverity() == Diagnostic.WARNING) {
				warnings++;
			}
		}
		if (diagnostic.getSeverity() < Diagnostic.WARNING) {
			return "clean";
		}
		return (diagnostic.getSeverity() >= Diagnostic.ERROR ? "ERRORS" : "warnings") + " (" + errors + " error(s), "
				+ warnings + " warning(s))";
	}

	public static Args parse(String[] argv) {
		Args args = new Args();
		for (int i = 0; i < argv.length; i++) {
			String arg = argv[i];
			if ("--configurer".equals(arg)) {
				args.configurerClassName = requireValue(argv, ++i, "--configurer");
			} else if ("--input".equals(arg)) {
				args.inputFile = new File(requireValue(argv, ++i, "--input"));
			} else if ("--output".equals(arg)) {
				args.outputFile = new File(requireValue(argv, ++i, "--output"));
			} else if ("--strict".equals(arg)) {
				args.strict = true;
			} else if ("--metrics".equals(arg)) {
				args.metricsFile = new File(requireValue(argv, ++i, "--metrics"));
			} else if ("--max-bytes".equals(arg)) {
				args.maxBytes = BatchUpgradeCli.parseBytes(requireValue(argv, ++i, "--max-bytes"));
			} else if ("--on-oversize".equals(arg)) {
				args.onOversize = ResourceBudget.parsePolicy(requireValue(argv, ++i, "--on-oversize"));
			} else if ("--measure-heap".equals(arg)) {
				args.measureHeap = true;
			} else if ("--help".equals(arg) || "-h".equals(arg)) {
				throw new IllegalArgumentException("help requested");
			} else {
				throw new IllegalArgumentException("unknown argument: " + arg);
			}
		}
		if (args.configurerClassName == null) {
			throw new IllegalArgumentException("--configurer is required");
		}
		if (args.inputFile == null) {
			throw new IllegalArgumentException("--input is required");
		}
		return args;
	}

	private static String requireValue(String[] argv, int index, String option) {
		if (index >= argv.length) {
			throw new IllegalArgumentException(option + " requires a value");
		}
		return argv[index];
	}

	static void printUsage(PrintStream out) {
		out.println("usage: SingleUpgradeCli --configurer <fqcn> --input <file> [--output <file>] [--strict]");
		out.println("  --configurer  fully-qualified BatchUpgradeConfigurer class name");
		out.println("  --input       the instance file to upgrade");
		out.println("  --output      write the upgraded instance here (omit for a dry run)");
		out.println("  --strict      fail (exit 1) if post-migration validation reports an error");
		out.println("  --metrics     write machine-readable per-step metrics here (.csv for CSV, else JSON)");
		out.println("  --max-bytes   pre-flight size guard: cap the instance size (e.g. 5000000 or 50m)");
		out.println("  --on-oversize what to do over --max-bytes: refuse (default) or warn");
		out.println("  --measure-heap  report approximate peak heap for the run (size a limit from a representative run)");
	}

	private static String rootCauseMessage(Throwable t) {
		Throwable cause = t;
		while (cause.getCause() != null && cause.getCause() != cause) {
			cause = cause.getCause();
		}
		return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
	}
}
