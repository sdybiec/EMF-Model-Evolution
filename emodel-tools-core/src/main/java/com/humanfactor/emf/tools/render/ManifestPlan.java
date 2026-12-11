package com.humanfactor.emf.tools.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.render.BundleDependencies.Requirements;
import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;

/**
 * A plan for reconciling an existing project's {@code META-INF/MANIFEST.MF}(s) with the managed bundle-dependency
 * content the framework requires — the content-half counterpart to {@link LineagePlan}. Where {@link LineagePlan}
 * reconciles the framework-owned {@code plugin.xml} registrations against a {@link Lineage} imported from the
 * project, this reconciles the framework-owned manifest headers ({@code Require-Bundle} / {@code Export-Package})
 * against the {@link BundleDependencies} projection keyed on the {@link EModelProjectSpec}.
 *
 * <p>The two plans are keyed differently on purpose: a {@link Lineage} is fully recoverable from a project's
 * {@code plugin.xml}s (the versions and steps are declared there), but a bundle's <em>dependency</em> content
 * (its base package, sibling BSNs, and whether the tip is generated) is spec-level knowledge a {@code
 * plugin.xml} doesn't carry — so {@code ManifestPlan} takes the {@link EModelProjectSpec} directly. Per role it
 * asks {@link BundleDependencies} for the {@link Requirements} and folds them into the existing manifest
 * <em>additively</em> via {@link ManifestRenderer#reconcile} (developer-owned headers preserved), never touching
 * the execution-environment floor (that is raised separately at freeze time).
 *
 * <p>Like {@link LineagePlan}, the plan is computed <b>read-only</b>; when built from files the per-bundle path
 * is retained so a subsequent, explicit {@link #apply()} writes the reconciled content back — the plan/apply
 * split behind a {@code --dry-run} reconcile. See {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §5/§8.
 */
public final class ManifestPlan {

	private static final String MANIFEST_PATH = "META-INF/MANIFEST.MF";

	/** The plan for one bundle: its role, what a reconcile would add, and the reconciled content it should have. */
	public static final class BundlePlan {
		private final Role role;
		private final ManifestRenderer.Reconciliation reconciliation;
		private final String currentContent;
		private final Path path;

		BundlePlan(Role role, ManifestRenderer.Reconciliation reconciliation, String currentContent, Path path) {
			this.role = role;
			this.reconciliation = reconciliation;
			this.currentContent = currentContent;
			this.path = path;
		}

		public Role role() {
			return role;
		}

		/** What the reconcile added / raised, plus the resulting content. */
		public ManifestRenderer.Reconciliation reconciliation() {
			return reconciliation;
		}

		public String currentContent() {
			return currentContent;
		}

		/** The canonical, reconciled content this bundle should have (managed headers unioned in, foreign kept). */
		public String desiredContent() {
			return reconciliation.content();
		}

		/** The file this bundle was read from, or {@code null} when the plan was built from content strings. */
		public Path path() {
			return path;
		}

		/** True when a reconcile would rewrite the manifest (a managed entry is missing, or the EE floor rises). */
		public boolean bytesWouldChange() {
			return reconciliation.isChanged();
		}

		/** True when the manifest already carries every managed entry — nothing to do. */
		public boolean isClean() {
			return !bytesWouldChange();
		}
	}

	/** One source bundle for the plan: its role, the managed content it needs, its current manifest, and the file it came from. */
	private record Source(Role role, Requirements requirements, String content, Path path) {
	}

	private final EModelProjectSpec spec;
	private final List<BundlePlan> bundles;

	private ManifestPlan(EModelProjectSpec spec, List<BundlePlan> bundles) {
		this.spec = spec;
		this.bundles = bundles;
	}

	/** Plans a single-project bundle's manifest from its content and the spec. */
	public static ManifestPlan forSingleProject(EModelProjectSpec spec, String manifest) {
		return build(spec, List.of(new Source(Role.MODEL, BundleDependencies.model(spec), manifest, null)));
	}

	/** Plans the three split bundles' manifests from their content (any may be blank). */
	public static ManifestPlan forSplit(EModelProjectSpec spec, String livingManifest, String legacyManifest,
			String migrationManifest) {
		return build(spec, splitSources(spec, livingManifest, legacyManifest, migrationManifest,
				null, null, null));
	}

