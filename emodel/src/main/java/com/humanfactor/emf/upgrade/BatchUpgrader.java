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

	/**
	 * Upgrades every {@code *.<extension>} file in {@code inputDir} into {@code outputDir}.
	 *
	 * @return a report of successes and per-file failures.
	 * @throws IOException if {@code inputDir} is not a readable directory or {@code outputDir}
	 *         cannot be created (per-file I/O errors are isolated into the report, not thrown).
	 */
	public BatchUpgradeReport upgrade(File inputDir, File outputDir, String extension) throws IOException {
		if (inputDir == null || !inputDir.isDirectory()) {
			throw new IOException("input is not a directory: " + inputDir);
		}
		Files.createDirectories(outputDir.toPath());

		BatchUpgradeReport report = new BatchUpgradeReport();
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

		logger.info("Batch upgrade: " + files.size() + " '" + suffix + "' file(s) in " + inputDir + " -> " + outputDir);
		if (measurePeakHeap) {
			HeapUsage.resetPeak();
		}
		for (File file : files) {
			upgradeOne(file, outputDir, report);
		}
		if (measurePeakHeap) {
			report.recordPeakHeap(HeapUsage.peakUsedBytes());
		}
		logger.info(report.render().trim());
		return report;
	}

	private void upgradeOne(File file, File outputDir, BatchUpgradeReport report) {
		try {
			Map<String, Object> options = new HashMap<String, Object>();
			options.put(UpgradingURIConverter.OPTION_TARGET_MODEL_CONTENT_TYPE, targetContentType);
			URI uri = URI.createFileURI(file.getAbsolutePath());

			long startNanos = System.nanoTime();
			InputStream upgraded = converter.createInputStream(uri, options);
			try {
				Files.copy(upgraded, new File(outputDir, file.getName()).toPath(),
						StandardCopyOption.REPLACE_EXISTING);
			} finally {
				upgraded.close();
			}
			long millis = (System.nanoTime() - startNanos) / 1_000_000L;
			report.recordSuccess(file.getName(), millis);
			logger.debug("Upgraded " + file.getName() + " in " + millis + " ms");
		} catch (Throwable t) {
			// Isolate ANY failure — parse, migration, or STRICT validation — and continue.
			report.recordFailure(file.getName(), rootCauseMessage(t));
			logger.warn("Batch upgrade FAILED for " + file.getName() + ": " + t);
		}
	}

	/** The deepest cause's message, so the report shows the real reason not a wrapper. */
	private static String rootCauseMessage(Throwable t) {
		Throwable cause = t;
		while (cause.getCause() != null && cause.getCause() != cause) {
			cause = cause.getCause();
		}
		String message = cause.getMessage();
		return cause.getClass().getSimpleName() + (message != null ? ": " + message : "");
	}

	public String getTargetContentType() {
		return targetContentType;
	}
}
