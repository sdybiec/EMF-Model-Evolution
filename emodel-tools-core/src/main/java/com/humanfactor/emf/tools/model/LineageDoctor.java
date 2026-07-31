package com.humanfactor.emf.tools.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.humanfactor.emf.tools.model.Lineage.ModelVersion;
import com.humanfactor.emf.tools.model.Lineage.MigratorStep;
import com.humanfactor.emf.tools.model.Lineage.Status;

/**
 * Checks a {@link Lineage}'s <b>internal invariants</b> — the cross-version / cross-step rules that must hold
 * for the model to be well-formed, run purely over the model with no disk access (the {@code emodel doctor}
 * of the v2 design, §7). Where {@link LineagePlan} catches drift between a project's {@code plugin.xml} and its
 * canonical projection, the doctor catches inconsistency <em>within</em> the model — most of §1's defects were
 * such violations, found late by the runtime scan with an opaque symptom; as model checks they surface at
 * authoring time with a precise message.
 *
 * <p>The checks:
 * <ul>
 * <li>exactly one {@link Status#LIVING} version (the tip);</li>
 * <li>no version number is declared twice;</li>
 * <li>every migrator step advances the version ({@code source < target});</li>
 * <li>every migrator step's {@code source} / {@code target} names a declared version;</li>
 * <li>every non-tip version has a migrator path forward to the tip (no orphan or gap in the chain).</li>
 * </ul>
 *
 * <p>Disk-dependent invariants (the living nsURI matching the living Ecore, a generated class resolving, a
 * frozen version's corpus directory existing) are out of scope here — those belong to the filesystem-aware
 * check engines. JDK-only.
 */
public final class LineageDoctor {

	private LineageDoctor() {
	}

	/** How serious a finding is. An {@link #ERROR} means the lineage is malformed; a {@link #WARNING} is advisory. */
	public enum Severity {
		ERROR, WARNING
	}

	/** One diagnosed problem: its severity, a stable machine code, and a human message. */
	public record Finding(Severity severity, String code, String message) {
	}

	/** The doctor's verdict on a lineage — its findings, most-structural first. */
	public static final class Report {
		private final List<Finding> findings;

		Report(List<Finding> findings) {
			this.findings = findings;
		}

		public List<Finding> findings() {
			return findings;
		}

		/** True when there are no findings at all. */
		public boolean isEmpty() {
			return findings.isEmpty();
		}

		/** True when nothing is an {@link Severity#ERROR} (warnings are tolerated). */
		public boolean isHealthy() {
			for (Finding f : findings) {
				if (f.severity() == Severity.ERROR) {
					return false;
				}
			}
			return true;
		}

		/** A human-readable, one-finding-per-line report ({@code healthy} when clean). */
		public String render() {
			if (findings.isEmpty()) {
				return "healthy — the lineage satisfies every invariant";
			}
			StringBuilder sb = new StringBuilder();
			for (Finding f : findings) {
				sb.append(f.severity()).append(" [").append(f.code()).append("] ").append(f.message()).append('\n');
			}
			return sb.toString();
		}
	}

	/** Runs every invariant over {@code lineage}, returning the findings (most-structural first). */
	public static Report diagnose(Lineage lineage) {
		List<Finding> findings = new ArrayList<Finding>();
		List<ModelVersion> versions = lineage.versions();

		// Exactly one LIVING version.
		int living = 0;
		ModelVersion tip = null;
		for (ModelVersion v : versions) {
			if (v.status() == Status.LIVING) {
				living++;
				tip = v;
			}
		}
		if (living == 0) {
			findings.add(error("no-living", "the lineage has no LIVING version — nothing is the tip"));
			tip = null;
		} else if (living > 1) {
			findings.add(error("multiple-living", "the lineage has " + living + " LIVING versions; exactly one is the tip"));
			tip = null; // ambiguous — skip the connectivity check
		}

		// No duplicate version numbers.
		Set<String> declared = new HashSet<String>();
		for (ModelVersion v : versions) {
			if (!declared.add(v.number().toString())) {
				findings.add(error("duplicate-version", "version " + v.number() + " is declared more than once"));
			}
		}

		// Steps: each advances the version and names declared endpoints.
		Map<String, String> next = new LinkedHashMap<String, String>();
		for (MigratorStep step : lineage.steps()) {
			String src = step.source().toString();
			String tgt = step.target().toString();
			if (step.source().compareTo(step.target()) >= 0) {
				findings.add(error("non-advancing-step",
						"migrator " + src + " -> " + tgt + " does not advance the version"));
			}
			if (!declared.contains(src)) {
				findings.add(error("dangling-step-source", "migrator source " + src + " names no declared version"));
			}
			if (!declared.contains(tgt)) {
				findings.add(error("dangling-step-target", "migrator target " + tgt + " names no declared version"));
			}
			next.put(src, tgt);
		}

		// Every non-tip version has a migrator path forward to the tip.
		if (tip != null) {
			String tipNumber = tip.number().toString();
			for (ModelVersion v : versions) {
				String from = v.number().toString();
				if (from.equals(tipNumber)) {
					continue;
				}
				if (!reachesTip(from, tipNumber, next)) {
					if (!next.containsKey(from)) {
						findings.add(error("orphan-version", "version " + from
								+ " has no outgoing migrator — it cannot migrate forward to the tip " + tipNumber));
					} else {
						findings.add(error("disconnected-version", "version " + from
								+ " has no migrator path to the tip " + tipNumber));
					}
				}
			}
		}
		return new Report(findings);
	}

	/** Follows the migrator chain from {@code from}, returning whether it reaches {@code tip} (cycle-safe). */
	private static boolean reachesTip(String from, String tip, Map<String, String> next) {
		String cur = from;
		Set<String> visited = new HashSet<String>();
		while (cur != null && visited.add(cur)) {
			if (cur.equals(tip)) {
				return true;
			}
			cur = next.get(cur);
		}
		return false;
	}

	private static Finding error(String code, String message) {
		return new Finding(Severity.ERROR, code, message);
	}
}
