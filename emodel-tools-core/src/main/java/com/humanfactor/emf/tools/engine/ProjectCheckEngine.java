package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.GenmodelDiscovery;
import com.humanfactor.emf.tools.project.ModelDiscovery;
import com.humanfactor.emf.tools.project.ModelIntrospector;
import com.humanfactor.emf.tools.project.ProjectLayout;
import com.humanfactor.emf.tools.project.SplitLayout;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineageIdentity;
import com.humanfactor.emf.tools.model.LineageImporter;
import com.humanfactor.emf.tools.render.BundleLayout;
import com.humanfactor.emf.tools.render.ProjectReconcile;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.scaffold.RuntimeAdapterScaffold;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Runs the EModel checks for a project and returns typed {@link Finding}s — the UI-agnostic core the
 * Eclipse {@code EModelBuilder} maps to Problem markers (and a headless caller could print). It
 * composes {@link LineageIntegrityEngine} (with the brown-field baseline exemption),
 * {@link LineageStatusEngine} (per-step migrator/coverage/stub), and the brown-field
 * version-free-baseline hint, then applies the per-check severity overrides from {@link EModelSettings}
 * ({@code severity.<category>}). JDK-only and {@code Path}-based.
 */
public final class ProjectCheckEngine {

	public enum Severity {
		ERROR, WARNING, INFO
	}

	/** Categories, also the {@code severity.<category>} settings suffix. */
	public static final String CAT_LINEAGE = "lineage";
	public static final String CAT_MISSING_MIGRATOR = "missing-migrator";
	public static final String CAT_COVERAGE = "coverage";
	public static final String CAT_STUB = "stub";
	public static final String CAT_BASELINE = "baseline";
	public static final String CAT_EVOLUTION = "evolution-resource";
	public static final String CAT_MISSING_TEST = "missing-test";
	public static final String CAT_TERMINAL_URI = "terminal-uri";
	public static final String CAT_RUNTIME_ADAPTER = "runtime-adapter";
	/** The project's framework-managed artifacts (plugin.xml / MANIFEST.MF / build.properties) drift from canonical. */
	public static final String CAT_ARTIFACT_DRIFT = "artifact-drift";
	/** A disk-dependent model invariant: a generated tip's {@code generated_package} class has no {@code .java} on disk. */
	public static final String CAT_GENERATED_CODE = "generated-code";
	/** A disk-dependent model invariant: a registered version's corpus ecore is missing, or its nsURI drifted from its version. */
	public static final String CAT_CORPUS = "corpus-integrity";
	/** The evolution overlay sets a save option the genmodel's generated {@code Resource} owns — it overrides it during migration. */
	public static final String CAT_RESOURCE_OPTIONS = "resource-options";
	/** A living {@code @generated NOT} customization is not carried into a frozen version's regenerated code. */
	public static final String CAT_FROZEN_CUSTOMIZATION = "frozen-customization";

	/**
	 * Every check category, in a stable display order. The {@code severity.<category>} setting (or the
	 * equivalent workspace preference) tunes each one; {@code ignore} disables it. Exposed so UIs can
	 * enumerate the checks without re-listing the constants.
	 */
	public static final List<String> CATEGORIES = java.util.Collections.unmodifiableList(java.util.Arrays.asList(
			CAT_LINEAGE, CAT_MISSING_MIGRATOR, CAT_COVERAGE, CAT_STUB, CAT_BASELINE, CAT_EVOLUTION, CAT_MISSING_TEST,
			CAT_TERMINAL_URI, CAT_RUNTIME_ADAPTER, CAT_ARTIFACT_DRIFT, CAT_GENERATED_CODE, CAT_CORPUS,
			CAT_RESOURCE_OPTIONS, CAT_FROZEN_CUSTOMIZATION));

	/** A single check result. {@code path} is project-relative (null = project-level). */
	public static final class Finding {
		private final String category;
		private final Severity severity;
		private final String path;
		private final String message;
		private final String copierPath;

		public Finding(String category, Severity severity, String path, String message) {
			this(category, severity, path, message, null);
		}

		public Finding(String category, Severity severity, String path, String message, String copierPath) {
			this.category = category;
			this.severity = severity;
			this.path = path;
			this.message = message;
			this.copierPath = copierPath;
		}

		public String getCategory() {
			return category;
		}

		public Severity getSeverity() {
			return severity;
		}

		/** The project-relative resource path to mark, or {@code null} for a project-level marker. */
		public String getPath() {
			return path;
		}

		public String getMessage() {
			return message;
		}

		/** Project-relative path of the step's copier (for the "open copier" quick-fix), or {@code null}. */
		public String getCopierPath() {
			return copierPath;
		}
	}

	/** The EMF GenModel EAnnotation source whose {@code body} detail holds an EOperation's generated implementation. */
	private static final String GENMODEL_ANNOTATION_SOURCE = "http://www.eclipse.org/emf/2002/GenModel";

	private ProjectCheckEngine() {
	}

