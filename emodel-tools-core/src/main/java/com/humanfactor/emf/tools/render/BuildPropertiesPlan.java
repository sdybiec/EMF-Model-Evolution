package com.humanfactor.emf.tools.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;

/**
 * A plan for reconciling an existing project's {@code build.properties}(s) with the framework-managed {@code
 * bin.includes} its packaging requires — the third artifact of the spec-driven reconcile family, alongside
 * {@link LineagePlan} ({@code plugin.xml}) and {@link ManifestPlan} ({@code MANIFEST.MF}). Each bundle's managed
 * shipping set comes from {@link BundleLayout#managedBinIncludes} (the layout half: {@code META-INF/}, the bundle
 * root, and — for a native-PDE corpus bundle — {@code model/}), folded into the existing file <em>additively</em>
 * via {@link BuildPropertiesRenderer#reconcile} so every developer-added entry (icons, {@code about.html},
 * schemas) is preserved. The {@code jre.compilation.profile} floor is left untouched (it is raised separately at
 * freeze time, matching the manifest's execution-environment floor).
 *
 * <p>A {@code build.properties} is a PDE/Tycho artifact; a bundle without one is simply not part of the plan. So
 * the {@link Path} factories skip an absent file (they never create one — mirroring {@link
 * BuildPropertiesEngine}'s no-op-when-absent semantics), and whether a bundle even carries a {@code
 * build.properties} stays a packaging decision the scaffold already made. Like its siblings the plan is computed
 * <b>read-only</b>, retaining each bundle's path so an explicit {@link #apply()} writes the reconciled content
 * back — the plan/apply split behind a {@code --dry-run} reconcile. See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §5/§8.
 */
public final class BuildPropertiesPlan {

	private static final String BUILD_PROPERTIES = "build.properties";

	/** The plan for one bundle: its role, what a reconcile would add, and the reconciled content it should have. */
	public static final class BundlePlan {
		private final Role role;
		private final BuildPropertiesRenderer.Reconciliation reconciliation;
		private final String currentContent;
		private final Path path;

		BundlePlan(Role role, BuildPropertiesRenderer.Reconciliation reconciliation, String currentContent, Path path) {
			this.role = role;
			this.reconciliation = reconciliation;
			this.currentContent = currentContent;
			this.path = path;
		}

		public Role role() {
			return role;
		}

		/** What the reconcile added, plus the resulting content. */
		public BuildPropertiesRenderer.Reconciliation reconciliation() {
			return reconciliation;
		}

		public String currentContent() {
			return currentContent;
		}

		/** The canonical, reconciled content this bundle should have (managed {@code bin.includes} unioned in, foreign kept). */
		public String desiredContent() {
			return reconciliation.content();
		}

		/** The file this bundle was read from, or {@code null} when the plan was built from a content string. */
		public Path path() {
			return path;
		}

		/** True when a reconcile would rewrite the file (a managed {@code bin.includes} entry is missing). */
		public boolean bytesWouldChange() {
			return reconciliation.isChanged();
		}

		/** True when the file already carries every managed {@code bin.includes} entry — nothing to do. */
		public boolean isClean() {
			return !bytesWouldChange();
		}
	}

	/** One source bundle for the plan: its role, the managed entries it needs, its current content, and the file it came from. */
	private record Source(Role role, List<String> managedBinIncludes, String content, Path path) {
	}

	private final EModelProjectSpec spec;
	private final List<BundlePlan> bundles;

	private BuildPropertiesPlan(EModelProjectSpec spec, List<BundlePlan> bundles) {
		this.spec = spec;
		this.bundles = bundles;
	}

	/** Plans a single-project bundle's {@code build.properties} from its content and the spec. */
	public static BuildPropertiesPlan forSingleProject(EModelProjectSpec spec, String buildProperties) {
		return build(spec, List.of(new Source(Role.MODEL, managed(spec, Role.MODEL), buildProperties, null)));
	}

	/** Plans the three split bundles' {@code build.properties} from their content (any may be blank). */
	public static BuildPropertiesPlan forSplit(EModelProjectSpec spec, String livingProps, String legacyProps,
			String migrationProps) {
		return build(spec, List.of(
				new Source(Role.LIVING, managed(spec, Role.LIVING), livingProps, null),
				new Source(Role.LEGACY, managed(spec, Role.LEGACY), legacyProps, null),
				new Source(Role.MIGRATION, managed(spec, Role.MIGRATION), migrationProps, null)));
	}

