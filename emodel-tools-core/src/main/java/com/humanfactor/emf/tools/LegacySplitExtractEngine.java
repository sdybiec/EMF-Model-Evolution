package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Extracts an existing single-project (live-model) EModel project into the Option B
 * <b>living/legacy/migration</b> three-module reactor — the "move the legacy versions and their
 * generated code into another project" operation from {@code docs/EModel-Living-Legacy-Split-Design.md}.
 *
 * <p>It classifies every artifact of the source project and copies it into the right module of a fresh
 * target reactor:
 * <ul>
 * <li><b>living</b> ({@code model/}) — the version-free tip {@code .ecore} (+ its genmodel) at the corpus
 * root, and the living generated package ({@code <basePackage>.<model>}, no version digits);</li>
 * <li><b>legacy</b> ({@code legacy/}) — the frozen {@code <host>/<Segment>/<version>/} corpus subtree, the
 * version-stamped generated packages ({@code <basePackage>.<seg><digits>}), and the {@code plugin.xml}
 * that declares those versions;</li>
 * <li><b>migration</b> ({@code migration/}) — the copier ({@code .upgrade}), migrator ({@code .migrator})
 * and runtime ({@code .runtime}) packages, with the evolution builder ({@code .builder}) regenerated so
 * its {@code getProjectNames()} lists both the living and legacy projects.</li>
 * </ul>
 *
 * <p><b>Non-destructive:</b> the source project is only read; the reactor is written under a separate
 * {@code targetRoot}, so the developer reviews it and then replaces the old project. The poms, settings and
 * IDE files are produced by {@link ProjectScaffold}'s split renderers, so an extracted reactor and a
 * freshly-scaffolded one are identical in shape. JDK-only; no Maven or Eclipse dependency.
 *
 * <p><b>Scope:</b> the live-model layout (a version-free tip Ecore at the corpus root) is required; a
 * versioned-corpus project (no distinct living tip) is refused with guidance. {@code plugin.xml} is copied
 * whole into the legacy module (it declares the now-legacy versions); wiring the living module's terminal
 * {@code emodel_evolution} is left to the first subsequent {@code freeze-and-bump}.
 */
public final class LegacySplitExtractEngine {

	/** The generated sub-packages that hold migration logic (relative to {@code basePackage}). */
	private static final List<String> MIGRATION_PACKAGES = Arrays.asList("upgrade", "migrator", "builder", "runtime");

	private LegacySplitExtractEngine() {
	}

	/** What the extraction produced — the files written and how the generated packages were classified. */
	public static final class Result {
		private final List<Path> written;
		private final List<String> livingPackages;
		private final List<String> legacyPackages;
		private final List<String> migrationPackages;

		Result(List<Path> written, List<String> livingPackages, List<String> legacyPackages,
				List<String> migrationPackages) {
			this.written = written;
			this.livingPackages = livingPackages;
			this.legacyPackages = legacyPackages;
			this.migrationPackages = migrationPackages;
		}

		/** Every file written under {@code targetRoot}, in write order. */
		public List<Path> getWritten() {
			return written;
		}

		/** Generated packages kept with the living tip ({@code model/}) — the living package + any hand-written. */
		public List<String> getLivingPackages() {
			return livingPackages;
		}

		/** Version-stamped generated packages moved to {@code legacy/}. */
		public List<String> getLegacyPackages() {
			return legacyPackages;
		}

		/** Migration-logic packages moved to {@code migration/} ({@code upgrade}/{@code migrator}/…). */
		public List<String> getMigrationPackages() {
			return migrationPackages;
		}
	}