	/**
	 * Plans a single-project bundle's manifest from its module root (retains the path for {@link #apply()}). A
	 * Maven module with no manifest of its own has nothing to plan, unless it is a Tycho module ({@code
	 * eclipse-plugin}), whose manifest is a source file: a {@code bundle} module's manifest is written by the
	 * maven-bundle-plugin at build time, from the pom, and a {@code jar} module (an adopted ordinary project) is
	 * not an OSGi bundle at all.
	 */
	public static ManifestPlan forSingleProject(EModelProjectSpec spec, Path moduleRoot) throws IOException {
		Path manifest = moduleRoot.resolve(MANIFEST_PATH);
		if (!Files.isRegularFile(manifest) && isMavenModuleWithoutSourceManifest(moduleRoot)) {
			return build(spec, List.of());
		}
		return build(spec,
				List.of(new Source(Role.MODEL, BundleDependencies.model(spec), readOrEmpty(manifest), manifest)));
	}

	/** Plans the three split bundles' manifests from their module roots (any may be absent → blank; paths retained). */
	public static ManifestPlan forSplit(EModelProjectSpec spec, Path livingRoot, Path legacyRoot, Path migrationRoot)
			throws IOException {
		Path living = livingRoot.resolve(MANIFEST_PATH);
		Path legacy = legacyRoot.resolve(MANIFEST_PATH);
		Path migration = migrationRoot.resolve(MANIFEST_PATH);
		return build(spec, splitSources(spec, readOrEmpty(living), readOrEmpty(legacy), readOrEmpty(migration),
				living, legacy, migration));
	}

	private static List<Source> splitSources(EModelProjectSpec spec, String livingManifest, String legacyManifest,
			String migrationManifest, Path livingPath, Path legacyPath, Path migrationPath) {
		Requirements migration = BundleDependencies.migration(spec, ProjectScaffold.modelArtifactId(spec),
				ProjectScaffold.migrationBasePackage(spec));
		List<Source> sources = new ArrayList<Source>();
		sources.add(new Source(Role.LIVING, BundleDependencies.model(spec), livingManifest, livingPath));
		sources.add(new Source(Role.LEGACY, BundleDependencies.legacy(), legacyManifest, legacyPath));
		sources.add(new Source(Role.MIGRATION, migration, migrationManifest, migrationPath));
		return sources;
	}

	/** True for a Maven module that is not a Tycho one: its manifest, if any, is not a file in the source tree. */
	private static boolean isMavenModuleWithoutSourceManifest(Path moduleRoot) throws IOException {
		Path pom = moduleRoot.resolve("pom.xml");
		return Files.isRegularFile(pom) && !new String(Files.readAllBytes(pom), java.nio.charset.StandardCharsets.UTF_8)
				.contains("<packaging>eclipse-");
	}

	private static ManifestPlan build(EModelProjectSpec spec, List<Source> sources) {
		List<BundlePlan> plans = new ArrayList<BundlePlan>();
		for (Source s : sources) {
			String current = s.content() == null ? "" : s.content();
			ManifestModel model = new ManifestModel(s.requirements().requireBundle(),
					s.requirements().exportPackage(), null);
			ManifestRenderer.Reconciliation reconciliation = ManifestRenderer.reconcile(current, model);
			plans.add(new BundlePlan(s.role(), reconciliation, current, s.path()));
		}
		return new ManifestPlan(spec, plans);
	}

	/** The spec the managed content was projected from. */
	public EModelProjectSpec spec() {
		return spec;
	}

	public List<BundlePlan> bundles() {
		return bundles;
	}

	/** The bundles a reconcile would rewrite (a managed dependency entry is missing). */
	public List<BundlePlan> changed() {
		List<BundlePlan> out = new ArrayList<BundlePlan>();
		for (BundlePlan b : bundles) {
			if (b.bytesWouldChange()) {
				out.add(b);
			}
		}
		return out;
	}

	/** True when every bundle already carries its managed dependency content — the project needs no reconcile. */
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

	/** A human-readable report: per bundle, the managed {@code Require-Bundle} / {@code Export-Package} a reconcile would add. */
	public String render() {
		if (isClean()) {
			return "clean — every bundle carries its managed dependency content";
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
			ManifestRenderer.Reconciliation r = b.reconciliation();
			if (!r.addedRequireBundle().isEmpty()) {
				sb.append("  + Require-Bundle: ").append(String.join(", ", r.addedRequireBundle())).append('\n');
			}
			if (!r.addedExportPackage().isEmpty()) {
				sb.append("  + Export-Package: ").append(String.join(", ", r.addedExportPackage())).append('\n');
			}
		}
		return sb.toString();
	}

	private static String readOrEmpty(Path p) throws IOException {
		return p != null && Files.isRegularFile(p) ? new String(Files.readAllBytes(p), StandardCharsets.UTF_8) : "";
	}
}