	/**
	 * Plans a single-project bundle's {@code build.properties} from its module root (retains the path for {@link
	 * #apply()}); an absent file is skipped — the plan then has no bundles and is clean.
	 */
	public static BuildPropertiesPlan forSingleProject(EModelProjectSpec spec, Path moduleRoot) throws IOException {
		List<Source> sources = new ArrayList<Source>();
		addFileSource(sources, spec, Role.MODEL, moduleRoot);
		return build(spec, sources);
	}

	/**
	 * Plans the three split bundles' {@code build.properties} from their module roots (paths retained). A bundle
	 * whose module has no {@code build.properties} is skipped rather than created.
	 */
	public static BuildPropertiesPlan forSplit(EModelProjectSpec spec, Path livingRoot, Path legacyRoot,
			Path migrationRoot) throws IOException {
		List<Source> sources = new ArrayList<Source>();
		addFileSource(sources, spec, Role.LIVING, livingRoot);
		addFileSource(sources, spec, Role.LEGACY, legacyRoot);
		addFileSource(sources, spec, Role.MIGRATION, migrationRoot);
		return build(spec, sources);
	}

	private static void addFileSource(List<Source> sources, EModelProjectSpec spec, Role role, Path moduleRoot)
			throws IOException {
		Path file = moduleRoot.resolve(BUILD_PROPERTIES);
		if (Files.isRegularFile(file)) {
			sources.add(new Source(role, managed(spec, role),
					new String(Files.readAllBytes(file), StandardCharsets.UTF_8), file));
		}
	}

	/**
	 * The managed {@code bin.includes} for a role. Every bundle in a lineage ({@code MODEL} / {@code LIVING} /
	 * {@code LEGACY} / {@code MIGRATION}) carries the Ecore corpus, so all ship {@code model/} on native PDE — the
	 * {@code role} parameter is kept for symmetry with the sibling plans (a dedicated runtime bundle, which ships
	 * no corpus, is not a lineage role).
	 */
	private static List<String> managed(EModelProjectSpec spec, Role role) {
		return BundleLayout.of(spec).managedBinIncludes(true);
	}

	private static BuildPropertiesPlan build(EModelProjectSpec spec, List<Source> sources) {
		List<BundlePlan> plans = new ArrayList<BundlePlan>();
		for (Source s : sources) {
			String current = s.content() == null ? "" : s.content();
			BuildPropertiesRenderer.Reconciliation reconciliation = BuildPropertiesRenderer.reconcile(current,
					BuildPropertiesModel.ofBinIncludes(s.managedBinIncludes()));
			plans.add(new BundlePlan(s.role(), reconciliation, current, s.path()));
		}
		return new BuildPropertiesPlan(spec, plans);
	}

	/** The spec the managed content was projected from. */
	public EModelProjectSpec spec() {
		return spec;
	}

	public List<BundlePlan> bundles() {
		return bundles;
	}

	/** The bundles a reconcile would rewrite (a managed {@code bin.includes} entry is missing). */
	public List<BundlePlan> changed() {
		List<BundlePlan> out = new ArrayList<BundlePlan>();
		for (BundlePlan b : bundles) {
			if (b.bytesWouldChange()) {
				out.add(b);
			}
		}
		return out;
	}

	/** True when every bundle already ships its managed {@code bin.includes} — the project needs no reconcile. */
	public boolean isClean() {
		for (BundlePlan b : bundles) {
			if (!b.isClean()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Applies the plan: writes each changed bundle's {@link BundlePlan#desiredContent() reconciled content} back
	 * to its {@link BundlePlan#path() file}. The deliberate write step of the plan/apply split — a caller runs it
	 * only after inspecting the plan (or omits it for a {@code --dry-run}). A no-op for a bundle with no path (a
	 * plan built from content strings) or one already clean. Returns the files written.
	 */
	public List<Path> apply() throws IOException {
		List<Path> written = new ArrayList<Path>();
		for (BundlePlan b : bundles) {
			if (b.path() != null && b.bytesWouldChange()) {
				if (b.path().getParent() != null) {
					Files.createDirectories(b.path().getParent());
				}
				Files.write(b.path(), b.desiredContent().getBytes(StandardCharsets.UTF_8));
				written.add(b.path());
			}
		}
		return written;
	}

	/** A human-readable report: per bundle, the managed {@code bin.includes} entries a reconcile would add. */
	public String render() {
		if (isClean()) {
			return "clean — every bundle ships its managed bin.includes";
		}
		StringBuilder sb = new StringBuilder();
		for (BundlePlan b : bundles) {
			if (b.isClean()) {
				continue;
			}
			sb.append(b.role());
			if (b.path() != null) {
				sb.append(" (").append(b.path()).append(')');
			}
			sb.append(":\n");
			sb.append("  + bin.includes: ")
					.append(String.join(", ", b.reconciliation().addedBinIncludes())).append('\n');
		}
		return sb.toString();
	}
}