	/**
	 * @param projectRoot the project's on-disk root.
	 * @param settings    the project's EModel settings (model constants + optional severity overrides).
	 * @return the findings, severity-overridden and with {@code ignore}d categories dropped. Empty when
	 *         the project is not an EModel project (no {@code modelName}/{@code basePackage}).
	 */
	public static List<Finding> check(Path projectRoot, EModelSettings settings) throws IOException {
		List<Finding> raw = new ArrayList<Finding>();
		String modelName = settings.get(EModelSettings.MODEL_NAME);
		String basePackage = settings.get(EModelSettings.BASE_PACKAGE);
		if (isBlank(modelName) || isBlank(basePackage)) {
			return raw;
		}
		String host = hostOf(settings);
		String base = SplitLayout.modelFileBaseName(settings);
		// Option B split: check the frozen versions in the legacy project against the copiers/migrators in the
		// migration project (redirect to those sibling roots). Otherwise detect the corpus/output dir on this
		// project, honoring the persisted setting else the PDE/Maven convention.
		// The corpus lives under the nsURI SEGMENT (packageId) — the model name green-field, but distinct for a
		// brown-field adopt — so scan/resolve it by segment, not model name.
		String segment = SplitLayout.corpusSegment(settings);
		Path modelDir = SplitLayout.corpusDirectory(projectRoot, settings, host);
		Path outputDir = SplitLayout.copierDirectory(projectRoot, settings, basePackage);

		List<String> versionStrings = ModelDiscovery.findVersions(modelDir, host, segment);
		List<Version> versions = new ArrayList<Version>();
		List<Path> ecores = new ArrayList<Path>();
		for (String v : versionStrings) {
			Path ecore = ModelDiscovery.findVersionEcore(modelDir, host, segment, v, base);
			if (ecore != null) {
				try {
					versions.add(Version.parse(v));
					ecores.add(ecore);
				} catch (ScaffoldException ignored) {
					// not a version — skip
				}
			}
		}

		// Artifact drift and the disk-dependent model invariants are independent of how many corpus versions
		// exist (both reconstruct the model from plugin.xml), so check them before the single-version early-out —
		// a one-version project can still have a drifted manifest or an ungenerated tip class.
		boolean maven = Files.isRegularFile(projectRoot.resolve("pom.xml"));
		checkArtifactDrift(projectRoot, settings, raw, maven);
		checkGeneratedCode(projectRoot, settings, basePackage, raw, maven);
		checkCorpusIntegrity(projectRoot, settings, host, segment, base, modelDir, versions, ecores, raw);
		checkResourceOptionReconciliation(projectRoot, settings, modelName, basePackage, outputDir, modelDir, raw);
		checkFrozenCodeCustomizations(projectRoot, settings, basePackage, raw);

		boolean keep = "keep".equalsIgnoreCase(settings.get(EModelSettings.NS_URI_STRATEGY));
		if (versions.size() < 2) {
			// Brown-field: an adopted Strategy-A baseline can't freeze-and-bump until it is versioned.
			if (keep && !isBlank(settings.get(EModelSettings.BASELINE_VERSION))) {
				raw.add(new Finding(CAT_BASELINE, Severity.INFO, null,
						"Version-free baseline (Strategy A): assign a version (Strategy B) to evolve past " + modelName
								+ " " + settings.get(EModelSettings.BASELINE_VERSION) + " (freeze-and-bump needs a "
								+ "versioned nsURI)."));
			}
			return applyOverrides(raw, settings);
		}

		String baselineNsUri = keep ? baselineNsUri(ecores.get(0)) : null;
		try {
			LineageIntegrityEngine.Report integrity = LineageIntegrityEngine.analyze(versions, ecores, basePackage,
					outputDir, baselineNsUri);
			for (LineageIntegrityEngine.Violation v : integrity.getViolations()) {
				raw.add(new Finding(CAT_LINEAGE, Severity.ERROR, null,
						"Lineage integrity (" + v.getCategory() + "): " + v.getMessage()));
			}

			LineageStatusEngine.Report status = LineageStatusEngine.analyze(modelName, versions, ecores, basePackage,
					outputDir);
			for (LineageStatusEngine.StepStatus step : status.getSteps()) {
				String targetEcore = relativize(projectRoot,
						ModelDiscovery.findVersionEcore(modelDir, host, segment, step.getTo(), base));
				String copierPath = copierPath(projectRoot, outputDir, basePackage, modelName, step.getFrom());
				String label = step.getFrom() + " -> " + step.getTo();
				if (!step.isMigratorExists() || !step.isCopierExists()) {
					raw.add(new Finding(CAT_MISSING_MIGRATOR, Severity.WARNING, targetEcore,
							"Step " + label + ": no " + (step.isCopierExists() ? "migrator" : "copier") + "."));
				}
				if (step.getUnaddressed() > 0) {
					raw.add(new Finding(CAT_COVERAGE, Severity.WARNING, targetEcore,
							"Step " + label + ": " + step.getUnaddressed() + " change(s) unaddressed by the copier.",
							copierPath));
				}
				if (step.hasStubs()) {
					raw.add(new Finding(CAT_STUB, Severity.INFO, targetEcore,
							"Step " + label + ": copier has unimplemented TODO hooks.", copierPath));
				}
				if (step.isMigratorExists() && step.isCopierExists()) {
					Path testFile = MigrationTestGenerator.functionalTestPath(projectRoot.resolve("src/test/java"),
							basePackage, modelName, Version.parse(step.getFrom()), Version.parse(step.getTo()));
					if (!Files.isRegularFile(testFile)) {
						raw.add(new Finding(CAT_MISSING_TEST, Severity.INFO, targetEcore,
								"Step " + label + ": no migration test — generate one (new-migration-test).", copierPath));
					}
				}
			}
		} catch (ScaffoldException e) {
			raw.add(new Finding(CAT_LINEAGE, Severity.ERROR, null, "Check failed: " + e.getMessage()));
		}

		// A hint pointing at a Maven goal only helps a Maven project; a standard EMF/PDE plug-in has no
		// pom.xml and drives Cambium from the Eclipse wizards, so tailor the "how to fix" text to match
		// (maven computed above, for the artifact-drift check that runs before the single-version early-out).
		checkEvolutionResource(projectRoot, versions, ecores, raw, maven);
		checkTerminalUri(projectRoot, ecores, raw, maven);
		checkRuntimeAdapter(outputDir, basePackage, modelName, raw, maven);
		return applyOverrides(raw, settings);
	}

