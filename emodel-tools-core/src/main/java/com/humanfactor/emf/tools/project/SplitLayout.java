package com.humanfactor.emf.tools.project;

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
	public static Path corpusDirectory(Path projectRoot, EModelSettings settings, String host) {
		String legacy = settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY);
		if (notBlank(legacy)) {
			return projectRoot.resolve(legacy.trim()).normalize();
		}
		// Detect off the corpus SEGMENT (the nsURI packageId), not the model name — they differ for a
		// brown-field adopt (e.g. segment {@code extlibrary} vs model {@code EXTLibrary}), and the versioned
		// Ecores live under <host>/<segment>/, so keying off the model name would miss the corpus.
		return projectRoot.resolve(ProjectLayout.detectModelDirectory(projectRoot, host, corpusSegment(settings),
				settings.get(EModelSettings.MODEL_DIRECTORY)));
	}

	/**
	 * The corpus directory segment (the framework's nsURI packageId) the versioned Ecores live under —
	 * {@code <modelDir>/<host>/<segment>/<version>/}. It is the recorded {@link EModelSettings#NS_URI_SEGMENT}
	 * (set by a brown-field adopt whose nsURI segment is not the model name — e.g. {@code extlibrary} vs {@code
	 * EXTLibrary}), else the model name (green-field, where the two coincide). The one home for this rule so the
	 * read engines and the UI resolve the same corpus.
	 */
	public static String corpusSegment(EModelSettings settings) {
		String segment = settings.get(EModelSettings.NS_URI_SEGMENT);
		return notBlank(segment) ? segment : settings.get(EModelSettings.MODEL_NAME);
	}

	/**
	 * The model-file base name (the {@code <base>.ecore}/{@code <base>.evolution} stem): the recorded {@link
	 * EModelSettings#MODEL_FILE_BASE_NAME}, else the model name lower-cased. The one home for the default that
	 * was copied across every surface.
	 */
	public static String modelFileBaseName(EModelSettings settings) {
		String base = settings.get(EModelSettings.MODEL_FILE_BASE_NAME);
		if (notBlank(base)) {
			return base;
		}
		String model = settings.get(EModelSettings.MODEL_NAME);
		return model == null ? null : model.toLowerCase();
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

	// ===================== generated-code package + FQN derivation =====================
	// One home for the package/FQN rules so the generator and every consumer (Write Evolution, Batch Upgrade,
	// Open Copier/Migrator) address generated code identically — the source of a recurring class of "wrong
	// location" bugs when these were spelled out independently.

	/**
	 * Whether the project is a <b>native</b> Eclipse PDE plug-in (Java under {@code src}, no {@code pom.xml}),
	 * as opposed to a Maven/Tycho module (Java under {@code src/main/java}). Keys off the persisted {@link
	 * EModelSettings#OUTPUT_DIRECTORY} the scaffold records.
	 */
	public static boolean isNativePde(EModelSettings settings) {
		return "src".equals(settings.get(EModelSettings.OUTPUT_DIRECTORY));
	}

	/**
	 * The Java base package the migration project's scaffold code (copiers, migrators, evolution builder) lives
	 * under: the persisted {@link EModelSettings#MIGRATION_BASE_PACKAGE} for a native-PDE split (where packages
	 * track each bundle's name), else the shared {@link EModelSettings#BASE_PACKAGE}.
	 */
	public static String migrationBasePackage(EModelSettings settings) {
		String migration = settings.get(EModelSettings.MIGRATION_BASE_PACKAGE);
		return notBlank(migration) ? migration : settings.get(EModelSettings.BASE_PACKAGE);
	}

	/** The generated {@code <migrationBase>.builder.<Model>EvolutionBuilder} the runtime facade imports. */
	public static String evolutionBuilderFqn(EModelSettings settings) {
		return migrationBasePackage(settings) + ".builder." + settings.get(EModelSettings.MODEL_NAME)
				+ "EvolutionBuilder";
	}

	/**
	 * The package the generated runtime adapter (facade + configurer) sits under: the dedicated runtime
	 * project's own name ({@code livingProjectName}) for a native-PDE split — where the facade lives in its own
	 * {@code <livingBsn>.runtime} bundle — else the shared {@link EModelSettings#BASE_PACKAGE} (Maven/Tycho
	 * split, whose runtime module shares the base package, and single projects). {@code livingProjectName} is
	 * the model project's Eclipse name (its Bundle-SymbolicName for PDE).
	 */
	public static String runtimeFacadeBasePackage(EModelSettings settings, String livingProjectName) {
		boolean migrationModule = notBlank(settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY));
		return (migrationModule && isNativePde(settings)) ? livingProjectName
				: settings.get(EModelSettings.BASE_PACKAGE);
	}

	/** The generated {@code <facadeBase>.runtime.<Model>Upgrade} facade FQN (empty if the base is unknown). */
	public static String runtimeFacadeFqn(EModelSettings settings, String livingProjectName) {
		String base = runtimeFacadeBasePackage(settings, livingProjectName);
		return notBlank(base) ? base + ".runtime." + settings.get(EModelSettings.MODEL_NAME) + "Upgrade" : "";
	}

	/** The generated {@code <facadeBase>.runtime.<Model>BatchUpgradeConfigurer} FQN (empty if base unknown). */
	public static String batchUpgradeConfigurerFqn(EModelSettings settings, String livingProjectName) {
		String base = runtimeFacadeBasePackage(settings, livingProjectName);
		return notBlank(base) ? base + ".runtime." + settings.get(EModelSettings.MODEL_NAME) + "BatchUpgradeConfigurer"
				: "";
	}

	private static boolean notBlank(String s) {
		return s != null && !s.trim().isEmpty();
	}
}
