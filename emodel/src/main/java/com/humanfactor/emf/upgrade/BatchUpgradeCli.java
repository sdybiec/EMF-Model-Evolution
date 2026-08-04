package com.humanfactor.emf.upgrade;

import java.io.File;
import java.io.PrintStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A thin command-line entry point that wires an application's evolution to {@link BatchUpgrader}.
 *
 * <p>The pipeline itself — the {@link UpgradingURIConverter} with the app's upgrader, resource set,
 * and version content-handlers — is application-specific, so the CLI does not try to build it.
 * Instead it loads a {@link BatchUpgradeConfigurer} (supplied by the app, by fully-qualified class
 * name) that hands back a fully-wired converter and the target content type, then runs the batch:
 *
 * <pre>
 *   java com.humanfactor.emf.upgrade.BatchUpgradeCli \
 *       --configurer com.acme.AcmeBatchUpgradeConfigurer \
 *       --input  ./instances-old \
 *       --output ./instances-new \
 *       [--ext library] [--strict]
 * </pre>
 *
 * <p>{@code --ext} defaults to the configurer's {@link BatchUpgradeConfigurer#getFileExtension()}.
 * {@code --strict} selects {@link ValidationPolicy#STRICT} so an invalid migration becomes an
 * isolated per-file failure. The exit code is {@code 0} when every matched file upgraded, {@code 1}
 * if any failed (so it composes into a build/script), and {@code 2} on a usage/configuration error.
 *
 * <p>{@link #main(String[])} is a thin shell over {@link #run(Args, PrintStream)}, which is
 * package-visible-friendly and returns a {@link Result} (report + exit code) so it can be driven
 * from a test without spawning a process or trapping {@link System#exit}.
 */
public class BatchUpgradeCli {

	private static final Logger logger = LoggerFactory.getLogger(BatchUpgradeCli.class);

	public static final int EXIT_OK = 0;
	public static final int EXIT_FAILURES = 1;
	public static final int EXIT_USAGE = 2;

	/** Parsed invocation arguments. */
	public static class Args {
		public String configurerClassName;
		public File inputDir;
		public File outputDir;
		public String extension; // null -> use the configurer's default
		public boolean strict;
		public boolean dryRun;
		public boolean resume;
		public File backupDir; // null -> no backup
		public File deadLetterDir; // null -> no dead-letter sink
		public boolean abortOnFailure;
		public File auditFile; // null -> outputDir/run-audit.json
		public boolean noAudit;
		public long maxBytes; // 0 -> no size guard
		public ResourceBudget.Policy onOversize = ResourceBudget.Policy.REFUSE; // used only when maxBytes > 0
	}

	/** The outcome of a run: the batch report (null on a usage/config error) and the process exit code. */
	public static class Result {
		public final BatchUpgradeReport report;
		public final int exitCode;

		Result(BatchUpgradeReport report, int exitCode) {
			this.report = report;
			this.exitCode = exitCode;
		}
	}

	public static void main(String[] args) {
		System.exit(execute(args, System.out, System.err));
	}

	/** As {@link #execute(String[], PrintStream, PrintStream)} with a single stream for both output and
	 *  errors (in-process callers that capture one stream, e.g. tests). */
	public static int execute(String[] argv, PrintStream out) {
		return execute(argv, out, out);
	}

	/**
	 * Parses {@code argv}, runs the batch upgrade, and returns the process exit code — <b>without</b>
	 * calling {@link System#exit}. This is the embeddable entry point: {@link #main(String[])} is a
	 * shell that adds {@code System.exit}, and an in-process caller (e.g. a Maven mojo loading this
	 * class from the project's runtime classpath) invokes this directly so it does not kill the host
	 * JVM. Never throws for an expected error; the reason is printed to {@code out} and reflected in
	 * the returned code ({@link #EXIT_OK}, {@link #EXIT_FAILURES}, or {@link #EXIT_USAGE}).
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

	/**
	 * Loads the configurer, builds the converter, and runs the batch upgrade, printing the report.
	 * Never throws for an expected error (bad configurer, unreadable directory, per-file failures) —
	 * those are reported and reflected in {@link Result#exitCode}.
	 */
	/** As {@link #run(Args, PrintStream, PrintStream)} with a single stream for both the report and errors. */
	public static Result run(Args args, PrintStream out) {
		return run(args, out, out);
	}

	public static Result run(Args args, PrintStream out, PrintStream err) {
		BatchUpgradeConfigurer configurer;
		try {
			configurer = loadConfigurer(args.configurerClassName);
		} catch (Exception e) {
			err.println("error: could not load configurer '" + args.configurerClassName + "': "
					+ rootCauseMessage(e));
			logger.error("Could not load configurer '" + args.configurerClassName + "'", e);
			return new Result(null, EXIT_USAGE);
		}

		ValidationPolicy policy = args.strict ? ValidationPolicy.STRICT : ValidationPolicy.WARN;
		String extension = (args.extension != null) ? args.extension : configurer.getFileExtension();

		try {
			UpgradingURIConverter converter = configurer.createConverter(policy);
			BatchUpgrader upgrader = new BatchUpgrader(converter, configurer.getTargetContentType());
			BatchUpgrader.Options opts = new BatchUpgrader.Options();
			opts.dryRun = args.dryRun;
			opts.resume = args.resume;
			opts.backupDir = args.backupDir;
			opts.deadLetterDir = args.deadLetterDir;
			opts.abortOnFailure = args.abortOnFailure;
			opts.auditFile = args.auditFile;
			opts.writeAudit = !args.noAudit;
			opts.budget = ResourceBudget.of(args.onOversize, args.maxBytes);
			BatchUpgradeReport report = upgrader.upgrade(args.inputDir, args.outputDir, extension, opts);
			out.println(report.render().trim());
			if (args.dryRun) {
				out.println("(dry run — nothing was written)");
			}
			return new Result(report, report.hasFailures() ? EXIT_FAILURES : EXIT_OK);
		} catch (Exception e) {
			// A whole-run failure (e.g. input is not a directory) — distinct from an isolated
			// per-file failure, which BatchUpgrader records rather than throwing.
			err.println("error: batch upgrade did not run: " + rootCauseMessage(e));
			logger.error("Batch upgrade did not run", e);
			return new Result(null, EXIT_USAGE);
		}
	}

	static BatchUpgradeConfigurer loadConfigurer(String className) throws Exception {
		Class<?> type = Class.forName(className);
		if (!BatchUpgradeConfigurer.class.isAssignableFrom(type)) {
			throw new IllegalArgumentException(
					className + " does not implement " + BatchUpgradeConfigurer.class.getName());
		}
		return (BatchUpgradeConfigurer) type.getDeclaredConstructor().newInstance();
	}

	public static Args parse(String[] argv) {
		Args args = new Args();
		for (int i = 0; i < argv.length; i++) {
			String arg = argv[i];
			if ("--configurer".equals(arg)) {
				args.configurerClassName = requireValue(argv, ++i, "--configurer");
			} else if ("--input".equals(arg)) {
				args.inputDir = new File(requireValue(argv, ++i, "--input"));
			} else if ("--output".equals(arg)) {
				args.outputDir = new File(requireValue(argv, ++i, "--output"));
			} else if ("--ext".equals(arg)) {
				args.extension = requireValue(argv, ++i, "--ext");
			} else if ("--strict".equals(arg)) {
				args.strict = true;
			} else if ("--dry-run".equals(arg)) {
				args.dryRun = true;
			} else if ("--resume".equals(arg)) {
				args.resume = true;
			} else if ("--backup".equals(arg)) {
				args.backupDir = new File(requireValue(argv, ++i, "--backup"));
			} else if ("--dead-letter".equals(arg)) {
				args.deadLetterDir = new File(requireValue(argv, ++i, "--dead-letter"));
			} else if ("--abort-on-failure".equals(arg)) {
				args.abortOnFailure = true;
			} else if ("--audit".equals(arg)) {
				args.auditFile = new File(requireValue(argv, ++i, "--audit"));
			} else if ("--no-audit".equals(arg)) {
				args.noAudit = true;
			} else if ("--max-bytes".equals(arg)) {
				args.maxBytes = parseBytes(requireValue(argv, ++i, "--max-bytes"));
			} else if ("--on-oversize".equals(arg)) {
				args.onOversize = ResourceBudget.parsePolicy(requireValue(argv, ++i, "--on-oversize"));
			} else if ("--help".equals(arg) || "-h".equals(arg)) {
				throw new IllegalArgumentException("help requested");
			} else {
				throw new IllegalArgumentException("unknown argument: " + arg);
			}
		}
		if (args.configurerClassName == null) {
			throw new IllegalArgumentException("--configurer is required");
		}
		if (args.inputDir == null) {
			throw new IllegalArgumentException("--input is required");
		}
		if (args.outputDir == null) {
			throw new IllegalArgumentException("--output is required");
		}
		return args;
	}

	private static String requireValue(String[] argv, int index, String option) {
		if (index >= argv.length) {
			throw new IllegalArgumentException(option + " requires a value");
		}
		return argv[index];
	}

	/** Parses a byte count with an optional {@code k}/{@code m}/{@code g} (power-of-1024) suffix, e.g. {@code 50m}. */
	static long parseBytes(String value) {
		String text = value.trim().toLowerCase(java.util.Locale.ROOT);
		long multiplier = 1;
		if (text.endsWith("k")) {
			multiplier = 1024L;
		} else if (text.endsWith("m")) {
			multiplier = 1024L * 1024L;
		} else if (text.endsWith("g")) {
			multiplier = 1024L * 1024L * 1024L;
		}
		String number = (multiplier == 1) ? text : text.substring(0, text.length() - 1);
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

	static void printUsage(PrintStream out) {
		out.println("Usage: BatchUpgradeCli --configurer <FQN> --input <dir> --output <dir> [--ext <ext>]");
		out.println("                       [--strict] [--dry-run] [--resume] [--backup <dir>]");
		out.println("                       [--dead-letter <dir>] [--abort-on-failure]");
		out.println();
		out.println("  --configurer  fully-qualified name of a BatchUpgradeConfigurer the app provides");
		out.println("  --input       directory of instances to upgrade");
		out.println("  --output      directory to write upgraded instances into (created if absent)");
		out.println("  --ext         file extension to match (default: the configurer's)");
		out.println("  --strict      fail (isolate) a file whose migrated model does not validate");
		out.println("  --dry-run     run the upgrade but write nothing (report what would change)");
		out.println("  --resume      skip files already present in the output directory");
		out.println("  --backup      verified backup: copy each source here (hash-recorded) before overwriting;");
		out.println("                restore the originals later with RestoreCli --backup <dir> --output <dir>");
		out.println("  --dead-letter copy each failed input here with a .error.txt diagnosis (dead-letter sink)");
		out.println("  --abort-on-failure  stop on the first failure instead of isolating it and continuing");
		out.println("  --audit       write the JSON audit record here (default: <output>/run-audit.json)");
		out.println("  --no-audit    do not write the JSON audit record");
		out.println("  --max-bytes   pre-flight size guard: cap instance size (e.g. 5000000 or 50m); default: no cap");
		out.println("  --on-oversize what to do over --max-bytes: refuse (default) or warn");
		out.println();
		out.println("Every run has a correlation id (printed in the report). Outputs are written atomically; a run");
		out.println("manifest (upgrade-manifest.tsv) and a machine-readable audit (run-audit.json) record each outcome.");
	}

	private static String rootCauseMessage(Throwable t) {
		Throwable cause = t;
		while (cause.getCause() != null && cause.getCause() != cause) {
			cause = cause.getCause();
		}
		String message = cause.getMessage();
		return cause.getClass().getSimpleName() + (message != null ? ": " + message : "");
	}
}