	/**
	 * Flags (WARNING) a project whose framework-managed artifacts ({@code plugin.xml}, {@code MANIFEST.MF},
	 * {@code build.properties}) have drifted from the canonical projection of its model — a missing framework
	 * {@code Require-Bundle}, a {@code bin.includes} that would not ship the corpus, a non-canonical {@code
	 * plugin.xml}. It reconciles the project's own bundle read-only via {@link ProjectReconcile#forProjectBundle}
	 * (nothing is written) and, when the plan is not clean, reports one finding whose reconcile quick-fix applies
	 * it. The builder re-runs this on every build, so the marker <b>self-clears</b> once the reconcile is applied.
	 * A project with no reconstructable model (no {@code plugin.xml} registrations yet) is simply not checked.
	 */
	private static void checkArtifactDrift(Path projectRoot, EModelSettings settings, List<Finding> raw,
			boolean maven) {
		ProjectReconcile plan;
		try {
			plan = ProjectReconcile.forProjectBundle(projectRoot, settings);
		} catch (Exception e) {
			// No reconstructable model, or an unreadable artifact — a drift check is advisory, never fatal.
			return;
		}
		if (plan.isClean()) {
			return;
		}
		String how = maven ? "Run the reconcile quick-fix (or mvn emodel:reconcile)"
				: "Run the reconcile quick-fix";
		raw.add(new Finding(CAT_ARTIFACT_DRIFT, Severity.WARNING, null,
				"Framework-managed artifacts have drifted from the model (plugin.xml / MANIFEST.MF / "
						+ "build.properties). " + how + " to bring them back to canonical form."));
	}

	/**
	 * Flags (WARNING) two disk-dependent model invariants the {@code LineageDoctor} names but leaves to a
	 * filesystem-aware caller (§7), for <em>every</em> {@link Lineage.Kind#GENERATED} version the project's {@code
	 * plugin.xml} registers (the tip for a single project, the frozen snapshots for a legacy sibling; a dynamic
	 * {@code .ecore}-only version has no class):
	 * <ul>
	 * <li><b>the class exists</b> — the {@code generated_package} class has a {@code .java} on disk; missing, it
	 *     is the opaque runtime {@code ClassNotFoundException} at the registry scan (you added or froze a
	 *     generated version but did not regenerate its model code);</li>
	 * <li><b>its nsURI is fresh</b> — the generated {@code eNS_URI} constant matches the version the model
	 *     registers the class under. A freeze-and-bump advances the living {@code .ecore}'s nsURI, but the
	 *     generated code is stale until regenerated, so it still declares the <em>old</em> nsURI; left stale it
	 *     registers under that nsURI and collides with the frozen package that owns it — the opaque {@code
	 *     ClassCastException} at the runtime scan (a frozen {@code EXTLibraryFactory} handed the living factory).</li>
	 * </ul>
	 * To avoid a false positive on a project whose source layout it cannot pin down, it looks for each class under
	 * the detected source root <em>and</em> the common conventions ({@code src}, {@code src-gen}, {@code
	 * src/main/java}). Both self-clear once the model code is (re)generated.
	 */
	private static void checkGeneratedCode(Path projectRoot, EModelSettings settings, String basePackage,
			List<Finding> raw, boolean maven) {
		Lineage lineage;
		try {
			EModelProjectSpec.PackagingStyle packaging = SplitLayout.isNativePde(settings)
					? EModelProjectSpec.PackagingStyle.PDE : EModelProjectSpec.PackagingStyle.MAVEN;
			Path pluginXml = BundleLayout.of(packaging).pluginXml(projectRoot);
			if (!Files.isRegularFile(pluginXml)) {
				return;
			}
			// Use the identity from settings, so a legacy sibling's plugin.xml (frozen packages only, no living
			// tip / terminal to name the model from) still reconstructs — the living project's does either way.
			LineageIdentity identity = LineageIdentity.builder()
					.modelName(settings.get(EModelSettings.MODEL_NAME))
					.basePackage(basePackage)
					.segment(SplitLayout.corpusSegment(settings))
					.migrationBasePackage(SplitLayout.migrationBasePackage(settings))
					.build();
			lineage = LineageImporter.fromSingleProject(identity,
					new String(Files.readAllBytes(pluginXml), java.nio.charset.StandardCharsets.UTF_8));
		} catch (Exception e) {
			return; // no reconstructable model — a disk-invariant check is advisory, never fatal
		}
		List<String> sourceRoots = new ArrayList<String>();
		sourceRoots.add(ProjectLayout.detectOutputDirectory(projectRoot, basePackage,
				settings.get(EModelSettings.OUTPUT_DIRECTORY)));
		for (String convention : new String[] { "src", "src-gen", "src/main/java" }) {
			if (!sourceRoots.contains(convention)) {
				sourceRoots.add(convention);
			}
		}
		String fix = maven ? "Generate Model Code (or mvn emodel:generate-all)" : "Generate Model Code";
		for (Lineage.ModelVersion v : lineage.versions()) {
			if (v.kind() != Lineage.Kind.GENERATED) {
				continue; // only a generated version has a class that must resolve on disk
			}
			String fqn = lineage.generatedClassFqn(v);
			Path classFile = resolveClassFile(projectRoot, sourceRoots, fqn);
			if (classFile == null) {
				String which = v.status() == Lineage.Status.LIVING ? "The generated tip " : "The frozen generated version ";
				raw.add(new Finding(CAT_GENERATED_CODE, Severity.WARNING, null,
						which + v.number() + " registers " + fqn + " but its .java is not on disk — run " + fix
								+ " so the generated_package class resolves at the runtime registry scan."));
				continue;
			}
			// The class exists — but if its generated eNS_URI constant has drifted from the version it is
			// registered under (the living code was not regenerated after a bump), the running package registers
			// under the stale uri and collides with the frozen package that legitimately owns it — the opaque
			// ClassCastException at the registry scan. Read the constant and flag the mismatch before that.
			String declared = generatedNsUriOf(classFile);
			String expected = lineage.nsUri(v.number());
			if (declared != null && expected != null && !declared.equals(expected)) {
				raw.add(new Finding(CAT_GENERATED_CODE, Severity.WARNING, null,
						fqn + " is generated at eNS_URI " + declared + " but the model registers version " + v.number()
								+ " at " + expected + " — the generated code is stale (regenerate it: " + fix + "). "
								+ "Left stale, it registers under the wrong nsURI and collides with the package that "
								+ "owns it (a ClassCastException at the runtime scan)."));
			}
		}
	}

