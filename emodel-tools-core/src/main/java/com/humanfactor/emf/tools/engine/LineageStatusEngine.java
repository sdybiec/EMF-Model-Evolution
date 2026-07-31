package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.engine.MigrationCoverageEngine.CoverageReport;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * A whole-lineage health report: for each consecutive version step it says whether the
 * copier/migrator pair exists, whether the copier addresses the step's schema delta
 * ({@link MigrationCoverageEngine}), and whether the copier still carries unimplemented
 * {@code TODO} hook stubs. It aggregates the per-step checks a developer would otherwise run
 * one pair at a time, so a single command answers "what's the state of my evolution?".
 *
 * <p>JDK-only; the caller supplies the versions and their Ecores ordered oldest-first (the same
 * corpus-layout discovery {@code lineage-doc} uses). Copier/migrator files are located by the
 * scaffold's naming conventions ({@link MigratorSpec}).
 */
public final class LineageStatusEngine {

	private LineageStatusEngine() {
	}

	/** One version step's health. */
	public static final class StepStatus {
		private final String from;
		private final String to;
		private final boolean copierExists;
		private final boolean migratorExists;
		private final int changeCount;
		private final int addressed;
		private final int unaddressed;
		private final boolean hasStubs;

		StepStatus(String from, String to, boolean copierExists, boolean migratorExists, int changeCount,
				int addressed, int unaddressed, boolean hasStubs) {
			this.from = from;
			this.to = to;
			this.copierExists = copierExists;
			this.migratorExists = migratorExists;
			this.changeCount = changeCount;
			this.addressed = addressed;
			this.unaddressed = unaddressed;
			this.hasStubs = hasStubs;
		}

		public String getFrom() {
			return from;
		}

		public String getTo() {
			return to;
		}

		public boolean isCopierExists() {
			return copierExists;
		}

		public boolean isMigratorExists() {
			return migratorExists;
		}

		public int getChangeCount() {
			return changeCount;
		}

		public int getAddressed() {
			return addressed;
		}

		public int getUnaddressed() {
			return unaddressed;
		}

		/** The copier still contains scaffolded {@code TODO} markers (hooks not yet filled in). */
		public boolean hasStubs() {
			return hasStubs;
		}

		/** A missing migrator or an unaddressed change — the conditions {@code -Demf.failOnIssues} trips on. */
		public boolean hasBlockingIssue() {
			return !migratorExists || !copierExists || unaddressed > 0;
		}
	}

	/** The whole-lineage report. */
	public static final class Report {
		private final String modelName;
		private final List<String> versions;
		private final List<StepStatus> steps;

		Report(String modelName, List<String> versions, List<StepStatus> steps) {
			this.modelName = modelName;
			this.versions = versions;
			this.steps = steps;
		}

		public List<StepStatus> getSteps() {
			return steps;
		}

		public int getStepsMissingMigrator() {
			int n = 0;
			for (StepStatus s : steps) {
				if (!s.isMigratorExists() || !s.isCopierExists()) {
					n++;
				}
			}
			return n;
		}

		public int getStepsWithGaps() {
			int n = 0;
			for (StepStatus s : steps) {
				if (s.getUnaddressed() > 0) {
					n++;
				}
			}
			return n;
		}

		public int getStepsWithStubs() {
			int n = 0;
			for (StepStatus s : steps) {
				if (s.hasStubs()) {
					n++;
				}
			}
			return n;
		}

		public boolean hasBlockingIssues() {
			return getStepsMissingMigrator() > 0 || getStepsWithGaps() > 0;
		}

