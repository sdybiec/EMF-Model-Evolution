package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.ModelDiscovery;
import com.humanfactor.emf.tools.project.ModelIntrospector;
import com.humanfactor.emf.tools.project.ProjectLayout;
import com.humanfactor.emf.tools.project.SplitLayout;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Builds the structured lineage overview the Eclipse <b>Lineage view</b> renders — versions, each
 * step badged {@code OK}/{@code STUB}/{@code GAP}/{@code MISSING} ({@link LineageStatusEngine}), and
 * the integrity summary ({@link LineageIntegrityEngine} with the brown-field baseline exemption).
 * JDK-only and {@code Path}-based, so it is unit-tested and the SWT view stays a thin renderer.
 */
public final class LineageOverviewEngine {

	public enum Badge {
		OK, STUB, GAP, MISSING
	}

	/** A version step with its worst-case status badge, the target version's nsURI, and test coverage. */
	public static final class Step {
		private final String from;
		private final String to;
		private final Badge badge;
		private final String nsUri;
		private final boolean testExists;

		Step(String from, String to, Badge badge, String nsUri, boolean testExists) {
			this.from = from;
			this.to = to;
			this.badge = badge;
			this.nsUri = nsUri;
			this.testExists = testExists;
		}

		public String getFrom() {
			return from;
		}

		public String getTo() {
			return to;
		}

		public Badge getBadge() {
			return badge;
		}

		/** The target version's nsURI (empty when it can't be read). */
		public String getNsUri() {
			return nsUri;
		}

		/** Whether a migration test exists for this step (the {@code missing-test} check, per step). */
		public boolean isTestExists() {
			return testExists;
		}
	}

	/** The whole-model overview. */
	public static final class Overview {
		private final String modelName;
		private final List<String> versions;
		private final List<Step> steps;
		private final List<Path> orderedEcores;
		private final int integrityViolations;

		Overview(String modelName, List<String> versions, List<Step> steps, List<Path> orderedEcores,
				int integrityViolations) {
			this.modelName = modelName;
			this.versions = versions;
			this.steps = steps;
			this.orderedEcores = orderedEcores;
			this.integrityViolations = integrityViolations;
		}

		public String getModelName() {
			return modelName;
		}

		public List<String> getVersions() {
			return versions;
		}

		public List<Step> getSteps() {
			return steps;
		}

		/** Each version's Ecore, oldest-first — for the Mermaid export and version navigation. */
		public List<Path> getOrderedEcores() {
			return orderedEcores;
		}

		public int getIntegrityViolations() {
			return integrityViolations;
		}

		public boolean isIntegrityClean() {
			return integrityViolations == 0;
		}
	}

	private LineageOverviewEngine() {
	}

	/**
	 * The tip (latest) version string of the project's lineage, or {@code null} when the project names no
	 * model or has no versioned corpus yet. A light directory-only scan (no Ecore parsing, no integrity or
	 * status analysis) sharing {@link #build}'s corpus-location derivation — cheap enough for the label
	 * decorator to call for its {@code [Cambium · v<tip>]} suffix.
	 */
	public static String tipVersion(Path projectRoot, EModelSettings settings) throws IOException {
		if (settings == null || !settings.namesAModel()) {
			return null;
		}
		// 1. The living tip Ecore's own nsURI version is the authoritative current tip (e.g. 3.0.0 after
		//    freeze-and-bump). This is what "v<tip>" means to a developer, and it is the only correct source for
		//    a living/split project: after a split the frozen corpus moves to the legacy project, so this
		//    project's own directory scan (below) would find nothing or a stale earlier version.
		String fromTip = tipVersionFromLivingEcore(projectRoot, settings);
		if (fromTip != null) {
			return fromTip;
		}
		// 2. A versioned-corpus project (no distinct living tip): the newest frozen version.
		String host = hostOf(settings);
		String segment = SplitLayout.corpusSegment(settings);
		Path modelDir = SplitLayout.corpusDirectory(projectRoot, settings, host);
		List<String> versions = ModelDiscovery.findVersions(modelDir, host, segment);
		if (!versions.isEmpty()) {
			return versions.get(versions.size() - 1);
		}
		// 3. A freshly-adopted, still version-free baseline tip: the declared baseline version.
		String baseline = settings.get(EModelSettings.BASELINE_VERSION);
		return isBlank(baseline) ? null : baseline;
	}

