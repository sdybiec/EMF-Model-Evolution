package com.humanfactor.emf.upgrade;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;

/**
 * Upgrades a directory of model instances to a target version through the {@link
 * UpgradingURIConverter} pipeline, with <b>error isolation</b>: each file is upgraded
 * independently, and a file that fails to parse, migrate, or (under a STRICT
 * {@link ValidationPolicy}) validate is recorded in the {@link BatchUpgradeReport} and skipped
 * — it never aborts the run. Files already at the target version pass through unchanged.
 *
 * <p>The caller supplies an {@link UpgradingURIConverter} already configured with the model's
 * upgrader, resource set, and version content-handlers (the same object the interactive
 * pipeline uses), plus the target version's content type.
 */
public class BatchUpgrader {

	private static final Logger logger = LoggerFactory.getLogger(BatchUpgrader.class);

	private final UpgradingURIConverter converter;
	private final String targetContentType;
	private final boolean measurePeakHeap;

	public BatchUpgrader(UpgradingURIConverter converter, String targetContentType) {
		this(converter, targetContentType, false);
	}

	/**
	 * As {@link #BatchUpgrader(UpgradingURIConverter, String)}, optionally recording the run's
	 * approximate <b>peak heap</b> in the {@link BatchUpgradeReport}. It is opt-in because it resets
	 * the JVM-wide peak-usage counters (see {@link HeapUsage}); leave it off for production runs.
	 */
	public BatchUpgrader(UpgradingURIConverter converter, String targetContentType, boolean measurePeakHeap) {
		this.converter = converter;
		this.targetContentType = targetContentType;
		this.measurePeakHeap = measurePeakHeap;
	}

	/** Per-run options for a batch upgrade — all off by default, so the plain overload is unchanged. */
	public static class Options {
		/** Run the upgrade but write nothing (report what would change). */
		public boolean dryRun;
		/** Skip files that already exist in the output directory (continue an interrupted run). */
		public boolean resume;
		/** If non-null, copy each source file here before overwriting it (safe for in-place runs). */
		public File backupDir;
		/** Where to write the machine-readable run manifest; null → {@code outputDir/upgrade-manifest.tsv}. */
		public File manifestFile;
		/** Set false to suppress the manifest. */
		public boolean writeManifest = true;
		/** If non-null, each failed input is copied here with a {@code .error.txt} sidecar (dead-letter sink). */
		public File deadLetterDir;
		/** Stop the run on the first failure instead of isolating it and continuing. */
		public boolean abortOnFailure;
		/** Where to write the machine-readable JSON audit record; null → {@code outputDir/run-audit.json}. */
		public File auditFile;
		/** Set false to suppress the JSON audit record. */
		public boolean writeAudit = true;
		/** Pre-flight size guard: refuse/warn on instances larger than a limit (default: unlimited). */
		public ResourceBudget budget = ResourceBudget.unlimited();
		/**
		 * If non-null, the run stops promptly when this monitor is cancelled — between files, and mid-file
		 * (the monitor is threaded into the upgrade so a long single-instance chain is interrupted too).
		 */
		public org.eclipse.emf.common.util.Monitor monitor;
	}

	/**
	 * Upgrades every {@code *.<extension>} file in {@code inputDir} into {@code outputDir} with default
	 * options (atomic writes, no backup, no dry-run, no resume).
	 */
	public BatchUpgradeReport upgrade(File inputDir, File outputDir, String extension) throws IOException {
		return upgrade(inputDir, outputDir, extension, new Options());
	}

