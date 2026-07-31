package com.humanfactor.emf.tools.render;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.SplitLayout;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineageImporter;
import com.humanfactor.emf.tools.model.LineagePlan;
import com.humanfactor.emf.tools.ScaffoldException;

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
	private final SettingsMarkerPlan settingsMarkerPlan;

	private ProjectReconcile(LineagePlan lineagePlan, ManifestPlan manifestPlan,
			BuildPropertiesPlan buildPropertiesPlan, SettingsMarkerPlan settingsMarkerPlan) {
		this.lineagePlan = lineagePlan;
		this.manifestPlan = manifestPlan;
		this.buildPropertiesPlan = buildPropertiesPlan;
		this.settingsMarkerPlan = settingsMarkerPlan;
	}

	/** Plans a single-project bundle's three artifacts from its module root and the spec. */
	public static ProjectReconcile forSingleProject(EModelProjectSpec spec, Path moduleRoot)
			throws ScaffoldException, IOException {
		Path pluginXml = BundleLayout.of(spec).pluginXml(moduleRoot);
		return new ProjectReconcile(
				LineagePlan.forSingleProject(pluginXml),
				ManifestPlan.forSingleProject(spec, moduleRoot),
				BuildPropertiesPlan.forSingleProject(spec, moduleRoot),
				SettingsMarkerPlan.empty());
	}

	/**
	 * Plans a reconcile of an EModel project's <b>own</b> bundle from its {@link EModelSettings} — the
	 * convenience the drift <em>check</em> and its reconcile quick-fix share, so both derive the spec the same
	 * way. It reconciles the project's single bundle at {@code projectRoot}: the {@code plugin.xml} there, its
	 * manifest, and its {@code build.properties}. The only spec fields a single-bundle reconcile reads are the
	 * model identity ({@code modelName} / {@code basePackage}), the packaging (native PDE vs Maven/Tycho), and
	 * whether the tip is generated — the last read straight from the tip kind of the lineage reconstructed out
	 * of the {@code plugin.xml}, so the manifest exports the tip package only when there is a generated one. For
	 * a split's living/model project this reconciles the living bundle (the one the EModel nature sits on); the
	 * legacy/migration siblings, separate projects, reconcile via their own roots (or {@link #forSplit}).
	 *
	 * @throws ScaffoldException when the project has no reconstructable model (no {@code plugin.xml} registrations)
	 */
	public static ProjectReconcile forProjectBundle(Path projectRoot, EModelSettings settings)
			throws ScaffoldException, IOException {
		EModelProjectSpec.PackagingStyle packaging = SplitLayout.isNativePde(settings)
				? EModelProjectSpec.PackagingStyle.PDE : EModelProjectSpec.PackagingStyle.MAVEN;
		Path pluginXml = BundleLayout.of(packaging).pluginXml(projectRoot);
		Lineage lineage = LineageImporter.fromSingleProject(pluginXml);
		boolean generated = lineage.livingVersion() != null
				&& lineage.livingVersion().kind() == Lineage.Kind.GENERATED;
		EModelProjectSpec spec = new EModelProjectSpec()
				.setModelName(settings.get(EModelSettings.MODEL_NAME))
				.setBasePackage(settings.get(EModelSettings.BASE_PACKAGE))
				.setGenerated(generated)
				.setPackaging(packaging);
		return forSingleProject(spec, projectRoot);
	}

	/** Plans the three split bundles' artifacts from their module roots and the spec (any module may be absent → blank). */
	public static ProjectReconcile forSplit(EModelProjectSpec spec, Path livingRoot, Path legacyRoot,
			Path migrationRoot) throws ScaffoldException, IOException {
		BundleLayout layout = BundleLayout.of(spec);
		return new ProjectReconcile(
				LineagePlan.forSplit(layout.pluginXml(livingRoot), layout.pluginXml(legacyRoot),
						layout.pluginXml(migrationRoot)),
				ManifestPlan.forSplit(spec, livingRoot, legacyRoot, migrationRoot),
				BuildPropertiesPlan.forSplit(spec, livingRoot, legacyRoot, migrationRoot),
				SettingsMarkerPlan.forSplit(livingRoot, legacyRoot, migrationRoot));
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

	/** The sibling role-marker sub-plan ({@code .settings}); empty for a single project. */
	public SettingsMarkerPlan settingsMarkerPlan() {
		return settingsMarkerPlan;
	}

	/** True when all sub-plans are clean — the project needs no reconcile at all. */
	public boolean isClean() {
		return lineagePlan.isClean() && manifestPlan.isClean() && buildPropertiesPlan.isClean()
				&& settingsMarkerPlan.isClean();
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
		for (SettingsMarkerPlan.Marker m : settingsMarkerPlan.changed()) {
			out.add(m.path());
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
		written.addAll(settingsMarkerPlan.apply());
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
		if (!settingsMarkerPlan.isClean()) {
			sb.append(".settings (role markers):\n").append(indent(settingsMarkerPlan.render()));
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