	/** {@code fqn}'s {@code .java} under the first of {@code sourceRoots} that has it (relative to {@code projectRoot}), or {@code null}. */
	private static Path resolveClassFile(Path projectRoot, List<String> sourceRoots, String fqn) {
		String rel = fqn.replace('.', '/') + ".java";
		for (String root : sourceRoots) {
			Path file = projectRoot.resolve(root).resolve(rel);
			if (Files.isRegularFile(file)) {
				return file;
			}
		}
		return null;
	}

	/** The {@code eNS_URI} string constant declared in a generated {@code <Prefix>Package} source, or {@code null} if absent/unreadable. */
	private static String generatedNsUriOf(Path packageJava) {
		try {
			String src = new String(Files.readAllBytes(packageJava), java.nio.charset.StandardCharsets.UTF_8);
			java.util.regex.Matcher m = java.util.regex.Pattern
					.compile("eNS_URI\\s*=\\s*\"([^\"]*)\"").matcher(src);
			return m.find() ? m.group(1) : null;
		} catch (IOException e) {
			return null; // unreadable — a stale-code check is advisory, never fatal
		}
	}

	/**
	 * The disk-dependent invariants that a bundle's own {@code plugin.xml} implies, for a caller checking a bundle
	 * at {@code projectRoot} on its own terms (the split legacy/migration siblings, which the per-project Eclipse
	 * builder visits but which are not EModel-natured). It runs the {@code generated-code} check — every generated
	 * version the bundle registers has its {@code .java} — against the bundle's own source; a migration bundle
	 * (migrators only, no generated packages) has nothing to reconstruct and yields no findings. Corpus-integrity
	 * is intentionally not re-run here: the living project's {@link #check} already reaches the legacy corpus
	 * through {@code LEGACY_MODEL_DIRECTORY}, so running it per-sibling would double-report. Honors the {@code
	 * severity.<category>} overrides.
	 */
	public static List<Finding> checkSiblingBundle(Path projectRoot, EModelSettings settings) throws IOException {
		return checkSiblingBundle(projectRoot, null, settings);
	}

	/**
	 * As {@link #checkSiblingBundle(Path, EModelSettings)}, but also runs the cross-project
	 * {@code frozen-customization} check when a {@code livingProjectRoot} is supplied: a split's frozen code was
	 * extracted to the legacy sibling, so its missing living {@code @generated NOT} customizations can only be
	 * found by comparing the sibling's frozen twins against the living project they were frozen from. The migration
	 * sibling (copiers only, no frozen packages) yields nothing here. {@code livingProjectRoot} {@code null}
	 * (or equal to {@code projectRoot}) skips the cross-project pass — the co-located case is covered by
	 * {@link #check} on the living project itself.
	 */
	public static List<Finding> checkSiblingBundle(Path projectRoot, Path livingProjectRoot, EModelSettings settings)
			throws IOException {
		List<Finding> raw = new ArrayList<Finding>();
		String basePackage = settings.get(EModelSettings.BASE_PACKAGE);
		if (isBlank(settings.get(EModelSettings.MODEL_NAME)) || isBlank(basePackage)) {
			return raw;
		}
		boolean maven = Files.isRegularFile(projectRoot.resolve("pom.xml"));
		checkGeneratedCode(projectRoot, settings, basePackage, raw, maven);
		if (livingProjectRoot != null && !livingProjectRoot.equals(projectRoot)) {
			checkFrozenCodeCustomizationsAcross(livingProjectRoot, projectRoot, settings, basePackage, raw);
		}
		return applyOverrides(raw, settings);
	}