	/**
	 * Extracts {@code sourceRoot} into a fresh Option B reactor under {@code targetRoot}. {@code spec}
	 * supplies the coordinates (groupId/artifactId/basePackage/modelName/host/modelFileBaseName) — the same
	 * spec used to scaffold; the caller builds it from the source project's pom + settings.
	 *
	 * @throws IllegalStateException if {@code sourceRoot} is not a live-model layout (no version-free tip).
	 */
	public static Result extract(Path sourceRoot, EModelProjectSpec spec, Path targetRoot) throws IOException {
		spec.setSplit(true); // drive the split naming (-model/-legacy/-migration) and the split renderers
		String host = spec.getHost();
		String modelName = spec.getModelName();
		String basePackage = spec.getBasePackage();
		String pkgPath = basePackage.replace('.', '/');

		String modelDir = ProjectLayout.detectModelDirectory(sourceRoot, host, modelName, null);
		String outputDir = ProjectLayout.detectOutputDirectory(sourceRoot, basePackage, null);
		Path srcModelDir = sourceRoot.resolve(modelDir);
		Path tip = srcModelDir.resolve(spec.getModelFileBaseName() + ".ecore");
		if (!Files.isRegularFile(tip)) {
			throw new IllegalStateException("extract requires the live-model layout: no version-free tip Ecore at "
					+ tip + ". A versioned-corpus project has no distinct living tip to separate from its legacy "
					+ "versions.");
		}
		Path srcPkgDir = sourceRoot.resolve(outputDir).resolve(pkgPath);

		Path modelRoot = targetRoot.resolve("model");
		Path legacyRoot = targetRoot.resolve("legacy");
		Path migrationRoot = targetRoot.resolve("migration");

		List<Path> written = new ArrayList<Path>();
		List<String> livingPkgs = new ArrayList<String>();
		List<String> legacyPkgs = new ArrayList<String>();
		List<String> migrationPkgs = new ArrayList<String>();

		// 1. Corpus. The version-free tip files (Ecore + genmodel) go to the living module; the frozen
		//    <host>/... subtree (every versioned snapshot + its genmodel) goes to the legacy module.
		try (Stream<Path> entries = Files.list(srcModelDir)) {
			for (Path entry : (Iterable<Path>) entries::iterator) {
				if (Files.isRegularFile(entry)) {
					copyFile(entry, modelRoot.resolve(modelDir).resolve(entry.getFileName().toString()), written);
				}
			}
		}
		copyTree(srcModelDir.resolve(host), legacyRoot.resolve(modelDir).resolve(host), written);

		// 2. plugin.xml declares the now-legacy versions/packages, so it ships from the legacy module.
		String resourceDir = ProjectLayout.resolveResourceDirectory(modelDir);
		Path srcPluginXml = resolveResource(sourceRoot, resourceDir, "plugin.xml");
		if (Files.isRegularFile(srcPluginXml)) {
			copyFile(srcPluginXml, resolveResource(legacyRoot, resourceDir, "plugin.xml"), written);
		}

		// 3. Generated code: classify each package directly under basePackage and copy it to its module.
		if (Files.isDirectory(srcPkgDir)) {
			try (Stream<Path> entries = Files.list(srcPkgDir)) {
				for (Path pkg : (Iterable<Path>) entries::iterator) {
					String name = pkg.getFileName().toString();
					if (Files.isDirectory(pkg)) {
						Path destRoot;
						if (MIGRATION_PACKAGES.contains(name)) {
							destRoot = migrationRoot;
							migrationPkgs.add(name);
						} else if (isVersionStamped(name)) {
							destRoot = legacyRoot;
							legacyPkgs.add(name);
						} else {
							destRoot = modelRoot; // the living package (and any hand-written package) stays with the tip
							livingPkgs.add(name);
						}
						copyTree(pkg, destRoot.resolve(outputDir).resolve(pkgPath).resolve(name), written);
					} else if (Files.isRegularFile(pkg)) {
						copyFile(pkg, modelRoot.resolve(outputDir).resolve(pkgPath).resolve(name), written);
					}
				}
			}
		}

		// 4. Regenerate the evolution builder in the migration module, naming BOTH the living and legacy
		//    projects so the runtime scan aggregates the packages across both bundles.
		List<String> versions = ModelDiscovery.findVersions(srcModelDir, host, modelName);
		String initialVersion = versions.isEmpty() ? spec.getInitialVersion() : versions.get(0);
		Path builderFile = migrationRoot.resolve(outputDir).resolve((basePackage + ".builder").replace('.', '/'))
				.resolve(AdoptionScaffold.evolutionBuilderClassName(modelName) + ".java");
		writeString(builderFile, AdoptionScaffold.renderEvolutionBuilder(modelName, basePackage,
				spec.nsUriVersionPrefix(), spec.getModelFileBaseName(), initialVersion,
				Arrays.asList(ProjectScaffold.modelArtifactId(spec), ProjectScaffold.legacyArtifactId(spec))), written);

		// 5. Module poms, settings, IDE files and READMEs — the same renderers a fresh split scaffold uses.
		writeString(modelRoot.resolve("pom.xml"), ProjectScaffold.renderModelBundlePom(spec), written);
		writeString(modelRoot.resolve(EModelSettings.SETTINGS_PATH), ProjectScaffold.renderSplitLivingSettings(spec),
				written);
		writeString(modelRoot.resolve(".project"), ProjectScaffold.renderDotProject("model"), written);
		writeString(modelRoot.resolve(".classpath"), ProjectScaffold.renderDotClasspath(), written);
		writeString(modelRoot.resolve(ProjectScaffold.RESOURCES_PREFS_PATH), ProjectScaffold.renderResourcesPrefs(),
				written);
		writeString(modelRoot.resolve("README.md"), ProjectScaffold.renderSplitModuleReadme(spec, "model"), written);

		writeString(legacyRoot.resolve("pom.xml"), ProjectScaffold.renderLegacyPom(spec), written);
		writeString(legacyRoot.resolve(".project"), ProjectScaffold.renderDotProject("legacy", true, false), written);
		writeString(legacyRoot.resolve(".classpath"), ProjectScaffold.renderDotClasspath(), written);
		writeString(legacyRoot.resolve(ProjectScaffold.RESOURCES_PREFS_PATH), ProjectScaffold.renderResourcesPrefs(),
				written);
		writeString(legacyRoot.resolve("README.md"), ProjectScaffold.renderSplitModuleReadme(spec, "legacy"), written);

		writeString(migrationRoot.resolve("pom.xml"), ProjectScaffold.renderMigrationPom(spec), written);
		writeString(migrationRoot.resolve(".project"), ProjectScaffold.renderDotProject("migration", true, false),
				written);
		writeString(migrationRoot.resolve(".classpath"), ProjectScaffold.renderDotClasspath(), written);
		writeString(migrationRoot.resolve(ProjectScaffold.RESOURCES_PREFS_PATH), ProjectScaffold.renderResourcesPrefs(),
				written);
		writeString(migrationRoot.resolve("README.md"), ProjectScaffold.renderSplitModuleReadme(spec, "migration"),
				written);

		writeString(targetRoot.resolve("pom.xml"), ProjectScaffold.renderSplitParentPom(spec), written);
		writeString(targetRoot.resolve(".project"), ProjectScaffold.renderDotProject(spec.getArtifactId(), false, false),
				written);
		writeString(targetRoot.resolve(ProjectScaffold.RESOURCES_PREFS_PATH), ProjectScaffold.renderResourcesPrefs(),
				written);
		writeString(targetRoot.resolve("README.md"), ProjectScaffold.renderSplitReadme(spec), written);

		return new Result(written, livingPkgs, legacyPkgs, migrationPkgs);
	}

	/** A generated package is a frozen snapshot when its simple name ends in a version digit ({@code widget200}). */
	private static boolean isVersionStamped(String packageName) {
		return packageName.matches(".*[0-9]$");
	}

	private static Path resolveResource(Path root, String resourceDir, String fileName) {
		return resourceDir.isEmpty() ? root.resolve(fileName) : root.resolve(resourceDir).resolve(fileName);
	}

	private static void copyTree(Path src, Path dst, List<Path> written) throws IOException {
		if (!Files.isDirectory(src)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(src)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (Files.isRegularFile(p)) {
					copyFile(p, dst.resolve(src.relativize(p).toString()), written);
				}
			}
		}
	}

	private static void copyFile(Path src, Path dst, List<Path> written) throws IOException {
		Files.createDirectories(dst.getParent());
		Files.copy(src, dst);
		written.add(dst.toAbsolutePath());
	}

	private static void writeString(Path file, String content, List<Path> written) throws IOException {
		Files.createDirectories(file.getParent());
		Path abs = file.toAbsolutePath();
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		if (!written.contains(abs)) {
			written.add(abs);
		}
	}
}
