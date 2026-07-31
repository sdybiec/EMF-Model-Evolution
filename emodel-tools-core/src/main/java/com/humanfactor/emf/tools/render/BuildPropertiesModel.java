package com.humanfactor.emf.tools.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The framework-managed content of a bundle's {@code build.properties}: the {@code source..} / {@code
 * output..} compile roots (for a green-field render), the {@code bin.includes} entries the bundle must ship
 * (so its {@code .ecore}s / {@code plugin.xml} / {@code .evolution} land in the built bundle), and an optional
 * {@code jre.compilation.profile}. This models only what the framework owns; everything else in a real file —
 * foreign keys, and any {@code bin.includes} entry a developer added — is preserved by {@link
 * BuildPropertiesRenderer#reconcile}, which <em>unions</em> the managed entries in rather than replacing the
 * value wholesale. See {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §5.
 *
 * <p>Immutable; the {@code binIncludes} list is defensively copied. A null {@code source} / {@code output} /
 * {@code jreCompilationProfile} means "not managed" (omitted from a green-field render, untouched on reconcile).
 */
public record BuildPropertiesModel(String source, String output, List<String> binIncludes,
		String jreCompilationProfile) {

	public BuildPropertiesModel {
		binIncludes = binIncludes == null ? List.of()
				: Collections.unmodifiableList(new ArrayList<String>(binIncludes));
	}

	/** Just the {@code bin.includes} entries to ensure (no source/output/profile) — the common reconcile input. */
	public static BuildPropertiesModel ofBinIncludes(List<String> entries) {
		return new BuildPropertiesModel(null, null, entries, null);
	}

	/** Just a {@code jre.compilation.profile} to ensure (no source/output/bin.includes). */
	public static BuildPropertiesModel ofJreProfile(String profile) {
		return new BuildPropertiesModel(null, null, List.of(), profile);
	}
}