	/** The cross-project split variant of {@link #checkFrozenCodeCustomizations}: frozen twins in the legacy sibling vs the living model. */
	private static void checkFrozenCodeCustomizationsAcross(Path livingProjectRoot, Path legacyProjectRoot,
			EModelSettings settings, String basePackage, List<Finding> raw) {
		try {
			// Anchor the findings on the legacy sibling (where the frozen code + copy fix live), but classify against
			// the living project's model (where the EOperations + the move-to-model fix live).
			reportFrozenGaps(legacyProjectRoot, livingTipEcore(livingProjectRoot, settings),
					FrozenCodeCustomizationEngine.detectAcrossProjects(livingProjectRoot, legacyProjectRoot, basePackage,
							settings.get(EModelSettings.OUTPUT_DIRECTORY)),
					raw);
		} catch (Exception ignored) {
			// advisory check; never fail the whole run over it
		}
	}

	/**
	 * Flags (WARNING) the remaining disk-dependent model invariants the {@code LineageDoctor} names but leaves to
	 * a filesystem-aware caller (§7), reconstructing the model from the project's {@code plugin.xml}:
	 * <ul>
	 * <li><b>a frozen version's corpus exists</b> — every non-tip version the {@code plugin.xml} registers has its
	 *     frozen corpus ecore on disk; a registration with no ecore is a dangling package the runtime cannot load
	 *     (a stale registration, or an un-frozen snapshot);</li>
	 * <li><b>the living nsURI matches its Ecore</b> — every discovered corpus ecore declares the nsURI its filed
	 *     version implies; an ecore whose internal nsURI drifted from its version (hand-edited, or a mis-frozen
	 *     snapshot) is registered under one uri but resolves under another.</li>
	 * </ul>
	 * A project with no reconstructable model is not checked; both self-clear once the corpus is consistent.
	 */
	private static void checkCorpusIntegrity(Path projectRoot, EModelSettings settings, String host, String segment,
			String base, Path modelDir, List<Version> versions, List<Path> ecores, List<Finding> raw)
			throws IOException {
		Lineage lineage;
		try {
			EModelProjectSpec.PackagingStyle packaging = SplitLayout.isNativePde(settings)
					? EModelProjectSpec.PackagingStyle.PDE : EModelProjectSpec.PackagingStyle.MAVEN;
			lineage = LineageImporter.fromSingleProject(BundleLayout.of(packaging).pluginXml(projectRoot));
		} catch (Exception e) {
			return; // no reconstructable model — advisory, never fatal
		}
		// Every registered frozen (non-tip) version must have its corpus ecore on disk.
		for (Lineage.ModelVersion v : lineage.versions()) {
			if (v.status() == Lineage.Status.LIVING) {
				continue; // the tip's living ecore is flat/edited; its terminal uri is covered by checkTerminalUri
			}
			if (ModelDiscovery.findVersionEcore(modelDir, host, segment, v.number().toString(), base) == null) {
				raw.add(new Finding(CAT_CORPUS, Severity.WARNING, null,
						"Version " + v.number() + " is registered in plugin.xml but has no frozen corpus ecore under "
								+ "model/" + host + "/" + segment + "/" + v.number()
								+ " — the runtime cannot load it (re-freeze the snapshot, or remove the stale "
								+ "registration)."));
			}
		}
		// Every discovered corpus ecore must declare the nsURI its filed version implies (the living Ecore match).
		for (int i = 0; i < versions.size() && i < ecores.size(); i++) {
			String actual = nsUriOf(ecores.get(i));
			String expected = lineage.nsUri(versions.get(i));
			if (actual != null && expected != null && !actual.equals(expected)) {
				raw.add(new Finding(CAT_CORPUS, Severity.WARNING, relativize(projectRoot, ecores.get(i)),
						"The corpus ecore for " + versions.get(i) + " declares nsURI " + actual + " but the model "
								+ "registers " + expected + " — its nsURI drifted from its version (re-freeze the "
								+ "snapshot, or fix the ecore's nsURI)."));
			}
		}
	}

	/**
	 * Flags (INFO) the reconcile tension between a genmodel-generated {@code Resource} and the evolution overlay.
	 * When the genmodel's {@code resource} type is Basic/XML/XMI, EMF generates a {@code <Model>ResourceImpl}
	 * whose {@code getDefaultSaveOptions()} the developer may customise (encoding, line width, …). At migration
	 * those apply as the base — but the overlay's {@code saveOptions()} are layered on top and <b>win</b>, so a
	 * save option set in the overlay silently overrides the generated Resource. Fresh adoptions of such a model
	 * now defer save options to the Resource (see {@code AdoptionScaffold}); this catches the ones that don't —
	 * an overlay generated before that, or hand-edited to set a save option — so the developer can decide whether
	 * the override is intended. Advisory only: a deliberate migration-time override is legitimate.
	 */
	private static void checkResourceOptionReconciliation(Path projectRoot, EModelSettings settings, String modelName,
			String basePackage, Path outputDir, Path modelDir, List<Finding> raw) {
		try {
			// Only relevant when the genmodel actually generates a Resource that owns the save options.
			boolean generatesResource = false;
			for (Path genmodel : GenmodelDiscovery.findGenmodels(projectRoot, settings)) {
				if (GenmodelDiscovery.generatesResourceClasses(genmodel)) {
					generatesResource = true;
					break;
				}
			}
			if (!generatesResource) {
				return;
			}
			Path overlay = outputDir.resolve((basePackage + ".builder").replace('.', '/'))
					.resolve(AdoptionScaffold.evolutionOverlayClassName(modelName) + ".java");
			if (!Files.isRegularFile(overlay)) {
				return;
			}
			String src = new String(Files.readAllBytes(overlay), java.nio.charset.StandardCharsets.UTF_8);
			// The generated overlay names a SaveOptionKeyType constant only inside saveOptions() (its saveOptionKeys()
			// copies the framework default vocabulary by reference), so this is the "the overlay sets a save option"
			// signal — the case that overrides the generated <Model>ResourceImpl during migration.
			if (src.contains("SaveOptionKeyType.OPTION_")) {
				raw.add(new Finding(CAT_RESOURCE_OPTIONS, Severity.INFO,
						relativize(projectRoot, overlay),
						"The genmodel generates " + modelName + "ResourceImpl, which owns the save options via its "
								+ "getDefaultSaveOptions(); but this overlay's saveOptions() also sets one, which overrides "
								+ "the generated Resource during migration. Remove it from saveOptions() to defer to "
								+ modelName + "ResourceImpl, or keep it to override that Resource intentionally."));
			}
		} catch (Exception ignored) {
			// advisory check; never fail the whole run over it
		}
	}

