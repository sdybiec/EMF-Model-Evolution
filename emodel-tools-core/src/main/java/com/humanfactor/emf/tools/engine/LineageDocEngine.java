package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.detect.SchemaDelta.Change;
import com.humanfactor.emf.tools.detect.SchemaDelta.ChangeKind;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Generates lineage documentation from the models themselves: a Mermaid version graph plus a
 * per-step table of what each step changed and the migration scenario(s) it implies, by diffing
 * consecutive versions ({@link SchemaDiffEngine}). Generating this instead of hand-maintaining
 * it means the doc cannot drift from the corpus.
 *
 * <p>JDK-only; the caller supplies the versions' Ecores already ordered oldest-to-newest.
 */
public final class LineageDocEngine {

	private LineageDocEngine() {
	}

	/**
	 * @param modelName     the model, for the heading.
	 * @param orderedEcores each version's {@code .ecore}, oldest first (at least two).
	 * @return a Markdown document (Mermaid graph + step table).
	 */
	public static String generate(String modelName, List<Path> orderedEcores)
			throws ScaffoldException, IOException {
		if (orderedEcores == null || orderedEcores.size() < 2) {
			throw new ScaffoldException("need at least two versions to document a lineage");
		}

		List<SchemaDelta> steps = new ArrayList<SchemaDelta>();
		for (int i = 0; i < orderedEcores.size() - 1; i++) {
			steps.add(SchemaDiffEngine.diff(orderedEcores.get(i), orderedEcores.get(i + 1), true));
		}

		StringBuilder sb = new StringBuilder();
		sb.append("# ").append(modelName).append(" version lineage\n\n");
		sb.append("_Generated from the version Ecores by `emodel:lineage-doc` — do not edit by hand._\n\n");

		sb.append("```mermaid\nflowchart LR\n");
		for (SchemaDelta step : steps) {
			String from = version(step.getSourceNsUri());
			String to = version(step.getTargetNsUri());
			String label = arrowLabel(step);
			sb.append("  ").append(node(from)).append("[\"").append(from).append("\"] -->|").append(label)
					.append("| ").append(node(to)).append("[\"").append(to).append("\"]\n");
		}
		sb.append("```\n\n");

		sb.append("| From → To | Changes | Suggested scenario(s) |\n");
		sb.append("|---|---|---|\n");
		for (SchemaDelta step : steps) {
			sb.append("| ").append(version(step.getSourceNsUri())).append(" → ")
					.append(version(step.getTargetNsUri())).append(" | ").append(summarize(step)).append(" | ")
					.append(scenarios(step)).append(" |\n");
		}
		return sb.toString();
	}

	private static String arrowLabel(SchemaDelta step) {
		if (step.isEmpty()) {
			return "passthrough";
		}
		java.util.Set<MigrationScenario> scenarios = step.getSuggestedScenarios();
		if (scenarios.isEmpty()) {
			return "migrate";
		}
		return scenarios.iterator().next().name().toLowerCase().replace('_', '-');
	}

	private static String scenarios(SchemaDelta step) {
		java.util.Set<MigrationScenario> scenarios = step.getSuggestedScenarios();
		if (scenarios.isEmpty()) {
			return "—";
		}
		List<String> names = new ArrayList<String>();
		for (MigrationScenario scenario : scenarios) {
			names.add("`" + scenario.name().toLowerCase().replace('_', '-') + "`");
		}
		return String.join(", ", names);
	}

	/** A compact one-line summary of a step's changes for the table cell. */
	private static String summarize(SchemaDelta step) {
		if (step.isEmpty()) {
			return "_(no structural change)_";
		}
		List<String> parts = new ArrayList<String>();
		for (Change change : step.getChanges()) {
			parts.add(shortForm(change));
		}
		return String.join("; ", parts);
	}

	private static String shortForm(Change change) {
		String where = change.getClassifier() + (change.getMember() != null ? "." + change.getMember() : "");
		switch (change.getKind()) {
			case FEATURE_TYPE_CHANGED:
			case FEATURE_MULTIPLICITY_CHANGED:
			case FEATURE_KIND_CHANGED:
			case FEATURE_CONTAINMENT_CHANGED:
			case CLASSIFIER_KIND_CHANGED:
			case SUPERTYPE_CHANGED:
				return where + " " + change.getDetail();
			case FEATURE_ADDED:
			case CLASS_ADDED:
			case ENUM_ADDED:
			case DATATYPE_ADDED:
			case ENUM_LITERAL_ADDED:
				return "+" + where;
			case FEATURE_REMOVED:
			case CLASS_REMOVED:
			case ENUM_REMOVED:
			case DATATYPE_REMOVED:
			case ENUM_LITERAL_REMOVED:
				return "-" + where;
			case FEATURE_RENAMED:
			case CLASS_RENAMED:
			case FEATURE_MOVED:
				return where + " (" + change.getDetail() + ")";
			default:
				return where;
		}
	}

	/** The version is the last path segment of the nsURI. */
	static String version(String nsUri) {
		String trimmed = nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
		int slash = trimmed.lastIndexOf('/');
		return slash >= 0 ? trimmed.substring(slash + 1) : trimmed;
	}

	private static String node(String version) {
		return "V" + version.replace('.', '_').replaceAll("[^A-Za-z0-9_]", "_");
	}
}
