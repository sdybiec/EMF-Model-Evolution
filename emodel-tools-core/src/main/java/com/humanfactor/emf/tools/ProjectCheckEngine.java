package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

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
					// not a version — skip
				}
			}
		}

		boolean keep = "keep".equalsIgnoreCase(settings.get(EModelSettings.NS_URI_STRATEGY));
		if (versions.size() < 2) {
			// Brown-field: an adopted Strategy-A baseline can't freeze-and-bump until it is versioned.
			if (keep && !isBlank(settings.get(EModelSettings.BASELINE_VERSION))) {
				raw.add(new Finding(CAT_BASELINE, Severity.INFO, null,
						"Version-free baseline (Strategy A): re-version to evolve past " + modelName + " "
								+ settings.get(EModelSettings.BASELINE_VERSION) + " (freeze-and-bump needs a "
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
						ModelDiscovery.findVersionEcore(modelDir, host, modelName, step.getTo(), base));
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

		checkEvolutionResource(projectRoot, versions, ecores, raw);
		return applyOverrides(raw, settings);
	}

	/**
	 * If the project ships a {@code .evolution} snapshot (opt-in read-mode), flag it when it predates
	 * the authored lineage — a stale snapshot would make read-mode upgrade against an old lineage.
	 * An absent snapshot is not flagged (read-mode is opt-in). Any error here is non-fatal.
	 */
	private static void checkEvolutionResource(Path projectRoot, List<Version> versions, List<Path> ecores,
			List<Finding> raw) {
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
										+ ". Regenerate it (writeEvolutionResource / emodel:write-evolution)."));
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