	/**
	 * Flags (INFO), <b>one finding per frozen version</b>, the living {@code @generated NOT} customizations that a
	 * freeze-and-bump's regenerated frozen code does not carry. When the developer hand-edits a living
	 * {@code <Prefix>Impl} method (an overridden operation, a derived getter) and marks it {@code @generated NOT},
	 * the frozen twin package a snapshot regenerates ({@code library} → {@code library230}) is plain
	 * {@code @generated} — the customization is silently absent, and a migrator that casts to the frozen class and
	 * relies on it compiles against stock behaviour. Rather than emit <i>#customizations × #versions</i> markers,
	 * {@link FrozenCodeCustomizationEngine#detect} aggregates to one {@link FrozenCodeCustomizationEngine.FrozenGap}
	 * per frozen root; each becomes a single finding listing that version's missing members, whose quick-fix copies
	 * them across (kept {@code @generated NOT}). Advisory: a customization the migrator never needs is harmless.
	 * A project with no frozen roots co-located under its generated source (not yet frozen, or a split whose frozen
	 * code lives in a sibling project) yields nothing.
	 */
	private static void checkFrozenCodeCustomizations(Path projectRoot, EModelSettings settings, String basePackage,
			List<Finding> raw) {
		try {
			// The frozen twins live beside the living code in one source root; detectInProject takes the first
			// productive root, so a stray convention dir can't double-report.
			reportFrozenGaps(projectRoot, livingTipEcore(projectRoot, settings),
					FrozenCodeCustomizationEngine.detectInProject(projectRoot, basePackage,
							settings.get(EModelSettings.OUTPUT_DIRECTORY)),
					raw);
		} catch (Exception ignored) {
			// advisory check; never fail the whole run over it
		}
	}

	/**
	 * Classifies each gap's missing members against the living model's {@code EOperation}s (so the message can name
	 * the operation ones, whose durable fix is the model), and reports one finding per gap anchored on {@code
	 * anchorRoot}.
	 */
	private static void reportFrozenGaps(Path anchorRoot, Path livingEcore,
			List<FrozenCodeCustomizationEngine.FrozenGap> gaps, List<Finding> raw) {
		java.util.Set<String> operationKeys = FrozenCodeCustomizationEngine.eOperationKeys(livingEcore);
		for (FrozenCodeCustomizationEngine.FrozenGap gap : gaps) {
			FrozenCodeCustomizationEngine.tagEOperations(gap.getMissing(), operationKeys);
			raw.add(new Finding(CAT_FROZEN_CUSTOMIZATION, Severity.INFO,
					relativize(anchorRoot, gap.getFrozenRootDir()), frozenCustomizationMessage(gap)));
		}
	}

	/** The living model's tip {@code .ecore} under a project (for EOperation classification), or {@code null}. */
	private static Path livingTipEcore(Path projectRoot, EModelSettings settings) {
		try {
			String host = hostOf(settings);
			String segment = SplitLayout.corpusSegment(settings);
			Path modelDir = projectRoot.resolve(ProjectLayout.detectModelDirectory(projectRoot, host, segment,
					settings.get(EModelSettings.MODEL_DIRECTORY)));
			Path ecore = modelDir.resolve(SplitLayout.modelFileBaseName(settings) + ".ecore");
			return Files.isRegularFile(ecore) ? ecore : null;
		} catch (Exception e) {
			return null;
		}
	}

	/** The single aggregated marker message for one frozen version's missing customizations (member list capped). */
	private static String frozenCustomizationMessage(FrozenCodeCustomizationEngine.FrozenGap gap) {
		List<FrozenCodeCustomizationEngine.Customization> missing = gap.getMissing();
		int cap = 12;
		StringBuilder names = new StringBuilder();
		StringBuilder operations = new StringBuilder();
		for (int i = 0; i < missing.size(); i++) {
			FrozenCodeCustomizationEngine.Customization c = missing.get(i);
			if (i < cap) {
				names.append(names.length() > 0 ? ", " : "").append(c.label());
			}
			if (c.isEOperation()) {
				operations.append(operations.length() > 0 ? ", " : "").append(c.label());
			}
		}
		if (missing.size() > cap) {
			names.append(", and ").append(missing.size() - cap).append(" more");
		}
		String message = missing.size() + " living @generated NOT customization(s) are not carried into the frozen "
				+ "generated code " + gap.getFrozenRoot() + " (the freeze-and-bump snapshot regenerated it as plain "
				+ "@generated): " + names + ". A migrator that casts to a " + gap.getFrozenRoot() + " class and relies "
				+ "on one loses it — run the migrate-customizations quick-fix to copy them across (kept @generated NOT).";
		if (operations.length() > 0) {
			// The "Move operation bodies to the model" phrase is the signal the marker-resolution generator keys on
			// to offer the body-annotation quick-fix, so keep it verbatim.
			message += " Of these, " + operations + " implement EOperation(s), whose durable fix is the model: the "
					+ "'Move operation bodies to the model' quick-fix writes each body into its EOperation's genmodel "
					+ "'body' annotation (source " + GENMODEL_ANNOTATION_SOURCE + ") so every future freeze regenerates "
					+ "it. Forward-looking — re-freeze the already-frozen versions to carry it into their code.";
		}
		return message;
	}

