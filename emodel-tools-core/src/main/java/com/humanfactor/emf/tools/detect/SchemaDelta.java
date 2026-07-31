package com.humanfactor.emf.tools.detect;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.humanfactor.emf.tools.spec.MigrationScenario;

/**
 * The structural difference between two versions of an Ecore package: which classifiers and
 * features were added, removed, or changed, plus the {@link MigrationScenario}s those changes
 * imply. Produced by {@link SchemaDiffEngine}; it answers "what does my migrator have to
 * handle for this step?".
 */
public final class SchemaDelta {

	/** The kind of a single schema change. */
	public enum ChangeKind {
		CLASS_ADDED("+ class"),
		CLASS_REMOVED("- class"),
		CLASS_RENAMED("~ class renamed"),
		FEATURE_RENAMED("~ feature renamed"),
		FEATURE_MOVED("~ feature moved"),
		ENUM_ADDED("+ enum"),
		ENUM_REMOVED("- enum"),
		DATATYPE_ADDED("+ datatype"),
		DATATYPE_REMOVED("- datatype"),
		CLASSIFIER_KIND_CHANGED("* classifier kind"),
		ENUM_LITERAL_ADDED("+ literal"),
		ENUM_LITERAL_REMOVED("- literal"),
		SUPERTYPE_CHANGED("* supertypes"),
		FEATURE_ADDED("+ feature"),
		FEATURE_REMOVED("- feature"),
		FEATURE_TYPE_CHANGED("* type"),
		FEATURE_KIND_CHANGED("* attribute/reference"),
		FEATURE_MULTIPLICITY_CHANGED("* multiplicity"),
		FEATURE_CONTAINMENT_CHANGED("* containment");

		private final String label;

		ChangeKind(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}
	}

	/** One change, owned by a classifier, optionally about a member (feature/literal). */
	public static final class Change {
		private final ChangeKind kind;
		private final String classifier;
		private final String member;
		private final String detail;
		private final MigrationScenario scenario;

		public Change(ChangeKind kind, String classifier, String member, String detail, MigrationScenario scenario) {
			this.kind = kind;
			this.classifier = classifier;
			this.member = member;
			this.detail = detail;
			this.scenario = scenario;
		}

		public ChangeKind getKind() {
			return kind;
		}

		public String getClassifier() {
			return classifier;
		}

		public String getMember() {
			return member;
		}

		public String getDetail() {
			return detail;
		}

		/** The migration scenario this change implies, or null if the copier handles it automatically. */
		public MigrationScenario getScenario() {
			return scenario;
		}
	}

	private final String sourceNsUri;
	private final String targetNsUri;
	private final List<Change> changes = new ArrayList<Change>();

	public SchemaDelta(String sourceNsUri, String targetNsUri) {
		this.sourceNsUri = sourceNsUri;
		this.targetNsUri = targetNsUri;
	}

	public void add(Change change) {
		changes.add(change);
	}

	public String getSourceNsUri() {
		return sourceNsUri;
	}

	public String getTargetNsUri() {
		return targetNsUri;
	}

	public List<Change> getChanges() {
		return changes;
	}

	public boolean isEmpty() {
		return changes.isEmpty();
	}

	/** The distinct migration scenarios the changes imply, in a stable order. */
	public Set<MigrationScenario> getSuggestedScenarios() {
		Set<MigrationScenario> scenarios = new LinkedHashSet<MigrationScenario>();
		for (Change change : changes) {
			if (change.scenario != null && change.scenario != MigrationScenario.UNSPECIFIED) {
				scenarios.add(change.scenario);
			}
		}
		// A class that both gains and loses a containment is a merge/split — the classic
		// containment-restructure — even if no single feature's containment flag changed.
		for (String classifier : classifiersWith(ChangeKind.FEATURE_ADDED)) {
			if (hasContainmentChangeBothWays(classifier)) {
				scenarios.add(MigrationScenario.CONTAINMENT_RESTRUCTURE);
			}
		}
		return scenarios;
	}

	private Set<String> classifiersWith(ChangeKind kind) {
		Set<String> out = new LinkedHashSet<String>();
		for (Change change : changes) {
			if (change.kind == kind) {
				out.add(change.classifier);
			}
		}
		return out;
	}

	private boolean hasContainmentChangeBothWays(String classifier) {
		boolean addedContainment = false;
		boolean removedContainment = false;
		for (Change change : changes) {
			if (!classifier.equals(change.classifier) || change.detail == null
					|| !change.detail.contains("containment")) {
				continue;
			}
			if (change.kind == ChangeKind.FEATURE_ADDED) {
				addedContainment = true;
			} else if (change.kind == ChangeKind.FEATURE_REMOVED) {
				removedContainment = true;
			}
		}
		return addedContainment && removedContainment;
	}

	/** A human-readable report, grouped by classifier, ending with the suggested scenarios. */
	public String render() {
		StringBuilder sb = new StringBuilder();
		sb.append("Schema delta: ").append(sourceNsUri).append("  ->  ").append(targetNsUri).append("\n");
		if (changes.isEmpty()) {
			sb.append("  (no structural changes — a name-matching passthrough copier suffices)\n");
			return sb.toString();
		}

		Map<String, List<Change>> byClassifier = new LinkedHashMap<String, List<Change>>();
		for (Change change : changes) {
			List<Change> list = byClassifier.get(change.classifier);
			if (list == null) {
				list = new ArrayList<Change>();
				byClassifier.put(change.classifier, list);
			}
			list.add(change);
		}
		for (Map.Entry<String, List<Change>> entry : byClassifier.entrySet()) {
			sb.append("  ").append(entry.getKey()).append("\n");
			for (Change change : entry.getValue()) {
				sb.append("      ").append(change.kind.label()).append(": ");
				if (change.member != null) {
					sb.append(change.member);
					if (change.detail != null) {
						sb.append("  ").append(change.detail);
					}
				} else if (change.detail != null) {
					sb.append(change.detail);
				}
				sb.append("\n");
			}
		}

		Set<MigrationScenario> scenarios = getSuggestedScenarios();
		sb.append("\nSuggested migration scenario(s): ");
		if (scenarios.isEmpty()) {
			sb.append("none — the changes (removals / enum literals) are handled by name-matching.\n");
		} else {
			List<String> names = new ArrayList<String>();
			for (MigrationScenario scenario : scenarios) {
				names.add(scenario.name().toLowerCase().replace('_', '-'));
			}
			sb.append(String.join(", ", names)).append("\n");
			sb.append("  -> new-migrator -Demf.scenario=").append(names.get(0)).append(" ...\n");
		}
		return sb.toString();
	}
}
