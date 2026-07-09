package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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

	/** A version step with its worst-case status badge. */
	public static final class Step {
		private final String from;
		private final String to;
		private final Badge badge;

		Step(String from, String to, Badge badge) {
			this.from = from;
			this.to = to;
			this.badge = badge;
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
	 * @return the overview, or {@code null} when {@code settings} name no model (not an EModel project).
	 */
	public static Overview build(Path projectRoot, EModelSettings settings) throws IOException {
		String modelName = settings.get(EModelSettings.MODEL_NAME);
		String basePackage = settings.get(EModelSettings.BASE_PACKAGE);
		if (isBlank(modelName) || isBlank(basePackage)) {
			return null;
		}
		String host = hostOf(settings);
		String base = orDefault(settings.get(EModelSettings.MODEL_FILE_BASE_NAME), modelName.toLowerCase());
		Path modelDir = projectRoot.resolve(orDefault(settings.get(EModelSettings.MODEL_DIRECTORY),
				"src/main/resources/model"));
		Path outputDir = projectRoot.resolve(orDefault(settings.get(EModelSettings.OUTPUT_DIRECTORY),
				"src/main/java"));

		List<String> versionStrings = ModelDiscovery.findVersions(modelDir, host, modelName);
		List<Version> versions = new ArrayList<Version>();
		List<Path> ecores = new ArrayList<Path>();
		for (String v : versionStrings) {
			Path ecore = ModelDiscovery.findVersionEcore(modelDir, host, modelName, v, base);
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
					steps.add(new Step(s.getFrom(), s.getTo(), badge(s)));
				}
			} catch (ScaffoldException e) {
				// leave steps empty; the view still shows the versions + integrity=unknown
			}
		}
		return new Overview(modelName, versionStrings, steps, ecores, violations);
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