	/**
	 * Flags (INFO) a project that is set up for evolution — its {@code <basePackage>.builder.<Model>EvolutionBuilder}
	 * has been generated — but has <b>not</b> generated the runtime adapter
	 * ({@code <basePackage>.runtime.<Model>Upgrade}). The facade is what the runtime upgrade-on-load path
	 * and the Write Evolution action load off the classpath, so its absence is the standing condition behind
	 * <i>"Facade class not found on the runtime classpath"</i>. Because the builder re-runs this check on
	 * every build, the marker <b>self-clears</b> once the adapter is generated — unlike an action-scoped
	 * marker, which would go stale. A project without the evolution builder is not yet set up for evolution
	 * and is not flagged. Non-fatal.
	 */
	private static void checkRuntimeAdapter(Path outputDir, String basePackage, String modelName, List<Finding> raw,
			boolean maven) {
		Path builder = outputDir.resolve((basePackage + ".builder").replace('.', '/'))
				.resolve(AdoptionScaffold.evolutionBuilderClassName(modelName) + ".java");
		Path facade = outputDir.resolve((basePackage + ".runtime").replace('.', '/'))
				.resolve(RuntimeAdapterScaffold.facadeClassName(modelName) + ".java");
		if (Files.isRegularFile(builder) && !Files.isRegularFile(facade)) {
			raw.add(new Finding(CAT_RUNTIME_ADAPTER, Severity.INFO, null,
					"No runtime adapter generated: " + basePackage + ".runtime."
							+ RuntimeAdapterScaffold.facadeClassName(modelName) + " is absent. Generate it ("
							+ (maven ? "emodel:generate-runtime"
									: "the Generate Runtime Adapter action, or the quick-fix on this marker")
							+ ") to enable runtime upgrade-on-load and Write Evolution."));
		}
	}

	/**
	 * If the project ships a {@code .evolution} snapshot (opt-in read-mode), flag it when it predates
	 * the authored lineage — a stale snapshot would make read-mode upgrade against an old lineage.
	 * An absent snapshot is not flagged (read-mode is opt-in). Any error here is non-fatal.
	 */
	private static void checkEvolutionResource(Path projectRoot, List<Version> versions, List<Path> ecores,
			List<Finding> raw, boolean maven) {
		try {
			Map<String, String> versionToNsUri = new LinkedHashMap<String, String>();
			for (int i = 0; i < versions.size(); i++) {
				try {
					versionToNsUri.put(versions.get(i).toString(), EvolutionResourceCheckEngine.readNsUri(ecores.get(i)));
				} catch (ScaffoldException ignored) {
					// unreadable ecore — skip this version
				}
			}
			if (versionToNsUri.isEmpty()) {
				return;
			}
			for (Path evolution : findEvolutionResources(projectRoot)) {
				EvolutionResourceCheckEngine.Report report = EvolutionResourceCheckEngine.check(evolution,
						versionToNsUri);
				if (report.isStale()) {
					String rel = relativize(projectRoot, evolution);
					for (String missing : report.getMissingVersions()) {
						raw.add(new Finding(CAT_EVOLUTION, Severity.WARNING, rel,
								"Evolution snapshot " + rel + " is stale: missing version " + missing
										+ ". Regenerate it (" + (maven ? "emodel:write-evolution"
												: "the Write Evolution action") + ")."));
					}
				}
			}
		} catch (IOException ignored) {
			// discovery/read error — a stale-snapshot check is advisory, never fail the whole check
		}
	}

	/** Every {@code *.evolution} file under the project (excluding build output), sorted for stability. */
	private static List<Path> findEvolutionResources(Path projectRoot) throws IOException {
		List<Path> found = new ArrayList<Path>();
		if (!Files.isDirectory(projectRoot)) {
			return found;
		}
		try (Stream<Path> walk = Files.walk(projectRoot)) {
			walk.filter(Files::isRegularFile)
					.filter(p -> p.getFileName().toString().endsWith(".evolution"))
					.filter(p -> {
						for (Path part : projectRoot.relativize(p)) {
							if (part.toString().equals("target") || part.toString().startsWith(".")) {
								return false;
							}
						}
						return true;
					})
					.sorted()
					.forEach(found::add);
		}
		return found;
	}

