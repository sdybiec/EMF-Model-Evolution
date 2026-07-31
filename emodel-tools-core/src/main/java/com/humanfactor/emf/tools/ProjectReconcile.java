package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The combined full-project reconcile: one read-only plan over all three framework-owned artifacts of a bundle
 * — its {@code plugin.xml} ({@link LineagePlan}), its {@code META-INF/MANIFEST.MF} ({@link ManifestPlan}), and
 * its {@code build.properties} ({@link BuildPropertiesPlan}) — computed from the single <em>spec-plus-lineage</em>
 * pair and reported / applied as one unit behind a {@code --dry-run} flag. This is the composite the three plans
 * were built toward (§14.11): a caller points it at a project's module root(s) and the spec, inspects the plan,
 * then applies it (or omits the apply for a dry run).
 *
 * <p>The module root is the one input that resolves all three artifacts: the {@code plugin.xml} sits at {@link
 * BundleLayout#pluginXml} (packaging-dependent), the manifest at {@code META-INF/MANIFEST.MF}, and the {@code
 * build.properties} at the module root — so callers give a module root per bundle rather than three separate
 * paths. Each sub-plan keeps its own semantics (framework-owned {@code plugin.xml} re-emitted wholesale;
 * developer-owned manifest / {@code build.properties} reconciled additively; an absent {@code build.properties}
 * skipped), and {@code ProjectReconcile} only aggregates their {@link #isClean()} / {@link #changed()} / {@link
 * #apply()} / {@link #render()}. See {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §5/§8/§14.
 */
public final class ProjectReconcile {

	private final LineagePlan lineagePlan;
	private final ManifestPlan manifestPlan;
	private final BuildPropertiesPlan buildPropertiesPlan;

	private ProjectReconcile(LineagePlan lineagePlan, ManifestPlan manifestPlan,
			BuildPropertiesPlan buildPropertiesPlan) {
		this.lineagePlan = lineagePlan;
		this.manifestPlan = manifestPlan;
		this.buildPropertiesPlan = buildPropertiesPlan;
	}

	/** Plans a single-project bundle's three artifacts from its module root and the spec. */
	public static ProjectReconcile forSingleProject(EModelProjectSpec spec, Path moduleRoot)
			throws ScaffoldException, IOException {
		Path pluginXml = BundleLayout.of(spec).pluginXml(moduleRoot);
		return new ProjectReconcile(
				LineagePlan.forSingleProject(pluginXml),
				ManifestPlan.forSingleProject(spec, moduleRoot),
				BuildPropertiesPlan.forSingleProject(spec, moduleRoot));
	}

	/** Plans the three split bundles' artifacts from their module roots and the spec (any module may be absent → blank). */
	public static ProjectReconcile forSplit(EModelProjectSpec spec, Path livingRoot, Path legacyRoot,
			Path migrationRoot) throws ScaffoldException, IOException {
		BundleLayout layout = BundleLayout.of(spec);
		return new ProjectReconcile(
				LineagePlan.forSplit(layout.pluginXml(livingRoot), layout.pluginXml(legacyRoot),
						layout.pluginXml(migrationRoot)),
				ManifestPlan.forSplit(spec, livingRoot, legacyRoot, migrationRoot),
				BuildPropertiesPlan.forSplit(spec, livingRoot, legacyRoot, migrationRoot));
	}

	/** The {@code plugin.xml} sub-plan. */
	public LineagePlan lineagePlan() {
		return lineagePlan;
	}

	/** The {@code MANIFEST.MF} sub-plan. */
	public ManifestPlan manifestPlan() {
		return manifestPlan;
	}

	/** The {@code build.properties} sub-plan. */
	public BuildPropertiesPlan buildPropertiesPlan() {
		return buildPropertiesPlan;
	}

	/** True when all three sub-plans are clean — the project needs no reconcile at all. */
	public boolean isClean() {
		return lineagePlan.isClean() && manifestPlan.isClean() && buildPropertiesPlan.isClean();
	}

	/** Every file a reconcile would rewrite, across all three artifacts (paths only; a content-only plan has none). */
	public List<Path> changed() {
		List<Path> out = new ArrayList<Path>();
		for (LineagePlan.BundlePlan b : lineagePlan.changed()) {
			if (b.path() != null) {
				out.add(b.path());
			}
		}
		for (ManifestPlan.BundlePlan b : manifestPlan.changed()) {
			if (b.path() != null) {
				out.add(b.path());
			}
		}
		for (BuildPropertiesPlan.BundlePlan b : buildPropertiesPlan.changed()) {
			if (b.path() != null) {
				out.add(b.path());
			}
		}
		return out;
	}

	/**
	 * Applies all three sub-plans in turn — writing each changed {@code plugin.xml}, then {@code MANIFEST.MF},
	 * then {@code build.properties} back to disk — and returns every file written. The deliberate write step of
	 * the plan/apply split; a {@code --dry-run} caller inspects {@link #render()} / {@link #changed()} and skips
	 * this. The three artifacts are independent files, so the order is immaterial.
	 */
	public List<Path> apply() throws IOException {
		List<Path> written = new ArrayList<Path>();
		written.addAll(lineagePlan.apply());
		written.addAll(manifestPlan.apply());
		written.addAll(buildPropertiesPlan.apply());
		return written;
	}

	/** A combined report: each non-clean artifact's own report under its heading, or "clean" when nothing to do. */
	public String render() {
		if (isClean()) {
			return "clean — every managed artifact is canonical and consistent with the model";
		}
		StringBuilder sb = new StringBuilder();
		if (!lineagePlan.isClean()) {
			sb.append("plugin.xml:\n").append(indent(lineagePlan.render()));
		}
		if (!manifestPlan.isClean()) {
			sb.append("MANIFEST.MF:\n").append(indent(manifestPlan.render()));
		}
		if (!buildPropertiesPlan.isClean()) {
			sb.append("build.properties:\n").append(indent(buildPropertiesPlan.render()));
		}
		return sb.toString();
	}

	private static String indent(String report) {
		StringBuilder sb = new StringBuilder();
		for (String line : report.split("\n", -1)) {
			if (!line.isEmpty()) {
				sb.append("  ").append(line);
			}
			sb.append('\n');
		}
		return sb.toString();
	}
}