		/** A human-readable dashboard. */
		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append(modelName).append(" lineage - ").append(versions.size()).append(" version(s), ")
					.append(steps.size()).append(" step(s)\n");
			sb.append("  versions: ").append(String.join(", ", versions)).append("\n\n");
			for (StepStatus s : steps) {
				sb.append("  ").append(pad(s.getFrom() + " -> " + s.getTo(), 22)).append(' ');
				if (!s.isMigratorExists() || !s.isCopierExists()) {
					sb.append("MISSING  ").append(s.isCopierExists() ? "copier ok" : "no copier")
							.append(", ").append(s.isMigratorExists() ? "migrator ok" : "no migrator");
				} else if (s.getUnaddressed() > 0) {
					sb.append("GAP      ").append(s.getUnaddressed()).append(" of ").append(s.getChangeCount())
							.append(" change(s) unaddressed");
				} else if (s.hasStubs()) {
					sb.append("STUB     copier present, hooks still TODO");
				} else {
					sb.append("OK       ").append(s.getChangeCount() == 0 ? "passthrough"
							: (s.getAddressed() + " change(s) addressed"));
				}
				sb.append('\n');
			}
			sb.append("\nSummary: ").append(getStepsMissingMigrator()).append(" step(s) missing a migrator, ")
					.append(getStepsWithGaps()).append(" with coverage gaps, ")
					.append(getStepsWithStubs()).append(" with unimplemented hooks.");
			return sb.toString();
		}

		private static String pad(String s, int width) {
			if (s.length() >= width) {
				return s;
			}
			StringBuilder b = new StringBuilder(s);
			while (b.length() < width) {
				b.append(' ');
			}
			return b.toString();
		}
	}

	/**
	 * @param modelName       the model name (drives the copier/migrator class names).
	 * @param versions        the lineage versions, oldest-first, parallel to {@code orderedEcores}.
	 * @param orderedEcores   each version's {@code .ecore}, oldest-first (at least two).
	 * @param basePackage     the Java base package the copier/migrator pairs live under.
	 * @param outputDirectory the Java source root.
	 */
	public static Report analyze(String modelName, List<Version> versions, List<Path> orderedEcores,
			String basePackage, Path outputDirectory) throws ScaffoldException, IOException {
		if (versions == null || orderedEcores == null || versions.size() != orderedEcores.size()) {
			throw new ScaffoldException("versions and ecores must be non-null and the same length");
		}
		if (versions.size() < 2) {
			throw new ScaffoldException("need at least two versions to report a lineage");
		}
		List<String> versionLabels = new ArrayList<String>();
		for (Version v : versions) {
			versionLabels.add(v.toString());
		}

		List<StepStatus> steps = new ArrayList<StepStatus>();
		for (int i = 0; i < versions.size() - 1; i++) {
			Version source = versions.get(i);
			Version target = versions.get(i + 1);
			SchemaDelta delta = SchemaDiffEngine.diff(orderedEcores.get(i), orderedEcores.get(i + 1), true);

			MigratorSpec conv = new MigratorSpec().setModelName(modelName)
					.setSourceVersion(source.toString()).setTargetVersion(target.toString())
					.setBasePackage(basePackage);
			String suffix = source.classSuffix();
			Path copier = outputDirectory.resolve(conv.getCopierPackage().replace('.', '/'))
					.resolve(conv.getCopierClassPrefix() + suffix + ".java");
			Path migrator = outputDirectory.resolve(conv.getMigratorPackage().replace('.', '/'))
					.resolve(conv.getMigratorClassPrefix() + suffix + ".java");

			boolean copierExists = Files.isRegularFile(copier);
			boolean migratorExists = Files.isRegularFile(migrator);
			int addressed = 0;
			int unaddressed = 0;
			boolean hasStubs = false;
			if (copierExists) {
				String copierText = new String(Files.readAllBytes(copier), StandardCharsets.UTF_8);
				CoverageReport coverage = MigrationCoverageEngine.check(delta, copierText);
				addressed = coverage.getAddressed().size();
				unaddressed = coverage.getUnaddressed().size();
				hasStubs = copierText.contains("TODO");
			}
			steps.add(new StepStatus(source.toString(), target.toString(), copierExists, migratorExists,
					delta.getChanges().size(), addressed, unaddressed, hasStubs));
		}
		return new Report(modelName, versionLabels, steps);
	}
}
