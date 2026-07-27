package com.humanfactor.emf.tools;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Resolves the corpus and copier/migrator directories for a project that may be the living module of an
 * Option B <b>living/legacy/migration</b> split ({@code docs/EModel-Living-Legacy-Split-Design.md}).
 *
 * <p>On a split, the frozen versions live in the <i>legacy</i> project and the copiers/migrators in the
 * <i>migration</i> project, so the read tooling (the Lineage view and the builder's checks), which runs on
 * the living project, must look at those sibling roots rather than the living project's own folders. The
 * living project's settings record the sibling directories <b>relative to the living project's root</b>
 * ({@link EModelSettings#LEGACY_MODEL_DIRECTORY}, {@link EModelSettings#MIGRATION_OUTPUT_DIRECTORY} — e.g.
 * {@code ../legacy/src/main/resources/model}), so both are directly resolvable from here. When those
 * settings are absent (a single-project model), this falls back to detecting the corpus/output on this
 * project via {@link ProjectLayout}.
 *
 * <p>Note: the living <i>tip</i> is a version-free Ecore at the living project's corpus root and is not a
 * versioned directory, so it is not enumerated by {@link ModelDiscovery#findVersions}; the split redirect
 * surfaces the frozen lineage (the versioned history) from the legacy project. JDK-only.
 */
public final class SplitLayout {

	private SplitLayout() {
	}

	/** Whether {@code settings} describe an Option B split (a legacy or migration directory is recorded). */
	public static boolean isSplit(EModelSettings settings) {
		return notBlank(settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY))
				|| notBlank(settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY));
	}

	/**
	 * Whether the split a project's settings describe is still <b>present on disk</b> — the recorded legacy
	 * or migration directory (relative to {@code projectRoot}) resolves to an existing directory. This
	 * distinguishes a live split from <em>stale</em> settings left behind after the generated legacy/migration
	 * modules were deleted: a preserve-original split records those directories in the untouched original, so
	 * a settings-only {@link #isSplit(EModelSettings)} would keep reporting "already split" forever and block
	 * re-splitting even once the modules are gone. Callers gating a re-split should use this.
	 */
	public static boolean isSplitPresent(Path projectRoot, EModelSettings settings) {
		return existingDir(projectRoot, settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY))
				|| existingDir(projectRoot, settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY));
	}

	private static boolean existingDir(Path projectRoot, String relative) {
		if (projectRoot == null || !notBlank(relative)) {
			return false;
		}
		try {
			return Files.isDirectory(projectRoot.resolve(relative.trim()).normalize());
		} catch (RuntimeException invalidPath) {
			return false;
		}
	}

	/**
	 * The corpus (model) directory to scan for versions: the legacy project's corpus on a split (resolved
	 * from the living project's root), else this project's persisted/detected model directory.
	 */
	public static Path corpusDirectory(Path projectRoot, EModelSettings settings, String host, String modelName) {
		String legacy = settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY);
		if (notBlank(legacy)) {
			return projectRoot.resolve(legacy.trim()).normalize();
		}
		return projectRoot.resolve(ProjectLayout.detectModelDirectory(projectRoot, host, modelName,
				settings.get(EModelSettings.MODEL_DIRECTORY)));
	}

	/**
	 * The Java source root holding the copier/migrator/runtime code: the migration project's output on a
	 * split (resolved from the living project's root), else this project's persisted/detected output directory.
	 */
	public static Path copierDirectory(Path projectRoot, EModelSettings settings, String basePackage) {
		String migration = settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY);
		if (notBlank(migration)) {
			return projectRoot.resolve(migration.trim()).normalize();
		}
		return projectRoot.resolve(ProjectLayout.detectOutputDirectory(projectRoot, basePackage,
				settings.get(EModelSettings.OUTPUT_DIRECTORY)));
	}

	private static boolean notBlank(String s) {
		return s != null && !s.trim().isEmpty();
	}
}
