package com.humanfactor.emf.tools.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.Migrator;
import com.humanfactor.emf.tools.model.PluginXmlModel.Terminal;

/**
 * The declaration-level difference between two {@link PluginXmlModel}s — what would have to be added to,
 * and removed from, a {@code current} bundle to reach a {@code desired} one, plus any terminal change. It
 * is the semantic half of a plan/diff (the byte half is "would a reconcile rewrite the file"): a non-empty
 * diff means the managed registrations genuinely disagree, which is the drift the framework's evolution
 * steps have historically produced (a migrator list a version behind, a version declared as both dynamic
 * and generated, an extension routed to the wrong bundle). See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §6.
 *
 * <p>Set-based: order and formatting are irrelevant, only which declarations are present. JDK-only.
 */
public final class PluginXmlDiff {

	private final List<GeneratedPackage> addedGenerated;
	private final List<GeneratedPackage> removedGenerated;
	private final List<DynamicPackage> addedDynamic;
	private final List<DynamicPackage> removedDynamic;
	private final List<Migrator> addedMigrators;
	private final List<Migrator> removedMigrators;
	private final Terminal currentTerminal;
	private final Terminal desiredTerminal;

	private PluginXmlDiff(List<GeneratedPackage> addedGenerated, List<GeneratedPackage> removedGenerated,
			List<DynamicPackage> addedDynamic, List<DynamicPackage> removedDynamic, List<Migrator> addedMigrators,
			List<Migrator> removedMigrators, Terminal currentTerminal, Terminal desiredTerminal) {
		this.addedGenerated = addedGenerated;
		this.removedGenerated = removedGenerated;
		this.addedDynamic = addedDynamic;
		this.removedDynamic = removedDynamic;
		this.addedMigrators = addedMigrators;
		this.removedMigrators = removedMigrators;
		this.currentTerminal = currentTerminal;
		this.desiredTerminal = desiredTerminal;
	}

	/** The diff that turns {@code current} into {@code desired} ({@code added} = in desired only; {@code removed} = in current only). */
	public static PluginXmlDiff between(PluginXmlModel current, PluginXmlModel desired) {
		return new PluginXmlDiff(
				minus(desired.generatedPackages(), current.generatedPackages()),
				minus(current.generatedPackages(), desired.generatedPackages()),
				minus(desired.dynamicPackages(), current.dynamicPackages()),
				minus(current.dynamicPackages(), desired.dynamicPackages()),
				minus(desired.migrators(), current.migrators()),
				minus(current.migrators(), desired.migrators()),
				current.terminal(), desired.terminal());
	}

	private static <T> List<T> minus(List<T> a, List<T> b) {
		HashSet<T> exclude = new HashSet<T>(b);
		List<T> out = new ArrayList<T>();
		for (T t : a) {
			if (!exclude.contains(t)) {
				out.add(t);
			}
		}
		return out;
	}

	public List<GeneratedPackage> addedGenerated() {
		return addedGenerated;
	}

	public List<GeneratedPackage> removedGenerated() {
		return removedGenerated;
	}

	public List<DynamicPackage> addedDynamic() {
		return addedDynamic;
	}

	public List<DynamicPackage> removedDynamic() {
		return removedDynamic;
	}

	public List<Migrator> addedMigrators() {
		return addedMigrators;
	}

	public List<Migrator> removedMigrators() {
		return removedMigrators;
	}

	public boolean terminalChanged() {
		return !Objects.equals(currentTerminal, desiredTerminal);
	}

	/** True when the two models declare exactly the same registrations (the terminal included). */
	public boolean isEmpty() {
		return addedGenerated.isEmpty() && removedGenerated.isEmpty() && addedDynamic.isEmpty()
				&& removedDynamic.isEmpty() && addedMigrators.isEmpty() && removedMigrators.isEmpty()
				&& !terminalChanged();
	}

	/** A human-readable, one-line-per-change summary ({@code + } added, {@code - } removed). */
	public String render() {
		if (isEmpty()) {
			return "no declaration changes";
		}
		StringBuilder sb = new StringBuilder();
		for (GeneratedPackage g : addedGenerated) {
			sb.append("  + generated_package ").append(g.nsUri()).append('\n');
		}
		for (GeneratedPackage g : removedGenerated) {
			sb.append("  - generated_package ").append(g.nsUri()).append('\n');
		}
		for (DynamicPackage d : addedDynamic) {
			sb.append("  + dynamic_package ").append(d.nsUri()).append('\n');
		}
		for (DynamicPackage d : removedDynamic) {
			sb.append("  - dynamic_package ").append(d.nsUri()).append('\n');
		}
		for (Migrator m : addedMigrators) {
			sb.append("  + migrator ").append(m.sourcePackageUri()).append(" -> ").append(m.targetPackageUri()).append('\n');
		}
		for (Migrator m : removedMigrators) {
			sb.append("  - migrator ").append(m.sourcePackageUri()).append(" -> ").append(m.targetPackageUri()).append('\n');
		}
		if (terminalChanged()) {
			sb.append("  terminal ").append(uriOf(currentTerminal)).append(" -> ").append(uriOf(desiredTerminal)).append('\n');
		}
		return sb.toString();
	}

	private static String uriOf(Terminal t) {
		return t == null ? "(none)" : t.nsUri();
	}
}
