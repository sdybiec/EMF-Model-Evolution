package com.humanfactor.emf.tools.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The framework-managed headers of a bundle's {@code META-INF/MANIFEST.MF}: the {@code Require-Bundle} entries
 * the generated code needs, the {@code Export-Package} entries a dependent bundle must see as API, and a
 * {@code Bundle-RequiredExecutionEnvironment} floor. This models only what the framework owns; the bundle's
 * identity headers ({@code Bundle-SymbolicName}, {@code Bundle-Version}, {@code Import-Package}, …) and every
 * other line are developer-owned and preserved by {@link ManifestRenderer#reconcile}, which folds the managed
 * entries in <em>additively</em> (matched by symbolic name / package name, ignoring any version range or
 * directive) rather than rewriting the header wholesale. See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §5.
 *
 * <p>Immutable; the lists are defensively copied. An empty list / null EE means "not managed" (that header is
 * left untouched on reconcile).
 */
public record ManifestModel(List<String> requireBundle, List<String> exportPackage,
		String minimumExecutionEnvironment) {

	public ManifestModel {
		requireBundle = copy(requireBundle);
		exportPackage = copy(exportPackage);
	}

	private static List<String> copy(List<String> list) {
		return list == null ? List.of() : Collections.unmodifiableList(new ArrayList<String>(list));
	}

	/** Just the {@code Require-Bundle} entries to ensure. */
	public static ManifestModel ofRequireBundle(List<String> bundleSymbolicNames) {
		return new ManifestModel(bundleSymbolicNames, List.of(), null);
	}

	/** Just the {@code Export-Package} entries to ensure. */
	public static ManifestModel ofExportPackage(List<String> packages) {
		return new ManifestModel(List.of(), packages, null);
	}

	/** Just a {@code Bundle-RequiredExecutionEnvironment} floor to raise to. */
	public static ManifestModel ofMinimumExecutionEnvironment(String minimumEe) {
		return new ManifestModel(List.of(), List.of(), minimumEe);
	}
}