	/**
	 * For a project that registers migrators via {@code plugin.xml}, flags the {@code emodel_evolution}
	 * terminal {@code uri} when it lags the lineage — an older version than the newest Ecore's nsURI, or
	 * (for a project that ships a {@code .evolution} read-mode snapshot) missing entirely. A project with
	 * no {@code .evolution} file assembles its evolution from the scan or the generated builder — it has
	 * no terminal resource to keep in sync — so a merely-absent {@code emodel_evolution} is not flagged
	 * (e.g. the dynamic example, which registers migrators for the scan but ships no {@code .evolution}).
	 * Projects that don't register migrators at all are not flagged. Any error here is non-fatal.
	 */
	private static void checkTerminalUri(Path projectRoot, List<Path> ecores, List<Finding> raw, boolean maven) {
		if (ecores.isEmpty()) {
			return;
		}
		String terminalNsUri = nsUriOf(ecores.get(ecores.size() - 1));
		if (terminalNsUri == null) {
			return; // can't determine the lineage terminal (e.g. version-free nsURI) — nothing to compare
		}
		try {
			boolean readMode = !findEvolutionResources(projectRoot).isEmpty();
			for (Path pluginXml : findPluginXmls(projectRoot)) {
				String content = new String(Files.readAllBytes(pluginXml), java.nio.charset.StandardCharsets.UTF_8);
				if (!EvolutionWiringEngine.registersMigrators(content)) {
					continue; // this plugin.xml doesn't use plugin.xml-based migrator registration
				}
				String rel = relativize(projectRoot, pluginXml);
				String current = EvolutionWiringEngine.readTerminalUri(content);
				if (current == null) {
					if (!readMode) {
						continue; // scan/builder-assembled: no .evolution terminal resource to declare
					}
					raw.add(new Finding(CAT_TERMINAL_URI, Severity.WARNING, rel,
							rel + " registers migrators but declares no terminal version (emodel_evolution uri) — "
									+ "add one for " + terminalNsUri + " ("
									+ (maven ? "emodel:new-migrator -Demf.pluginXml, or the New Migrator wizard"
											: "the New Migrator wizard") + ")."));
				} else if (EvolutionWiringEngine.isNsUriNewer(terminalNsUri, current)) {
					raw.add(new Finding(CAT_TERMINAL_URI, Severity.WARNING, rel,
							"Terminal version in " + rel + " lags the lineage: uri " + current + " but the newest "
									+ "version is " + terminalNsUri + " — bump it ("
									+ (maven ? "emodel:new-migrator / freeze-and-bump -Demf.pluginXml, or the wizard"
											: "the New Migrator or Freeze-and-Bump wizard") + ")."));
				}
			}
		} catch (IOException ignored) {
			// discovery/read error — a terminal-uri check is advisory, never fail the whole check
		}
	}

	/** Every {@code plugin.xml} under the project (excluding build output), sorted for stability. */
	private static List<Path> findPluginXmls(Path projectRoot) throws IOException {
		List<Path> found = new ArrayList<Path>();
		if (!Files.isDirectory(projectRoot)) {
			return found;
		}
		try (Stream<Path> walk = Files.walk(projectRoot)) {
			walk.filter(Files::isRegularFile)
					.filter(p -> p.getFileName().toString().equals("plugin.xml"))
					.filter(p -> {
						for (Path part : projectRoot.relativize(p)) {
							if (part.toString().equals("target") || part.toString().startsWith(".")) {
								return false;
							}
						}
						return true;
					})
					.sorted()
					.forEach(found::add);
		}
		return found;
	}

	/** The nsURI of an Ecore, or {@code null} if it can't be read. */
	private static String nsUriOf(Path ecore) {
		try {
			return ModelIntrospector.introspect(ecore, null).getNsURI();
		} catch (Exception e) {
			return null;
		}
	}

	/** Applies {@code severity.<category>} overrides; {@code ignore} drops the finding. */
	private static List<Finding> applyOverrides(List<Finding> findings, EModelSettings settings) {
		List<Finding> result = new ArrayList<Finding>();
		for (Finding f : findings) {
			String override = settings.get("severity." + f.getCategory());
			if (override == null || override.isEmpty()) {
				result.add(f);
				continue;
			}
			if ("ignore".equalsIgnoreCase(override)) {
				continue;
			}
			Severity s = "error".equalsIgnoreCase(override) ? Severity.ERROR
					: "warning".equalsIgnoreCase(override) ? Severity.WARNING
							: "info".equalsIgnoreCase(override) ? Severity.INFO : f.getSeverity();
			result.add(new Finding(f.getCategory(), s, f.getPath(), f.getMessage(), f.getCopierPath()));
		}
		return result;
	}

	/** The project-relative path of the step's copier, by the scaffold convention, or {@code null}. */
	private static String copierPath(Path projectRoot, Path outputDir, String basePackage, String modelName,
			String fromVersion) {
		try {
			String suffix = Version.parse(fromVersion).classSuffix();
			String copierClass = modelName + "UpgradeNameMatchingCopier" + suffix;
			Path file = outputDir.resolve((basePackage + ".upgrade").replace('.', '/')).resolve(copierClass + ".java");
			return relativize(projectRoot, file);
		} catch (ScaffoldException e) {
			return null;
		}
	}

	private static String baselineNsUri(Path ecore) {
		return nsUriOf(ecore);
	}

	private static String hostOf(EModelSettings settings) {
		String host = settings.get(EModelSettings.HOST);
		if (!isBlank(host)) {
			return host;
		}
		String ns = orDefault(settings.get(EModelSettings.NS_URI_BASE), "");
		int scheme = ns.indexOf("://");
		String rest = scheme < 0 ? ns : ns.substring(scheme + 3);
		int slash = rest.indexOf('/');
		return slash < 0 ? rest : rest.substring(0, slash);
	}

	private static String relativize(Path projectRoot, Path file) {
		if (file == null) {
			return null;
		}
		try {
			return projectRoot.relativize(file).toString().replace('\\', '/');
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static boolean isBlank(String s) {
		return s == null || s.trim().isEmpty();
	}

	private static String orDefault(String s, String fallback) {
		return isBlank(s) ? fallback : s;
	}
}