	/**
	 * Upgrades every {@code *.<extension>} file in {@code inputDir} into {@code outputDir}. Each output is
	 * written <b>atomically</b> (to a temp file in the output directory, then moved into place) so a crash
	 * mid-run leaves every file either untouched or fully upgraded — never truncated. With {@link
	 * Options#backupDir} each source is copied there before being overwritten; with {@link Options#resume}
	 * already-present outputs are skipped; with {@link Options#dryRun} nothing is written. A machine-readable
	 * run manifest records each file's outcome.
	 *
	 * @return a report of successes, per-file failures, and skips.
	 * @throws IOException if {@code inputDir} is not a readable directory or {@code outputDir} cannot be
	 *         created (per-file I/O errors are isolated into the report, not thrown).
	 */
	public BatchUpgradeReport upgrade(File inputDir, File outputDir, String extension, Options options)
			throws IOException {
		if (inputDir == null || !inputDir.isDirectory()) {
			throw new IOException("input is not a directory: " + inputDir);
		}
		Options opts = (options != null) ? options : new Options();
		if (!opts.dryRun) {
			Files.createDirectories(outputDir.toPath());
			if (opts.backupDir != null) {
				Files.createDirectories(opts.backupDir.toPath());
			}
			if (opts.deadLetterDir != null) {
				Files.createDirectories(opts.deadLetterDir.toPath());
			}
		}

		BatchUpgradeReport report = new BatchUpgradeReport();
		RunId runId = RunId.create();
		report.stampRun(runId.value(), runId.getEpochMillis());
		String suffix = "." + extension;
		File[] listing = inputDir.listFiles();
		List<File> files = new ArrayList<File>();
		if (listing != null) {
			for (File file : listing) {
				if (file.isFile() && file.getName().endsWith(suffix)) {
					files.add(file);
				}
			}
		}
		Collections.sort(files, new java.util.Comparator<File>() {
			public int compare(File a, File b) {
				return a.getName().compareTo(b.getName());
			}
		});

		logger.info("Batch upgrade [" + runId.value() + "]: " + files.size() + " '" + suffix + "' file(s) in "
				+ inputDir + " -> " + outputDir + (opts.dryRun ? " [DRY RUN]" : ""));
		if (measurePeakHeap) {
			HeapUsage.resetPeak();
		}
		Map<String, String> backupHashes = new java.util.LinkedHashMap<String, String>();
		for (File file : files) {
			if (opts.monitor != null && opts.monitor.isCanceled()) {
				logger.info("Batch upgrade cancelled [" + runId.value() + "] after " + report.total() + " file(s)");
				break;
			}
			if (!upgradeOne(file, outputDir, opts, report, backupHashes)) {
				if (opts.monitor != null && opts.monitor.isCanceled()) {
					logger.info("Batch upgrade cancelled [" + runId.value() + "] during " + file.getName());
				} else {
					logger.warn("Aborting batch upgrade after a failure (abort-on-failure): " + file.getName());
				}
				break;
			}
		}
		if (opts.backupDir != null && !opts.dryRun && !backupHashes.isEmpty()) {
			try {
				BackupManifest.write(opts.backupDir.toPath(), backupHashes);
			} catch (IOException e) {
				logger.warn("Could not write backup manifest to " + opts.backupDir + ": " + e.getMessage());
			}
		}
		if (measurePeakHeap) {
			report.recordPeakHeap(HeapUsage.peakUsedBytes());
		}
		report.markFinished(System.currentTimeMillis());
		if (opts.writeManifest && !opts.dryRun) {
			File manifest = (opts.manifestFile != null) ? opts.manifestFile
					: new File(outputDir, "upgrade-manifest.tsv");
			try {
				Files.write(manifest.toPath(), report.renderManifest().getBytes(java.nio.charset.StandardCharsets.UTF_8));
			} catch (IOException e) {
				logger.warn("Could not write run manifest to " + manifest + ": " + e.getMessage());
			}
		}
		if (opts.writeAudit && !opts.dryRun) {
			File audit = (opts.auditFile != null) ? opts.auditFile : new File(outputDir, "run-audit.json");
			try {
				Files.write(audit.toPath(), report.toJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
			} catch (IOException e) {
				logger.warn("Could not write run audit to " + audit + ": " + e.getMessage());
			}
		}
		logger.info(report.render().trim());
		return report;
	}

	/** @return {@code true} to continue the run, {@code false} to abort (abort-on-failure after a failure). */
	private boolean upgradeOne(File file, File outputDir, Options opts, BatchUpgradeReport report,
			Map<String, String> backupHashes) {
		String name = file.getName();
		File target = new File(outputDir, name);
		if (opts.resume && !opts.dryRun && target.isFile()) {
			report.recordSkipped(name);
			logger.debug("Skipping already-upgraded " + name);
			return true;
		}
		// Pre-flight size guard: a full-DOM migration needs several times the serialized size in heap, so an
		// oversized instance is refused (or warned about) before the load — never dying with an OOM mid-run.
		if (opts.budget != null) {
			ResourceBudget.Decision decision = opts.budget.evaluate(file.length());
			if (decision.isWarning()) {
				logger.warn("Large instance " + name + ": " + decision.getMessage());
			} else if (!decision.isAllowed()) {
				BatchFailure failure = BatchFailure.classify(name,
						new IOException("refused before load: " + decision.getMessage()));
				report.recordFailure(failure);
				logger.warn("Refusing oversized " + name + ": " + decision.getMessage());
				if (opts.deadLetterDir != null && !opts.dryRun) {
					deadLetter(file, opts.deadLetterDir, failure);
				}
				return !opts.abortOnFailure;
			}
		}
		try {
			Map<String, Object> options = new HashMap<String, Object>();
			options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, targetContentType);
			if (opts.monitor != null) {
				options.put(UpgradingURIConverter.OPTION_PROGRESS_MONITOR, opts.monitor);
			}
			URI uri = URI.createFileURI(file.getAbsolutePath());

			long startNanos = System.nanoTime();
			InputStream upgraded = converter.createInputStream(uri, options);
			try {
				if (opts.dryRun) {
					drain(upgraded); // exercise the full upgrade to surface failures, but write nothing
				} else {
					// Back up and VERIFY the copy before overwriting: a source whose backup can't be
					// hash-verified is failed here, so the original is never overwritten without a good backup.
					if (opts.backupDir != null) {
						backupHashes.put(name, backupAndVerify(file, opts.backupDir));
					}
					writeAtomically(upgraded, outputDir, target);
				}
			} finally {
				upgraded.close();
			}
			long millis = (System.nanoTime() - startNanos) / 1_000_000L;
			report.recordSuccess(name, millis);
			logger.debug((opts.dryRun ? "Would upgrade " : "Upgraded ") + name + " in " + millis + " ms");
			return true;
		} catch (Throwable t) {
			// A cancellation (surfaced through the converter as an IOException) is not a file failure — stop the
			// run without recording the file as failed.
			if (opts.monitor != null && opts.monitor.isCanceled()) {
				logger.debug("Upgrade of " + name + " interrupted by cancellation");
				return false;
			}
			// Isolate ANY failure — parse, migration, or STRICT validation — into a structured record.
			BatchFailure failure = BatchFailure.classify(name, t);
			report.recordFailure(failure);
			logger.warn("Batch upgrade FAILED for " + name + " [" + failure.getCategory() + "]: " + failure.getMessage());
			if (opts.deadLetterDir != null && !opts.dryRun) {
				deadLetter(file, opts.deadLetterDir, failure);
			}
			return !opts.abortOnFailure;
		}
	}

