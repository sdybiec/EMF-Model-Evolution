package com.humanfactor.emf.tools.render;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The framework-managed edits stamped onto a <em>frozen</em> {@code .genmodel} — a file the developer
 * otherwise owns entirely (its {@code genPackages}, codegen options, feature/class config all authored via
 * the EMF genmodel editor). When a freeze copies the living genmodel beside a snapshot, the framework re-points
 * a few things so codegen on the copy emits the version-stamped types into the right project:
 *
 * <ul>
 * <li>{@code genPackageRenames} — each frozen Ecore's root package was renamed ({@code extlibrary} →
 *     {@code extlibrary210}), so the genmodel's package-qualified intra-references ({@code
 *     labelFeature="#//extlibrary/Book/title"}) must follow;</li>
 * <li>{@code modelDirectory} — the legacy project's source root, so codegen lands the frozen types there
 *     rather than in the living project the genmodel was copied from (Option B split);</li>
 * <li>{@code modelPluginID} / {@code complianceLevel} — re-identify the copy as the legacy plug-in with a
 *     matching execution environment, rather than inheriting the living model's identity.</li>
 * </ul>
 *
 * <p>All fields are optional: a null / blank attribute or an empty rename map leaves that edit unapplied.
 * {@link GenmodelRenderer#reconcile} applies them as targeted edits, preserving everything else in the file.
 * The cross-package Ecore-reference relocation ({@code ../../<segment>/<version>/}) is <em>not</em> here — it
 * is shared with the Ecore snapshots and applied by the freeze engine before this. See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §5 / §13.4 (genmodel is the "hard case").
 */
public record GenmodelModel(Map<String, String> genPackageRenames, String modelDirectory, String modelPluginID,
		String complianceLevel) {

	public GenmodelModel {
		genPackageRenames = genPackageRenames == null ? Map.of()
				: Collections.unmodifiableMap(new LinkedHashMap<String, String>(genPackageRenames));
	}
}
