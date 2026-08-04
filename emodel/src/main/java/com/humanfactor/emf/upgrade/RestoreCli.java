package com.humanfactor.emf.upgrade;

import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Restores the exact pre-upgrade bytes of instances from a {@link BatchUpgrader} {@code --backup} directory —
 * the recovery half of PR-1's atomic writes. It reads the backup's {@link BackupManifest}, restores each
 * backed-up file into the target directory (atomically), and <b>verifies</b> the restored bytes' SHA-256
 * against the recorded hash, so a restore provably reproduces the original content.
 *
 * <pre>
 *   java com.humanfactor.emf.upgrade.RestoreCli --backup ./backups --output ./instances
 * </pre>
 *
 * <p>Exit code is {@code 0} when every file restored and verified, {@code 1} if any file failed, {@code 2} on
 * a usage/configuration error (e.g. no manifest in the backup directory).
 */
public class RestoreCli {

	private static final Logger logger = LoggerFactory.getLogger(RestoreCli.class);

	public static final int EXIT_OK = 0;
	public static final int EXIT_FAILURES = 1;
	public static final int EXIT_USAGE = 2;

	public static class Args {
		public File backupDir;
		public File outputDir;
	}

	public static class Result {
		public final int restored;
		public final List<String> failures;
		public final int exitCode;

		Result(int restored, List<String> failures, int exitCode) {
			this.restored = restored;
			this.failures = failures;
			this.exitCode = exitCode;
		}
	}

	public static void main(String[] args) {
		System.exit(execute(args, System.out, System.err));
	}

	public static int execute(String[] argv, PrintStream out) {
		return execute(argv, out, out);
	}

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

	public static Result run(Args args, PrintStream out) {
		return run(args, out, out);
	}

	public static Result run(Args args, PrintStream out, PrintStream err) {
		Map<String, String> hashes;
		try {
			hashes = BackupManifest.read(args.backupDir.toPath());
		} catch (IOException e) {
			err.println("error: no readable backup manifest in " + args.backupDir + " (" + e.getMessage() + ")");
			return new Result(0, new ArrayList<String>(), EXIT_USAGE);
		}

		List<String> failures = new ArrayList<String>();
		int restored = 0;
		try {
			Files.createDirectories(args.outputDir.toPath());
		} catch (IOException e) {
			err.println("error: cannot create output directory " + args.outputDir + ": " + e.getMessage());
			return new Result(0, failures, EXIT_USAGE);
		}

		for (Map.Entry<String, String> entry : hashes.entrySet()) {
			String name = entry.getKey();
			String expected = entry.getValue();
			File backupFile = new File(args.backupDir, name);
			if (!backupFile.isFile()) {
				failures.add(name + ": missing backup file");
				continue;
			}
			try {
				File target = new File(args.outputDir, name);
				restoreAtomically(backupFile, args.outputDir, target);
				String actual = BackupManifest.sha256(target.toPath());
				if (!expected.equals(actual)) {
					failures.add(name + ": restored bytes do not match the recorded hash");
				} else {
					restored++;
				}
			} catch (IOException e) {
				failures.add(name + ": " + e.getMessage());
				logger.warn("Restore failed for " + name, e);
			}
		}

		out.println("Restore: " + restored + "/" + hashes.size() + " restored and verified, " + failures.size()
				+ " failed");
		for (String failure : failures) {
			out.println("  FAILED " + failure);
		}
		return new Result(restored, failures, failures.isEmpty() ? EXIT_OK : EXIT_FAILURES);
	}

	private static void restoreAtomically(File backupFile, File outputDir, File target) throws IOException {
		File temp = File.createTempFile(target.getName() + ".", ".tmp", outputDir);
		try {
			Files.copy(backupFile.toPath(), temp.toPath(), StandardCopyOption.REPLACE_EXISTING);
			try {
				Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp.toPath());
		}
	}

	public static Args parse(String[] argv) {
		Args args = new Args();
		for (int i = 0; i < argv.length; i++) {
			String arg = argv[i];
			if ("--backup".equals(arg)) {
				args.backupDir = new File(requireValue(argv, ++i, "--backup"));
			} else if ("--output".equals(arg)) {
				args.outputDir = new File(requireValue(argv, ++i, "--output"));
			} else if ("--help".equals(arg) || "-h".equals(arg)) {
				throw new IllegalArgumentException("help requested");
			} else {
				throw new IllegalArgumentException("unknown argument: " + arg);
			}
		}
		if (args.backupDir == null) {
			throw new IllegalArgumentException("--backup is required");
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

	static void printUsage(PrintStream out) {
		out.println("usage: RestoreCli --backup <dir> --output <dir>");
		out.println("  --backup  a directory produced by `batch-upgrade --backup` (with its backup-manifest.tsv)");
		out.println("  --output  where to restore the original instances (verified against the manifest)");
	}
}