	/**
	 * Copies {@code file} into {@code backupDir} and verifies the copy's SHA-256 matches the source, returning
	 * that hash for the backup manifest. Throws if the copy does not match, so the caller does not overwrite an
	 * original without a verified backup.
	 */
	private String backupAndVerify(File file, File backupDir) throws IOException {
		File backup = new File(backupDir, file.getName());
		Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING,
				StandardCopyOption.COPY_ATTRIBUTES);
		String sourceHash = BackupManifest.sha256(file.toPath());
		String backupHash = BackupManifest.sha256(backup.toPath());
		if (!sourceHash.equals(backupHash)) {
			throw new IOException("backup verification failed for " + file.getName()
					+ " (copy does not match source)");
		}
		return sourceHash;
	}

	/** Copies a failed input into the dead-letter directory with a {@code .error.txt} sidecar of its diagnosis. */
	private void deadLetter(File file, File deadLetterDir, BatchFailure failure) {
		try {
			Files.copy(file.toPath(), new File(deadLetterDir, file.getName()).toPath(),
					StandardCopyOption.REPLACE_EXISTING);
			Files.write(new File(deadLetterDir, file.getName() + ".error.txt").toPath(),
					failure.toDetail().getBytes(java.nio.charset.StandardCharsets.UTF_8));
		} catch (IOException e) {
			logger.warn("Could not dead-letter " + file.getName() + ": " + e.getMessage());
		}
	}

	/**
	 * Writes {@code upgraded} to a temp file in {@code outputDir}, then moves it onto {@code target} —
	 * atomically when the platform supports it, so an observer sees {@code target} either as the old file or
	 * the fully-written new one, never a partial write. The temp file is cleaned up on any failure.
	 */
	private void writeAtomically(InputStream upgraded, File outputDir, File target) throws IOException {
		File temp = File.createTempFile(target.getName() + ".", ".tmp", outputDir);
		try {
			Files.copy(upgraded, temp.toPath(), StandardCopyOption.REPLACE_EXISTING);
			try {
				Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (java.nio.file.AtomicMoveNotSupportedException e) {
				// Cross-device or unsupported: fall back to a plain replace (still no partial target, since
				// the fully-written temp is moved in one step).
				Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			if (temp.exists()) {
				try {
					Files.deleteIfExists(temp.toPath());
				} catch (IOException ignored) {
					temp.deleteOnExit();
				}
			}
		}
	}

	private static void drain(InputStream in) throws IOException {
		byte[] buffer = new byte[8192];
		while (in.read(buffer) >= 0) {
			// discard
		}
	}

	public String getTargetContentType() {
		return targetContentType;
	}
}
