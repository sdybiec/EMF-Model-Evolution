package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.ModelDiscovery;
import com.humanfactor.emf.tools.project.ProjectLayout;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;
import com.humanfactor.emf.tools.render.BuildPropertiesEngine;
import com.humanfactor.emf.tools.render.BundleLayout;
import com.humanfactor.emf.tools.render.GenmodelModel;
import com.humanfactor.emf.tools.render.GenmodelRenderer;
import com.humanfactor.emf.tools.render.ManifestEngine;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.scaffold.PdeScaffold;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;
import com.humanfactor.emf.tools.scaffold.TychoScaffold;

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
 * <p>The shared {@code plugin.xml} is split by extension point: the terminal {@code emodel_evolution}
 * wiring (and any {@code .evolution} it names) goes to the living module, the {@code emodel_migrator}
 * declarations to the migration module (their migrator classes live there, so they would not load from the
 * legacy bundle), and the frozen versions' package registrations to the legacy module (the terminal
 * version's package entry stays with the living module).
 *
 * <p><b>Scope:</b> the live-model layout (a version-free tip Ecore at the corpus root) is required; a
 * versioned-corpus project (no distinct living tip) is refused with guidance.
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
		private final List<String> removedFromLiving;

		Result(List<Path> written, List<String> livingPackages, List<String> legacyPackages,
				List<String> migrationPackages, List<String> removedFromLiving) {
			this.written = written;
			this.livingPackages = livingPackages;
			this.legacyPackages = legacyPackages;
			this.migrationPackages = migrationPackages;
			this.removedFromLiving = removedFromLiving;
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

		/**
		 * Migration-logic packages <b>deleted from the preserved living project</b> after being copied to the
		 * migration project — dead code that duplicated the migration bundle. Empty for a standard reactor
		 * (the original is left orphaned, not edited) and when nothing needed removing.
		 */
		public List<String> getRemovedFromLiving() {
			return removedFromLiving;
		}
	}

	/**
	 * Whether {@code sourceRoot} is a live-model project this engine can split — a version-free tip Ecore
	 * ({@code <modelDir>/<modelFileBaseName>.ecore}) exists at the detected corpus root. A plain
	 * single-version EMF/PDE model, or a versioned-corpus project with no version-free tip, is not
	 * splittable (there is no living tip to separate the frozen versions from). Callers use this to guide
	 * the user before doing any work; {@link #extract} enforces the same precondition and throws otherwise.
	 */
	public static boolean isSplittable(Path sourceRoot, String host, String modelName, String modelFileBaseName) {
		if (sourceRoot == null) {
			return false;
		}
		String baseName = modelFileBaseName == null || modelFileBaseName.trim().isEmpty()
				? (modelName == null ? "" : modelName.toLowerCase()) : modelFileBaseName.trim();
		if (baseName.isEmpty()) {
			return false;
		}
		// Detect the model dir by the tip FILE (segment-independent), then require an actual frozen
		// <host>/<segment>/<version>/ corpus beside it — so a flat single-version model (a tip with no
		// frozen versions) is correctly not splittable, and a brown-field corpus (whose host/segment are
		// not the model name) is recognized without needing them from settings.
		Path modelDir = sourceRoot.resolve(ProjectLayout.detectModelDirectoryForTip(sourceRoot, baseName, null));
		if (!Files.isRegularFile(modelDir.resolve(baseName + ".ecore"))) {
			return false;
		}
		try {
			return ModelDiscovery.corpusCoordinates(modelDir) != null;
		} catch (IOException e) {
			return false;
		}
	}

	/**
	 * Options for {@link #extract(Path, EModelProjectSpec, Path, Options)}: whether to <b>preserve the
	 * original</b> project as the living module (vs. copying its tip into a generated {@code model/} module),
	 * and the {@link EModelProjectSpec.PackagingStyle packaging} of the generated modules (plain Maven, or
	 * Tycho/PDE {@code eclipse-plugin} projects). Defaults: standard reactor, Maven packaging.
	 */
	public static final class Options {
		private boolean preserveOriginal;
		private EModelProjectSpec.PackagingStyle packaging = EModelProjectSpec.PackagingStyle.MAVEN;

		/**
		 * When true, the <b>original</b> project stays the living module (untouched but for an additive
		 * {@code .settings} that routes {@code freeze-and-bump} to the generated siblings); only the {@code
		 * legacy} + {@code migration} modules are generated (as a two-module reactor under {@code targetRoot}).
		 * When false (default), a fresh three-module reactor is written and the original is left orphaned.
		 */
		public Options setPreserveOriginal(boolean preserveOriginal) {
			this.preserveOriginal = preserveOriginal;
			return this;
		}

		public boolean isPreserveOriginal() {
			return preserveOriginal;
		}

		/** The packaging of the generated modules — {@link EModelProjectSpec.PackagingStyle#MAVEN} or Tycho PDE. */
		public Options setPackaging(EModelProjectSpec.PackagingStyle packaging) {
			this.packaging = packaging != null ? packaging : EModelProjectSpec.PackagingStyle.MAVEN;
			return this;
		}

		public EModelProjectSpec.PackagingStyle getPackaging() {
			return packaging;
		}

		public boolean isTycho() {
			return packaging == EModelProjectSpec.PackagingStyle.TYCHO;
		}
	}

	/**
	 * Extracts {@code sourceRoot} into a fresh Option B reactor under {@code targetRoot}, with the default
	 * options (standard three-module reactor, Maven packaging). See
	 * {@link #extract(Path, EModelProjectSpec, Path, Options)}.
	 */
	public static Result extract(Path sourceRoot, EModelProjectSpec spec, Path targetRoot) throws IOException {
		return extract(sourceRoot, spec, targetRoot, new Options());
	}

	/**
	 * The project directories a subsequent {@link #extract(Path, EModelProjectSpec, Path, Options)} would
	 * (re)generate under {@code targetRoot}: the generated modules (legacy + migration, plus the model module
	 * for a non-preserve split) and, for a native-PDE split, the shared {@code <livingBsn>.releng} and {@code
	 * <livingBsn>.feature} projects — each named exactly as {@code extract} names them. The extract overwrites
	 * these in place (it is idempotent), so a UI caller can use this to preflight for leftover output from a
	 * prior run and warn before clobbering it. Reads nothing from disk; purely derives the names from {@code
	 * spec} + {@code options}.
	 */
	public static List<Path> plannedProjectDirs(Path targetRoot, EModelProjectSpec spec, Options options) {
		if (options == null) {
			options = new Options();
		}
		spec.setPackaging(options.getPackaging());
		List<Path> dirs = new ArrayList<Path>();
		if (!options.isPreserveOriginal()) {
			dirs.add(targetRoot.resolve(ProjectScaffold.moduleDirName(spec, "model")));
		}
		dirs.add(targetRoot.resolve(ProjectScaffold.moduleDirName(spec, "legacy")));
		dirs.add(targetRoot.resolve(ProjectScaffold.moduleDirName(spec, "migration")));
		if (spec.isPde()) {
			dirs.add(targetRoot.resolve(ProjectScaffold.relengProjectName(spec)));
			dirs.add(targetRoot.resolve(PdeScaffold.featureProjectName(spec)));
		}
		return dirs;
	}

	/**
	 * Extracts {@code sourceRoot} into an Option B living/legacy/migration reactor under {@code targetRoot}.
	 * {@code spec} supplies the coordinates (groupId/artifactId/basePackage/modelName/host/modelFileBaseName)
	 * — the same spec used to scaffold; the caller builds it from the source project's pom + settings.
	 *
	 * <p>{@code options} choose two independent things (see {@link Options}):
	 * <ul>
	 * <li><b>Preserve-original</b> — keep the original project as the living module and generate only the
	 * {@code legacy} + {@code migration} modules under {@code targetRoot}, routing the original's {@code
	 * .settings} to them (the original is otherwise untouched; a single-version plug-in with no frozen
	 * versions yet is accepted and the siblings start empty). Otherwise a full three-module reactor is
	 * written and the original is left orphaned.</li>
	 * <li><b>Packaging</b> — the generated modules as plain Maven modules, or Tycho {@code eclipse-plugin}
	 * PDE projects (a Tycho reactor parent + {@code .target}, static manifests + {@code build.properties};
	 * see {@link TychoScaffold}).</li>
	 * </ul>
	 *
	 * @throws IllegalStateException if {@code sourceRoot} is not a live-model layout (no version-free tip).
	 */
	public static Result extract(Path sourceRoot, EModelProjectSpec spec, Path targetRoot, Options options)
			throws IOException {
		if (options == null) {
			options = new Options();
		}
		final boolean preserve = options.isPreserveOriginal();
		final boolean tycho = options.isTycho();
		spec.setPackaging(options.getPackaging());
		// A standard reactor suffixes the living module -model (spec.split=true drives that naming); a
		// preserve-original split keeps the ORIGINAL as the living module (its own artifactId), so leave it off.
		spec.setSplit(!preserve);
		String modelName = spec.getModelName();
		String basePackage = spec.getBasePackage();
		String pkgPath = basePackage.replace('.', '/');
		// The package the migration code lives under. A native-PDE split gives the migration bundle its OWN
		// package (= its BSN), so its copiers/builders do NOT split the basePackage with the (preserved) living
		// project — the reported "same package in two bundles" problem. Maven/Tycho keep basePackage
		// (migrationBasePackage == basePackage), so the copy/scaffold below is unchanged for them.
		String migrationPkg = ProjectScaffold.migrationBasePackage(spec);
		String migrationPkgPath = migrationPkg.replace('.', '/');
		boolean repackageMigration = !migrationPkg.equals(basePackage);

		// Find the model dir by the tip FILE, then read the frozen corpus's own host/segment off disk (not
		// from the spec, which a brown-field project may not carry) so the legacy subtree copy and the
		// version scan use the same coordinates the freeze wrote.
		String modelDir = ProjectLayout.detectModelDirectoryForTip(sourceRoot, spec.getModelFileBaseName(), null);
		String outputDir = ProjectLayout.detectOutputDirectory(sourceRoot, basePackage, null);
		Path srcModelDir = sourceRoot.resolve(modelDir);
		Path tip = srcModelDir.resolve(spec.getModelFileBaseName() + ".ecore");
		if (!Files.isRegularFile(tip)) {
			throw new IllegalStateException("extract requires the live-model layout: no version-free tip Ecore at "
					+ tip + ". A versioned-corpus project has no distinct living tip to separate from its legacy "
					+ "versions.");
		}
		String[] corpus = ModelDiscovery.corpusCoordinates(srcModelDir);
		String host = corpus != null ? corpus[0] : spec.getHost();
		String segment = corpus != null ? corpus[1] : modelName;
		// Brown-field safety net: the corpus lives under its nsURI segment (packageId), which differs from the
		// model name (e.g. extlibrary vs EXTLibrary). Carry the discovered segment into the spec so the generated
		// living module records NS_URI_SEGMENT and its Lineage/read resolves <host>/<segment>/ — regardless of
		// whether the caller populated it. An explicit spec value wins; a green-field segment (= model name) is left
		// unset so corpusSegment keeps falling back to the model name.
		if ((spec.getNsUriSegment() == null || spec.getNsUriSegment().trim().isEmpty()) && !segment.equals(modelName)) {
			spec.setNsUriSegment(segment);
		}
		Path srcPkgDir = sourceRoot.resolve(outputDir).resolve(pkgPath);
		String srcResourceDir = ProjectLayout.resolveResourceDirectory(modelDir);

		// The generated modules use the layout their scaffolds (pom/manifest, .classpath, build.properties,
		// settings) declare — Maven/Tycho's src/main/java + src/main/resources, or native PDE's canonical
		// src/ + model/ — regardless of the SOURCE project's layout (detected above only for READING).
		final String moduleJavaDir = ProjectScaffold.moduleJavaDir(spec);
		final String moduleModelDir = ProjectScaffold.moduleModelDir(spec);
		// The bundle-root resource dir for split-out plugin.xml: Maven/Tycho src/main/resources, native PDE root.
		final String moduleResourceDir = ProjectScaffold.moduleResourceDir(spec);

		// Native PDE names each module dir after its BSN (<livingBsn>[.legacy|.migration]) and lays them out as
		// workspace-root siblings; Maven/Tycho use the generic model/legacy/migration reactor folders.
		Path modelRoot = targetRoot.resolve(ProjectScaffold.moduleDirName(spec, "model"));
		Path legacyRoot = targetRoot.resolve(ProjectScaffold.moduleDirName(spec, "legacy"));
		Path migrationRoot = targetRoot.resolve(ProjectScaffold.moduleDirName(spec, "migration"));

		List<Path> written = new ArrayList<Path>();
		List<String> livingPkgs = new ArrayList<String>();
		List<String> legacyPkgs = new ArrayList<String>();
		List<String> migrationPkgs = new ArrayList<String>();

		// The living module the builder + settings reference. Standard reactor: the generated -model module.
		// Preserve-original: the untouched original itself (its declared living name, else its artifactId).
		String livingBundle = preserve
				? firstNonBlank(spec.getLivingProjectName(), spec.getArtifactId())
				: ProjectScaffold.modelArtifactId(spec);

		// 1. Corpus. The version-free tip files (Ecore + genmodel) go to the living module; the frozen
		//    <host>/... subtree (every versioned snapshot + its genmodel) goes to the legacy module. In
		//    preserve mode the tip stays in the untouched original, so only the frozen subtree is copied out.
		if (!preserve) {
			try (Stream<Path> entries = Files.list(srcModelDir)) {
				for (Path entry : (Iterable<Path>) entries::iterator) {
					if (Files.isRegularFile(entry)) {
						copyFile(entry, modelRoot.resolve(moduleModelDir).resolve(entry.getFileName().toString()),
								written);
					}
				}
			}
		}
		// Only when there is a real frozen corpus host: a plain single-version plug-in (preserve-original's
		// common starting point) has no <host>/ subtree, and a blank host would otherwise resolve to the whole
		// model dir and copy the living tip into legacy.
		if (host != null && !host.isEmpty()) {
			Path legacyHost = legacyRoot.resolve(moduleModelDir).resolve(host);
			copyTree(srcModelDir.resolve(host), legacyHost, written);
			// Re-home each frozen genmodel onto the legacy project. Their modelDirectory was stamped when the
			// snapshot was frozen — and a plain single-project freeze (the common case: freeze/bump in place,
			// then split) points it at the project the freeze ran in, i.e. the living project. Left as-is, a
			// later Generate Model Code would emit the frozen legacy types into the living project (the reported
			// bug). Re-stamp modelDirectory + modelPluginID onto the legacy bundle so codegen lands them there.
			restampFrozenGenmodels(legacyHost,
					"/" + ProjectScaffold.legacyArtifactId(spec) + "/" + moduleJavaDir,
					ProjectScaffold.legacyArtifactId(spec));
		}

		// 2. plugin.xml: split the shared file across the modules by extension point — the terminal
		//    emodel_evolution wiring to the living module, the emodel_migrator declarations to the migration
		//    module (whose classes they name — they would not load from the legacy bundle), and the frozen
		//    versions' package registrations to the legacy module (the terminal version's stay with living).
		//    In preserve mode the living plugin.xml stays in the untouched original (livingRoot=null), so only
		//    the legacy + migration extensions are split out.
		String terminalNsUri = readNsUri(tip);
		splitPluginXml(resolveResource(sourceRoot, srcResourceDir, "plugin.xml"), terminalNsUri, basePackage,
				srcResourceDir, moduleResourceDir, sourceRoot, preserve ? null : modelRoot, legacyRoot, migrationRoot,
				written);
		// The migration plugin.xml's emodel_migrator declarations name their classes by fully-qualified name;
		// when the migration code is repackaged (native PDE), re-point those FQNs to the new package too.
		if (repackageMigration) {
			repackageJavaRefsInFile(resolveResource(migrationRoot, moduleResourceDir, "plugin.xml"),
					basePackage, migrationPkg);
		}

		// 3. Generated code: classify each package directly under basePackage and copy it to its module. In
		//    preserve mode the living packages stay in the untouched original (classified but not copied).
		if (Files.isDirectory(srcPkgDir)) {
			try (Stream<Path> entries = Files.list(srcPkgDir)) {
				for (Path pkg : (Iterable<Path>) entries::iterator) {
					String name = pkg.getFileName().toString();
					if (Files.isDirectory(pkg)) {
						if (MIGRATION_PACKAGES.contains(name)) {
							migrationPkgs.add(name);
							Path dest = migrationRoot.resolve(moduleJavaDir).resolve(migrationPkgPath).resolve(name);
							if (repackageMigration) {
								copyTreeRepackaged(pkg, dest, basePackage, migrationPkg, written);
							} else {
								copyTree(pkg, dest, written);
							}
						} else if (isVersionStamped(name)) {
							legacyPkgs.add(name);
							copyTree(pkg, legacyRoot.resolve(moduleJavaDir).resolve(pkgPath).resolve(name), written);
						} else {
							livingPkgs.add(name); // the living package (and any hand-written package) stays with the tip
							if (!preserve) {
								copyTree(pkg, modelRoot.resolve(moduleJavaDir).resolve(pkgPath).resolve(name), written);
							}
						}
					} else if (Files.isRegularFile(pkg) && !preserve) {
						copyFile(pkg, modelRoot.resolve(moduleJavaDir).resolve(pkgPath).resolve(name), written);
					}
				}
			}
		}

		// 4. Regenerate the evolution builder (+ its overlay) in the migration module, naming BOTH the living
		//    and legacy projects so the runtime scan aggregates the packages across both bundles.
		List<String> versions = ModelDiscovery.findVersions(srcModelDir, host, segment);
		String initialVersion = versions.isEmpty() ? spec.getInitialVersion() : versions.get(0);
		Path builderDir = migrationRoot.resolve(moduleJavaDir).resolve((migrationPkg + ".builder").replace('.', '/'));
		writeString(builderDir.resolve(AdoptionScaffold.evolutionOverlayClassName(modelName) + ".java"),
				AdoptionScaffold.renderEvolutionOverlay(modelName, migrationPkg), written);
		Path builderFile = builderDir.resolve(AdoptionScaffold.evolutionBuilderClassName(modelName) + ".java");
		// The regenerated builder's PACKAGE_ID + segment offsets are derived from the version prefix. Use the
		// prefix of the ACTUAL terminal nsURI (its version segment stripped), NOT spec.nsUriVersionPrefix()
		// (<nsUriBase>/<modelName>): brown-field nsURIs carry a package segment that is not the model name
		// (e.g. .../extlibrary.ecore/<v>, packageId "extlibrary.ecore" != model "EXTLibrary"), so the convention
		// prefix would mis-key the scan and the builder would find zero package evolutions.
		String builderNsUriPrefix = terminalNsUri != null && !terminalNsUri.isEmpty()
				? AdoptionScaffold.nsUriVersionPrefixOf(terminalNsUri)
				: spec.nsUriVersionPrefix();
		writeString(builderFile, AdoptionScaffold.renderEvolutionBuilder(modelName, migrationPkg,
				builderNsUriPrefix, spec.getModelFileBaseName(), initialVersion,
				Arrays.asList(livingBundle, ProjectScaffold.legacyArtifactId(spec))), written);

		// 5. Module poms, manifests, settings, IDE files and READMEs. The generated model module is written
		//    only for a standard reactor; a preserve-original split leaves the original as the living module.
		if (!preserve) {
			writeModuleEnvelope(modelRoot, "model", spec, tycho, livingBundle, written);
		}
		writeModuleEnvelope(legacyRoot, "legacy", spec, tycho, livingBundle, written);
		writeModuleEnvelope(migrationRoot, "migration", spec, tycho, livingBundle, written);

		// Now that each module's build.properties exists, register any plugin.xml (+ carried plugin.properties)
		// the plugin.xml split (step 2) wrote into that module's bin.includes.
		wirePluginResourcesIntoBinIncludes(preserve ? null : modelRoot, moduleResourceDir);
		wirePluginResourcesIntoBinIncludes(legacyRoot, moduleResourceDir);
		wirePluginResourcesIntoBinIncludes(migrationRoot, moduleResourceDir);

		// Export the legacy bundle's frozen generated packages. The migration bundle requires the legacy bundle
		// and its cross-version copier references the frozen types (e.g. Book v1.0.0); if the legacy bundle
		// exports nothing, JDT flags "the type is not API (restriction on required project ...)". Scan the code
		// actually copied into the legacy module (subpackages .impl/.util included) so the export set matches
		// exactly what is there. No-op for a Maven legacy module (no MANIFEST.MF).
		ManifestEngine.ensureExportPackage(legacyRoot.resolve("META-INF/MANIFEST.MF"),
				javaPackagesUnder(legacyRoot.resolve(moduleJavaDir)));

		// The reactor root. Maven/Tycho: a parent pom (aggregating all three, or just the two siblings when
		// preserving) + a reactor .project. Native PDE: NO pom/reactor — the plug-ins are standalone
		// projects, so only a shared self-contained .target is written. A standard reactor aggregates all
		// three modules; a preserve-original split aggregates only the two generated siblings.
		List<String> modules = preserve ? Arrays.asList("legacy", "migration")
				: Arrays.asList("model", "legacy", "migration");
		String reactorProjectName = targetRoot.getFileName() != null ? targetRoot.getFileName().toString()
				: spec.getArtifactId();
		if (spec.isPde()) {
			// Native PDE: NO parent reactor. The shared self-contained .target + category.xml live in a
			// dedicated <livingBsn>.releng project, and the three plug-ins are aggregated by a deployable
			// <livingBsn>.feature (for the Export-wizard p2 release). The living bundle is the <livingBsn>
			// model module or the preserved original. Nothing is written at the workspace root itself.
			ProjectScaffold.writePdeReleng(targetRoot, spec, written);
			ProjectScaffold.writePdeFeature(targetRoot, spec, livingBundle, written);
		} else {
			if (tycho) {
				String targetFile = spec.getArtifactId() + ".target";
				writeString(targetRoot.resolve("pom.xml"), TychoScaffold.reactorParentPom(spec, modules, targetFile),
						written);
				writeString(targetRoot.resolve(targetFile), TychoScaffold.targetPlatform(spec), written);
			} else {
				writeString(targetRoot.resolve("pom.xml"), ProjectScaffold.renderSplitParentPom(spec, modules), written);
			}
			// Name the reactor's Eclipse project after the TARGET DIRECTORY, not the artifactId: the artifactId
			// is typically the source project's own name, so a .project by that name collides with the still-open
			// source project in the workspace and silently fails to import.
			writeString(targetRoot.resolve(".project"),
					ProjectScaffold.renderDotProject(reactorProjectName, false, false), written);
			// The reactor-root prefs + README belong to the Maven/Tycho reactor project; a native-PDE split has
			// no root project (its README lives in the <livingBsn>.releng project), so leave the root clean.
			writeString(targetRoot.resolve(ProjectScaffold.RESOURCES_PREFS_PATH),
					ProjectScaffold.renderResourcesPrefs(), written);
			writeString(targetRoot.resolve("README.md"), ProjectScaffold.renderSplitReadme(spec), written);
		}

		// 6. Preserve-original: route the untouched original (the living module) to the generated siblings by
		//    writing/merging its .settings — the additive edit to the source project.
		List<String> removedFromLiving = new ArrayList<String>();
		if (preserve) {
			writeOriginalLivingSettings(sourceRoot, spec, livingBundle, modelDir, outputDir, legacyRoot, migrationRoot,
					written);
			// Clean up the dead code the split moved to the siblings, so the preserved living project holds
			// only the living tip (no duplicate frozen versions): the migration-logic packages
			// (upgrade/migrator/builder/runtime) went to the migration project, and the version-stamped
			// (legacy) packages went to the legacy project. Delete both from the original; the living tip's own
			// generated model code + version-free Ecore stay.
			List<String> deadPackages = new ArrayList<String>(migrationPkgs);
			deadPackages.addAll(legacyPkgs);
			for (String name : deadPackages) {
				Path dead = srcPkgDir.resolve(name);
				if (Files.isDirectory(dead)) {
					deleteRecursively(dead);
					removedFromLiving.add(name);
				}
			}
			// Delete the frozen <host>/ corpus subtree too: every versioned snapshot was copied to the legacy
			// project, so leaving them in the original duplicates the frozen models. The version-free tip Ecore
			// (at the model-dir root) is untouched.
			if (host != null && !host.isEmpty()) {
				Path frozenCorpus = srcModelDir.resolve(host);
				if (Files.isDirectory(frozenCorpus)) {
					deleteRecursively(frozenCorpus);
				}
			}
			// Normalize the preserved original's execution environment + build.properties. Adopt added a
			// JavaSE-17 framework dependency, so first raise the original's BREE to that floor (else PDE flags
			// "execution environment is lower than one of the plug-in's dependencies"); then give its
			// build.properties a jre.compilation.profile matching the (raised) BREE, so PDE stops flagging "no
			// jre.compilation.profile build entry". No-op for a Maven original (no build.properties / manifest).
			Path livingManifest = sourceRoot.resolve("META-INF/MANIFEST.MF");
			ManifestEngine.ensureMinimumExecutionEnvironment(livingManifest,
					ProjectScaffold.FRAMEWORK_EXECUTION_ENVIRONMENT);
			String bree = ManifestEngine.header(livingManifest, "Bundle-RequiredExecutionEnvironment");
			if (bree != null && !bree.isEmpty()) {
				BuildPropertiesEngine.ensureJreCompilationProfile(sourceRoot.resolve("build.properties"),
						bree.split(",")[0].trim());
			}
			// Clear any now-stale Export-Package entries for the deleted packages from the living bundle's
			// MANIFEST.MF, so PDE does not flag exports of packages that no longer exist (no-op for a Maven
			// living project, which has no MANIFEST.MF).
			if (!removedFromLiving.isEmpty()) {
				List<String> staleExports = new ArrayList<String>();
				for (String name : removedFromLiving) {
					staleExports.add(basePackage + "." + name);
				}
				ManifestEngine.removeExportedPackages(sourceRoot.resolve("META-INF/MANIFEST.MF"), staleExports);
			}
		}

		// Guarantee the source folders each module declares exist, even for a module that received no content
		// of one kind — an absent source folder is a JDT "missing required source folder", and a native-PDE
		// build.properties source../bin.includes that references a missing src/ or model/ fails the build.
		List<Path> writtenModules = new ArrayList<Path>(Arrays.asList(legacyRoot, migrationRoot));
		if (!preserve) {
			writtenModules.add(modelRoot);
		}
		String secondDir = BundleLayout.of(spec).resourceSourceDir();
		for (Path module : writtenModules) {
			Files.createDirectories(module.resolve(moduleJavaDir));
			Files.createDirectories(module.resolve(secondDir));
		}

		return new Result(written, livingPkgs, legacyPkgs, migrationPkgs, removedFromLiving);
	}

	/**
	 * Writes a split module's non-content files — pom, IDE files, settings/README and (for Tycho) the static
	 * {@code MANIFEST.MF} + {@code build.properties}. {@code role} is {@code model}/{@code legacy}/{@code
	 * migration}; {@code livingBundle} is the living module's project/bundle name (for the migration
	 * manifest's cross-version {@code Require-Bundle}).
	 */
	private static void writeModuleEnvelope(Path moduleRoot, String role, EModelProjectSpec spec, boolean tycho,
			String livingBundle, List<Path> written) throws IOException {
		boolean model = "model".equals(role);
		boolean legacy = "legacy".equals(role);
		// The .project name is the module directory — the dotted BSN for native PDE, else the generic role.
		String projectName = ProjectScaffold.moduleDirName(spec, role);
		if (spec.isPde()) {
			// Native PDE: no pom. A static MANIFEST + PDE build.properties/.project/.classpath, built by PDE. The
			// migration code is repackaged under the migration bundle's own package (its BSN), so its manifest
			// exports <migrationBsn>.builder — matching where the copiers/builder now live (and not splitting the
			// basePackage with the preserved living project).
			String manifest = model ? PdeScaffold.modelManifest(spec)
					: legacy ? PdeScaffold.legacyManifest(spec)
							: PdeScaffold.migrationManifest(spec, livingBundle, ProjectScaffold.migrationBasePackage(spec));
			writeString(moduleRoot.resolve("META-INF/MANIFEST.MF"), manifest, written);
			writeString(moduleRoot.resolve("build.properties"), PdeScaffold.buildProperties(), written);
			writeString(moduleRoot.resolve(".project"), PdeScaffold.dotProject(projectName, model), written);
			writeString(moduleRoot.resolve(".classpath"), PdeScaffold.dotClasspath(), written);
		} else if (tycho) {
			String pom = model ? TychoScaffold.modelPom(spec)
					: legacy ? TychoScaffold.legacyPom(spec) : TychoScaffold.migrationPom(spec);
			writeString(moduleRoot.resolve("pom.xml"), pom, written);
			String manifest = model ? TychoScaffold.modelManifest(spec)
					: legacy ? TychoScaffold.legacyManifest(spec) : TychoScaffold.migrationManifest(spec, livingBundle);
			writeString(moduleRoot.resolve("META-INF/MANIFEST.MF"), manifest, written);
			writeString(moduleRoot.resolve("build.properties"), TychoScaffold.buildProperties(), written);
			writeString(moduleRoot.resolve(".project"), TychoScaffold.dotProjectPde(role, model), written);
			writeString(moduleRoot.resolve(".classpath"), TychoScaffold.dotClasspathPde(), written);
		} else {
			String pom = model ? ProjectScaffold.renderModelBundlePom(spec)
					: legacy ? ProjectScaffold.renderLegacyPom(spec) : ProjectScaffold.renderMigrationPom(spec);
			writeString(moduleRoot.resolve("pom.xml"), pom, written);
			// The model module is EModel-managed (freeze-and-bump runs there); legacy/migration are plain.
			writeString(moduleRoot.resolve(".project"),
					model ? ProjectScaffold.renderDotProject(role) : ProjectScaffold.renderDotProject(role, true, false),
					written);
			writeString(moduleRoot.resolve(".classpath"), ProjectScaffold.renderDotClasspath(), written);
		}
		// Every module of the split carries a Cambium .settings so all three read as one managed group: the
		// living module's names the model (and leads), each sibling's is a lightweight role marker back-pointing
		// to the living project. Only the living module owns the model, so only it enables model-authoring actions.
		if (model) {
			writeString(moduleRoot.resolve(EModelSettings.SETTINGS_PATH), ProjectScaffold.renderSplitLivingSettings(spec),
					written);
		} else {
			EModelSettings.Role siblingRole = legacy ? EModelSettings.Role.LEGACY : EModelSettings.Role.MIGRATION;
			writeString(moduleRoot.resolve(EModelSettings.SETTINGS_PATH),
					ProjectScaffold.renderSplitSiblingSettings(siblingRole, livingBundle), written);
		}
		writeString(moduleRoot.resolve(ProjectScaffold.RESOURCES_PREFS_PATH), ProjectScaffold.renderResourcesPrefs(),
				written);
		writeString(moduleRoot.resolve("README.md"), ProjectScaffold.renderSplitModuleReadme(spec, role), written);
	}

	/**
	 * Writes (merging any existing) the preserved original's {@code .settings}, so it is recognized as the
	 * living module of the split and {@code freeze-and-bump} routes new frozen versions / migrators to the
	 * generated sibling modules. This is the single additive edit a preserve-original split makes to the
	 * source project; every other file lands under {@code targetRoot}.
	 */
	private static void writeOriginalLivingSettings(Path sourceRoot, EModelProjectSpec spec, String livingBundle,
			String modelDir, String outputDir, Path legacyRoot, Path migrationRoot, List<Path> written)
			throws IOException {
		Path prefs = sourceRoot.resolve(EModelSettings.SETTINGS_PATH);
		EModelSettings settings = Files.isRegularFile(prefs)
				? EModelSettings.parse(new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8))
				: new EModelSettings();
		settings.set(EModelSettings.MODEL_NAME, spec.getModelName())
				.set(EModelSettings.BASE_PACKAGE, spec.getBasePackage())
				.set(EModelSettings.NS_URI_BASE, spec.getNsUriBase())
				.set(EModelSettings.HOST, spec.getHost())
				.set(EModelSettings.MODEL_FILE_BASE_NAME, spec.getModelFileBaseName())
				.set(EModelSettings.MODEL_DIRECTORY, modelDir)
				.set(EModelSettings.OUTPUT_DIRECTORY, outputDir)
				.set(EModelSettings.PROJECT_NAME, livingBundle)
				.set(EModelSettings.ROLE, EModelSettings.Role.LIVING.wire())
				.set(EModelSettings.LEGACY_PROJECT_NAME, ProjectScaffold.legacyArtifactId(spec))
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY,
						relativePosix(sourceRoot, legacyRoot.resolve(ProjectScaffold.moduleModelDir(spec))))
				.set(EModelSettings.MIGRATION_PROJECT_NAME, ProjectScaffold.migrationArtifactId(spec))
				.set(EModelSettings.MIGRATION_OUTPUT_DIRECTORY,
						relativePosix(sourceRoot, migrationRoot.resolve(ProjectScaffold.moduleJavaDir(spec))));
		// Native PDE repackages the migration code under the migration bundle's own package (its BSN); record
		// it so freeze-and-bump lands new copiers/migrators there too (matching the copied code), rather than
		// under basePackage where they would split the package with the preserved living project.
		String migrationPkg = ProjectScaffold.migrationBasePackage(spec);
		if (!migrationPkg.equals(spec.getBasePackage())) {
			settings.set(EModelSettings.MIGRATION_BASE_PACKAGE, migrationPkg);
		}
		writeString(prefs, settings.render(), written);
	}

	/** {@code from}-relative POSIX path to {@code to} (e.g. {@code ../reactor/legacy/...}); absolute if unrelatable. */
	private static String relativePosix(Path from, Path to) {
		try {
			return from.toAbsolutePath().normalize().relativize(to.toAbsolutePath().normalize()).toString()
					.replace('\\', '/');
		} catch (IllegalArgumentException differentRoots) {
			return to.toAbsolutePath().normalize().toString().replace('\\', '/');
		}
	}

	private static String firstNonBlank(String a, String b) {
		return a != null && !a.trim().isEmpty() ? a.trim() : b;
	}

	/** A generated package is a frozen snapshot when its simple name ends in a version digit ({@code widget200}). */
	private static boolean isVersionStamped(String packageName) {
		return packageName.matches(".*[0-9]$");
	}

	/**
	 * The dotted package names of every directory under {@code javaRoot} that directly contains a {@code .java}
	 * file — the set to export from a module's manifest so a dependent bundle sees its types as API. Empty when
	 * {@code javaRoot} is absent.
	 */
	private static List<String> javaPackagesUnder(Path javaRoot) throws IOException {
		List<String> packages = new ArrayList<String>();
		if (!Files.isDirectory(javaRoot)) {
			return packages;
		}
		try (Stream<Path> walk = Files.walk(javaRoot)) {
			for (Path dir : (Iterable<Path>) walk.filter(Files::isDirectory)::iterator) {
				boolean hasJava;
				try (Stream<Path> files = Files.list(dir)) {
					hasJava = files.anyMatch(f -> f.getFileName().toString().endsWith(".java"));
				}
				if (hasJava) {
					String rel = javaRoot.relativize(dir).toString().replace('\\', '/').replace('/', '.');
					if (!rel.isEmpty()) {
						packages.add(rel);
					}
				}
			}
		}
		return packages;
	}

	private static Path resolveResource(Path root, String resourceDir, String fileName) {
		return resourceDir.isEmpty() ? root.resolve(fileName) : root.resolve(resourceDir).resolve(fileName);
	}

	/**
	 * Splits the source {@code plugin.xml} across the three modules by extension point (see the class doc).
	 * Each destination gets a {@code plugin.xml} with only its extensions (none is written when a module has
	 * no matching extension). An unparseable file falls back to a whole-file copy into the legacy module.
	 */
	private static void splitPluginXml(Path srcPluginXml, String terminalNsUri, String basePackage,
			String srcResourceDir, String moduleResourceDir, Path sourceRoot, Path livingRoot, Path legacyRoot,
			Path migrationRoot, List<Path> written) throws IOException {
		if (!Files.isRegularFile(srcPluginXml)) {
			return;
		}
		// A source plugin.xml that uses %-externalized strings is backed by a plugin.properties beside it; the
		// split must carry that localization file into every module that receives a slice of the plugin.xml,
		// else PDE flags "an entry for plugin.properties is required" and the % keys do not resolve.
		Path srcPluginProperties = resolveResource(sourceRoot, srcResourceDir, "plugin.properties");
		Document doc;
		try {
			doc = parseXml(srcPluginXml);
		} catch (Exception unparseable) {
			Path dest = resolveResource(legacyRoot, moduleResourceDir, "plugin.xml");
			copyFile(srcPluginXml, dest, written);
			shipPluginXml(dest, srcPluginProperties, written);
			return;
		}
		List<Element> living = new ArrayList<Element>();
		List<Element> legacy = new ArrayList<Element>();
		List<Element> migration = new ArrayList<Element>();
		String evolutionLocation = null;
		NodeList extensions = doc.getElementsByTagName("extension");
		for (int i = 0; i < extensions.getLength(); i++) {
			Element ext = (Element) extensions.item(i);
			String point = ext.getAttribute("point");
			if (point.endsWith("emodel_evolution")) {
				living.add(ext);
				if (evolutionLocation == null) {
					evolutionLocation = firstAttribute(ext, "location");
				}
			} else if (point.endsWith("emodel_migrator")) {
				migration.add(ext);
			} else if (point.endsWith("generated_package")) {
				// A generated_package must live in the bundle that CONTAINS its class, not wherever its uri
				// routes: after an adopt-keep, the living tip's unversioned class can share the frozen
				// version's uri, so uri-routing would push the tip's registration into legacy (a class not on
				// the legacy classpath). Route by the class's package — version-stamped => legacy, else living.
				Boolean legacyByClass = generatedPackageBelongsToLegacy(ext, basePackage);
				if (legacyByClass != null) {
					(legacyByClass ? legacy : living).add(ext);
				} else {
					String ns = firstAttribute(ext, "uri", "contentTypeIdentifier");
					(terminalNsUri != null && !terminalNsUri.isEmpty() && terminalNsUri.equals(ns) ? living : legacy)
							.add(ext);
				}
			} else {
				String ns = firstAttribute(ext, "uri", "contentTypeIdentifier");
				(terminalNsUri != null && !terminalNsUri.isEmpty() && terminalNsUri.equals(ns) ? living : legacy)
						.add(ext);
			}
		}
		if (livingRoot != null) {
			// Standard reactor: write the living slice into the generated model module.
			if (!living.isEmpty()) {
				Path dest = resolveResource(livingRoot, moduleResourceDir, "plugin.xml");
				writePluginXml(living, dest, written);
				shipPluginXml(dest, srcPluginProperties, written);
			}
		} else if (!legacy.isEmpty() || !migration.isEmpty()) {
			// Preserve mode: the original IS the living module. Rather than leave its plugin.xml untouched
			// (which would keep the migrator + frozen-version registrations that just moved to the sibling
			// projects — dangling class/resource references), rewrite it in place down to the living slice.
			// Its plugin.properties already ships with the original, so no carry is needed.
			writeLivingSliceInPlace(living, srcPluginXml, written);
		}
		if (!legacy.isEmpty()) {
			Path dest = resolveResource(legacyRoot, moduleResourceDir, "plugin.xml");
			writePluginXml(legacy, dest, written);
			shipPluginXml(dest, srcPluginProperties, written);
		}
		if (!migration.isEmpty()) {
			Path dest = resolveResource(migrationRoot, moduleResourceDir, "plugin.xml");
			writePluginXml(migration, dest, written);
			shipPluginXml(dest, srcPluginProperties, written);
		}
		if (livingRoot != null && evolutionLocation != null && !evolutionLocation.isEmpty()) {
			Path srcEvo = resolveResource(sourceRoot, srcResourceDir, evolutionLocation);
			if (Files.isRegularFile(srcEvo)) {
				copyFile(srcEvo, resolveResource(livingRoot, moduleResourceDir, evolutionLocation), written);
			}
		}
	}

	/**
	 * Whether a {@code generated_package} extension's {@code <package class>} names a <b>version-stamped</b>
	 * (frozen, legacy-bound) generated class rather than the living tip's class. Returns {@code true} for
	 * legacy, {@code false} for living, and {@code null} when the class is not under {@code basePackage} (a
	 * foreign registration the caller should route by uri instead). The first package segment under
	 * {@code basePackage} is classified with the same {@link #isVersionStamped} rule the code split uses.
	 */
	private static Boolean generatedPackageBelongsToLegacy(Element ext, String basePackage) {
		String cls = firstAttribute(ext, "class");
		if (cls == null || basePackage == null || basePackage.isEmpty() || !cls.startsWith(basePackage + ".")) {
			return null;
		}
		String rest = cls.substring(basePackage.length() + 1);
		int dot = rest.indexOf('.');
		String firstSegment = dot < 0 ? rest : rest.substring(0, dot);
		return isVersionStamped(firstSegment);
	}

	/** The first non-empty value of any of {@code attrs} on any descendant element of {@code ext}, or null. */
	private static String firstAttribute(Element ext, String... attrs) {
		NodeList all = ext.getElementsByTagName("*");
		for (int i = 0; i < all.getLength(); i++) {
			Element e = (Element) all.item(i);
			for (String attr : attrs) {
				String v = e.getAttribute(attr);
				if (v != null && !v.isEmpty()) {
					return v;
				}
			}
		}
		return null;
	}

	/**
	 * Ships a just-written module {@code plugin.xml} (and, when the source bundle is localized, its
	 * {@code plugin.properties}) with its bundle. For a native-PDE bundle (its {@code plugin.xml} sits at the
	 * bundle root, beside {@code build.properties}) it adds both to {@code bin.includes}; for Maven/Tycho
	 * (the files live under {@code src/main/resources}, which has no {@code build.properties}) they ship via
	 * the resources copy, so only the file copy matters. Carrying {@code plugin.properties} keeps a
	 * {@code plugin.xml} that uses {@code %}-externalized strings resolvable — else PDE flags "an entry for
	 * plugin.properties is required in bin.includes" and the keys do not resolve at runtime.
	 */
	private static void shipPluginXml(Path pluginXml, Path srcPluginProperties, List<Path> written)
			throws IOException {
		if (pluginXml != null && pluginXml.getParent() != null && srcPluginProperties != null
				&& Files.isRegularFile(srcPluginProperties)) {
			copyFile(srcPluginProperties, pluginXml.getParent().resolve("plugin.properties"), written);
		}
		// bin.includes for the plugin.xml/plugin.properties is applied by the post-pass in extract(), AFTER the
		// module build.properties is written (splitPluginXml runs before it, so an edit here would no-op).
	}

	/**
	 * Adds a module's {@code plugin.xml} (and its {@code plugin.properties}, if carried) to that module's
	 * {@code bin.includes}. Run after the module envelopes are written, so the {@code build.properties} the
	 * edit targets exists. A no-op for a module with no {@code plugin.xml}, and for Maven/Tycho (no
	 * bundle-root {@code build.properties}).
	 */
	private static void wirePluginResourcesIntoBinIncludes(Path moduleRoot, String moduleResourceDir)
			throws IOException {
		if (moduleRoot == null) {
			return;
		}
		Path pluginXml = resolveResource(moduleRoot, moduleResourceDir, "plugin.xml");
		if (!Files.isRegularFile(pluginXml)) {
			return;
		}
		List<String> entries = new ArrayList<String>();
		entries.add("plugin.xml");
		if (Files.isRegularFile(pluginXml.getParent().resolve("plugin.properties"))) {
			entries.add("plugin.properties");
		}
		BuildPropertiesEngine.ensureBinIncludes(pluginXml.getParent().resolve("build.properties"), entries);
	}

	/**
	 * Writes a {@code plugin.xml} carrying {@code extensions} (imported from their source doc), or nothing when
	 * the list is empty. The framework-managed extensions are re-rendered canonically through the {@link
	 * PluginXmlModel}/{@link PluginXmlRenderer} projection — the same shape {@code EvolutionWiringEngine}
	 * produces, so a split bundle and a later freeze-and-bump edit format the file identically — while any
	 * foreign extension the source carried is preserved. The routed elements are first serialized to a
	 * plugin.xml (which keeps foreign content and the clean header), then {@link PluginXmlRenderer#reconcile}
	 * canonicalizes only the managed points.
	 */
	private static void writePluginXml(List<Element> extensions, Path dest, List<Path> written) throws IOException {
		if (extensions.isEmpty()) {
			return;
		}
		try {
			String serialized = serializeToPluginXml(extensions);
			String content = PluginXmlRenderer.reconcile(serialized, PluginXmlModel.parse(serialized));
			Files.createDirectories(dest.getParent());
			Files.write(dest, content.getBytes(StandardCharsets.UTF_8));
			written.add(dest.toAbsolutePath());
		} catch (Exception e) {
			throw new IOException("could not write " + dest + ": " + e.getMessage(), e);
		}
	}

	/** Serializes {@code extensions} (managed + foreign) into a plugin.xml string, header included. */
	private static String serializeToPluginXml(List<Element> extensions) throws Exception {
		Document out = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
		Element plugin = out.createElement("plugin");
		out.appendChild(plugin);
		for (Element ext : extensions) {
			plugin.appendChild(out.importNode(ext, true));
		}
		// The imported extensions carry the SOURCE file's indentation as whitespace-only text nodes; left in,
		// the indenting transformer re-indents on top of them and the file accumulates blank/space-only lines.
		// Strip them so the transformer produces clean, single-spaced indentation.
		stripWhitespaceOnlyTextNodes(plugin);
		Transformer transformer = TransformerFactory.newInstance().newTransformer();
		// Serialize only the <plugin> body; write the declaration + eclipse PI by hand so the header matches
		// the projection's skeleton (each on its own line) rather than the transformer's run-together form.
		transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
		transformer.setOutputProperty(OutputKeys.INDENT, "yes");
		transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "3");
		java.io.StringWriter body = new java.io.StringWriter();
		transformer.transform(new DOMSource(plugin), new StreamResult(body));
		// The JDK transformer emits the platform line separator (CRLF on Windows), while the hand-written
		// header and PluginXmlRenderer both work in '\n'. Left mixed, a blank line serialized as "\r\n"
		// becomes a lone "\r" — a space-only line — when the file is later split on '\n'. Normalize to LF so
		// plugin.xml is byte-identical on every platform (matching the projection skeleton and Eclipse's own).
		String bodyText = body.toString().replace("\r\n", "\n").replace("\r", "\n");
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n"
				+ (bodyText.endsWith("\n") ? bodyText : bodyText + "\n");
	}

	/**
	 * Preserve-mode clean-up: rewrite the original project's {@code plugin.xml} in place to only the living
	 * slice, so the migrator + frozen-version registrations that moved to the sibling projects no longer
	 * dangle in the living bundle. When the living slice is empty (everything moved out), an empty
	 * {@code <plugin/>} replaces the old content rather than leaving the moved extensions behind.
	 */
	private static void writeLivingSliceInPlace(List<Element> living, Path srcPluginXml, List<Path> written)
			throws IOException {
		if (!living.isEmpty()) {
			writePluginXml(living, srcPluginXml, written);
		} else {
			writeString(srcPluginXml,
					"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n</plugin>\n",
					written);
		}
	}

	/** Removes whitespace-only text nodes (the source's indentation) recursively, so re-indentation is clean. */
	private static void stripWhitespaceOnlyTextNodes(Node node) {
		NodeList children = node.getChildNodes();
		for (int i = children.getLength() - 1; i >= 0; i--) {
			Node child = children.item(i);
			if (child.getNodeType() == Node.TEXT_NODE && child.getNodeValue().trim().isEmpty()) {
				node.removeChild(child);
			} else if (child.getNodeType() == Node.ELEMENT_NODE) {
				stripWhitespaceOnlyTextNodes(child);
			}
		}
	}

	/** The root EPackage nsURI of an Ecore, or null when it cannot be read. */
	private static String readNsUri(Path ecore) {
		try {
			return parseXml(ecore).getDocumentElement().getAttribute("nsURI");
		} catch (Exception e) {
			return null;
		}
	}

	private static Document parseXml(Path file) throws Exception {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		factory.setNamespaceAware(false);
		return factory.newDocumentBuilder().parse(file.toFile());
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

	/**
	 * Re-stamps every frozen {@code .genmodel} under {@code legacyHostDir} to emit into the legacy bundle: its
	 * {@code modelDirectory} to {@code eclipseModelDir} ({@code /<legacyProject>/<sourceFolder>}) and its {@code
	 * modelPluginID} to {@code pluginId}. The snapshots were frozen with a {@code modelDirectory} pointing at the
	 * project the freeze ran in — for the common freeze-in-place-then-split flow, that is the living project — so
	 * without this, a later Generate Model Code would land the frozen legacy types in the living project. Only the
	 * two routing attributes change; the {@link GenmodelRenderer#reconcile targeted edit} preserves everything else
	 * (frozen gen-package renames, foreignModel refs). Idempotent — restamping an already-legacy genmodel is a no-op.
	 */
	private static void restampFrozenGenmodels(Path legacyHostDir, String eclipseModelDir, String pluginId)
			throws IOException {
		if (!Files.isDirectory(legacyHostDir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(legacyHostDir)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (!Files.isRegularFile(p) || !p.getFileName().toString().endsWith(".genmodel")) {
					continue;
				}
				String xml = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
				String restamped = GenmodelRenderer.reconcile(xml,
						new GenmodelModel(java.util.Map.of(), eclipseModelDir, pluginId, null));
				if (!restamped.equals(xml)) {
					Files.write(p, restamped.getBytes(StandardCharsets.UTF_8));
				}
			}
		}
	}

	/**
	 * Copies a Java package tree from {@code src} to {@code dst}, rewriting the migration sub-package prefixes
	 * ({@code <fromBase>.upgrade} → {@code <toBase>.upgrade}, and likewise for the other {@link
	 * #MIGRATION_PACKAGES}) in every {@code .java} file — so the copied copiers/migrators/builder move to the
	 * migration bundle's own package (native PDE) without splitting {@code fromBase} with the living project.
	 * References to the generated model types (which live under {@code fromBase.<model>} in the living/legacy
	 * bundles) are untouched — only the migration sub-packages are renamed. Non-Java files are copied verbatim.
	 */
	private static void copyTreeRepackaged(Path src, Path dst, String fromBase, String toBase, List<Path> written)
			throws IOException {
		if (!Files.isDirectory(src)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(src)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (!Files.isRegularFile(p)) {
					continue;
				}
				Path dest = dst.resolve(src.relativize(p).toString());
				if (p.getFileName().toString().endsWith(".java")) {
					String java = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
					writeString(dest, repackageMigrationRefs(java, fromBase, toBase), written);
				} else {
					copyFile(p, dest, written);
				}
			}
		}
	}

	/** Rewrites the migration sub-package prefixes in {@code text} — {@code <fromBase>.<sub>} to {@code
	 *  <toBase>.<sub>} for each migration sub-package — leaving all other references (generated model types) as-is. */
	private static String repackageMigrationRefs(String text, String fromBase, String toBase) {
		String result = text;
		for (String sub : MIGRATION_PACKAGES) {
			result = result.replace(fromBase + "." + sub, toBase + "." + sub);
		}
		return result;
	}

	/** Applies {@link #repackageMigrationRefs} to an existing file (e.g. the migration {@code plugin.xml}); no-op if absent. */
	private static void repackageJavaRefsInFile(Path file, String fromBase, String toBase) throws IOException {
		if (!Files.isRegularFile(file)) {
			return;
		}
		String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
		String rewritten = repackageMigrationRefs(content, fromBase, toBase);
		if (!rewritten.equals(content)) {
			Files.write(file, rewritten.getBytes(StandardCharsets.UTF_8));
		}
	}

	/** Recursively deletes {@code dir} (files then directories, deepest first); no-op if absent. */
	private static void deleteRecursively(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			for (Path p : (Iterable<Path>) walk.sorted(java.util.Comparator.reverseOrder())::iterator) {
				Files.delete(p);
			}
		}
	}

	private static void copyFile(Path src, Path dst, List<Path> written) throws IOException {
		Files.createDirectories(dst.getParent());
		// Overwrite an existing destination rather than throwing FileAlreadyExistsException. The generated
		// modules are derived artifacts written under targetRoot, and the engine's writeString already
		// overwrites — so a re-run (e.g. re-splitting after deleting the generated projects from the workspace
		// but not their on-disk folders, common with the native-PDE workspace-root layout) regenerates the
		// split idempotently instead of crashing on the first frozen Ecore already present on disk.
		Files.copy(src, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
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
