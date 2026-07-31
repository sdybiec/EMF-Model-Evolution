package com.humanfactor.emf.tools.engine;

import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.detect.SchemaDelta.Change;
import com.humanfactor.emf.tools.detect.SchemaDelta.ChangeKind;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.spec.MigrationScenario;

/**
 * Cross-references a {@link SchemaDelta} against a copier's source to flag schema changes that
 * need hand-written migration but that the copier does not appear to mention — the "you added
 * {@code isbn} but your copier never sets it" class of bug, caught before you run the pipeline.
 *
 * <p>This is a deliberately-simple <b>heuristic</b>: a change is treated as <i>addressed</i> if
 * the copier source contains the changed member's name (or, for renames/moves, the old name)
 * case-insensitively. So read an <i>unaddressed</i> result as a real gap to close, and an
 * <i>addressed</i> one as "probably handled — verify". Changes a name-matching copier handles
 * on its own (removed features/classes, added enum literals) are not counted as needing
 * coverage.
 */
public final class MigrationCoverageEngine {

	private MigrationCoverageEngine() {
	}

	/** The coverage result: which changes the copier addresses and which it appears to miss. */
	public static final class CoverageReport {
		private final List<Change> addressed = new ArrayList<Change>();
		private final List<Change> unaddressed = new ArrayList<Change>();

		public List<Change> getAddressed() {
			return addressed;
		}

		/** Changes that need hand-written migration but are not mentioned in the copier. */
		public List<Change> getUnaddressed() {
			return unaddressed;
		}

		public boolean hasGaps() {
			return !unaddressed.isEmpty();
		}

		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append("Migration coverage: ").append(addressed.size()).append(" addressed, ")
					.append(unaddressed.size()).append(" unaddressed\n");
			if (unaddressed.isEmpty()) {
				sb.append("  OK - every change that needs hand-written migration is mentioned in the copier.\n");
				return sb.toString();
			}
			sb.append("  Unaddressed changes (the copier does not appear to handle these):\n");
			for (Change change : unaddressed) {
				sb.append("    ").append(change.getKind().label()).append(": ")
						.append(change.getClassifier());
				if (change.getMember() != null) {
					sb.append('.').append(change.getMember());
				}
				if (change.getDetail() != null) {
					sb.append("  (").append(change.getDetail()).append(')');
				}
				if (change.getScenario() != null && change.getScenario() != MigrationScenario.UNSPECIFIED) {
					sb.append("  [scenario: ").append(change.getScenario().name().toLowerCase().replace('_', '-'))
							.append(']');
				}
				sb.append('\n');
			}
			return sb.toString();
		}
	}

	public static CoverageReport check(SchemaDelta delta, String copierSource) {
		String haystack = copierSource == null ? "" : copierSource.toLowerCase();
		CoverageReport report = new CoverageReport();
		for (Change change : delta.getChanges()) {
			if (!needsCoverage(change.getKind())) {
				continue;
			}
			if (mentions(haystack, change)) {
				report.addressed.add(change);
			} else {
				report.unaddressed.add(change);
			}
		}
		return report;
	}

	/** Whether this change requires hand-written migration (vs handled by name-matching copy). */
	private static boolean needsCoverage(ChangeKind kind) {
		switch (kind) {
			case FEATURE_TYPE_CHANGED:
			case FEATURE_KIND_CHANGED:
			case FEATURE_MULTIPLICITY_CHANGED:
			case FEATURE_CONTAINMENT_CHANGED:
			case FEATURE_ADDED:
			case CLASS_ADDED:
			case ENUM_LITERAL_REMOVED:
			case FEATURE_RENAMED:
			case FEATURE_MOVED:
			case CLASS_RENAMED:
			case SUPERTYPE_CHANGED:
			case CLASSIFIER_KIND_CHANGED:
				return true;
			default:
				// removed features/classes, added enums/literals: name-matching handles them.
				return false;
		}
	}

	private static boolean mentions(String haystackLower, Change change) {
		for (String token : tokens(change)) {
			if (!token.isEmpty() && haystackLower.contains(token.toLowerCase())) {
				return true;
			}
		}
		return false;
	}

	/** The identifier(s) a copier would reference to handle this change (new name, and old name for renames). */
	private static List<String> tokens(Change change) {
		List<String> tokens = new ArrayList<String>();
		if (change.getMember() != null) {
			tokens.add(change.getMember());
		} else if (change.getClassifier() != null) {
			tokens.add(change.getClassifier());
		}
		String detail = change.getDetail();
		if (detail != null) {
			int from = detail.lastIndexOf("from ");
			if (from >= 0) {
				tokens.add(detail.substring(from + "from ".length()).trim());
			}
		}
		return tokens;
	}
}