	/**
	 * The version encoded in the living tip Ecore's nsURI ({@code …/2.0.0} → {@code 2.0.0}), or {@code null}
	 * when there is no tip Ecore or its nsURI carries no version segment (a version-free baseline). A light
	 * nsURI read, no corpus scan — for the label decorator's tip suffix.
	 */
	private static String tipVersionFromLivingEcore(Path projectRoot, EModelSettings settings) {
		String base = SplitLayout.modelFileBaseName(settings);
		if (isBlank(base)) {
			return null;
		}
		String modelDir = ProjectLayout.detectModelDirectoryForTip(projectRoot, base,
				settings.get(EModelSettings.MODEL_DIRECTORY));
		Path tipEcore = projectRoot.resolve(modelDir).resolve(base + ".ecore");
		if (!Files.isRegularFile(tipEcore)) {
			return null;
		}
		try {
			String nsUri = EvolutionResourceCheckEngine.readNsUri(tipEcore);
			if (nsUri == null || AdoptionScaffold.isVersionFree(nsUri)) {
				return null; // a version-free baseline tip carries no version segment
			}
			return AdoptionScaffold.lastSegment(nsUri);
		} catch (Exception unreadable) {
			return null;
		}
	}

	/**
	 * @return the overview, or {@code null} when {@code settings} name no model (not an EModel project).
	 */
	public static Overview build(Path projectRoot, EModelSettings settings) throws IOException {
		String modelName = settings.get(EModelSettings.MODEL_NAME);
		String basePackage = settings.get(EModelSettings.BASE_PACKAGE);
		if (isBlank(modelName) || isBlank(basePackage)) {
			return null;
		}
		String host = hostOf(settings);
		String base = SplitLayout.modelFileBaseName(settings);
		// Option B split: the frozen versions live in the legacy project and the copiers/migrators in the
		// migration project, so redirect the corpus/copier scan to those sibling roots when the split
		// settings are present. Otherwise detect the corpus/output dir on this project (honoring the
		// persisted setting, else the PDE/Maven convention).
		// The corpus lives under the nsURI SEGMENT (packageId), which is the model name green-field but differs
		// for a brown-field adopt — so scan/resolve the corpus by segment, not model name.
		String segment = SplitLayout.corpusSegment(settings);
		Path modelDir = SplitLayout.corpusDirectory(projectRoot, settings, host);
		Path outputDir = SplitLayout.copierDirectory(projectRoot, settings, basePackage);
		Path testDir = projectRoot.resolve(orDefault(settings.get(EModelSettings.TEST_OUTPUT_DIRECTORY),
				"src/test/java"));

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
					// skip
				}
			}
		}

		List<Step> steps = new ArrayList<Step>();
		int violations = 0;
		if (versions.size() >= 2) {
			try {
				boolean keep = "keep".equalsIgnoreCase(settings.get(EModelSettings.NS_URI_STRATEGY));
				String baselineNsUri = keep ? baselineNsUri(ecores.get(0)) : null;
				violations = LineageIntegrityEngine.analyze(versions, ecores, basePackage, outputDir, baselineNsUri)
						.getViolations().size();
				LineageStatusEngine.Report report = LineageStatusEngine.analyze(modelName, versions, ecores,
						basePackage, outputDir);
				for (LineageStatusEngine.StepStatus s : report.getSteps()) {
					steps.add(new Step(s.getFrom(), s.getTo(), badge(s), nsUriForVersion(versions, ecores, s.getTo()),
							testExists(testDir, basePackage, modelName, s.getFrom(), s.getTo())));
				}
			} catch (ScaffoldException e) {
				// leave steps empty; the view still shows the versions + integrity=unknown
			}
		}
		return new Overview(modelName, versionStrings, steps, ecores, violations);
	}

	/** The nsURI of the step's target version's Ecore, or empty when it can't be resolved/read. */
	private static String nsUriForVersion(List<Version> versions, List<Path> ecores, String version) {
		for (int i = 0; i < versions.size() && i < ecores.size(); i++) {
			if (versions.get(i).toString().equals(version)) {
				try {
					return EvolutionResourceCheckEngine.readNsUri(ecores.get(i));
				} catch (ScaffoldException | IOException e) {
					return "";
				}
			}
		}
		return "";
	}

	/** Whether a migration test exists for the {@code from -> to} step, by the scaffold convention. */
	private static boolean testExists(Path testDir, String basePackage, String modelName, String from, String to) {
		try {
			Path test = MigrationTestGenerator.functionalTestPath(testDir, basePackage, modelName, Version.parse(from),
					Version.parse(to));
			return Files.isRegularFile(test);
		} catch (ScaffoldException e) {
			return false;
		}
	}

	private static Badge badge(LineageStatusEngine.StepStatus s) {
		if (!s.isMigratorExists() || !s.isCopierExists()) {
			return Badge.MISSING;
		}
		if (s.getUnaddressed() > 0) {
			return Badge.GAP;
		}
		if (s.hasStubs()) {
			return Badge.STUB;
		}
		return Badge.OK;
	}

	private static String baselineNsUri(Path ecore) {
		try {
			return ModelIntrospector.introspect(ecore, null).getNsURI();
		} catch (Exception e) {
			return null;
		}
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

	private static boolean isBlank(String s) {
		return s == null || s.trim().isEmpty();
	}

	private static String orDefault(String s, String fallback) {
		return isBlank(s) ? fallback : s;
	}
}
