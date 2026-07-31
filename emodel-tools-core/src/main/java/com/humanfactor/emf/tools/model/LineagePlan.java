package com.humanfactor.emf.tools.model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * A plan for reconciling an existing project's {@code plugin.xml}(s) with the canonical model imported from
 * them — the practical join of {@link LineageImporter} (read reality) and {@link Lineage#pluginXmlModel}
 * (project desired). For each bundle it reports two independent kinds of drift:
 *
 * <ul>
 * <li><b>declaration drift</b> ({@link BundlePlan#diff}) — the managed registrations genuinely disagree
 *     with the canonical projection: a version declared as both dynamic and generated, an extension routed
 *     to the wrong bundle, a duplicate. This is the semantically meaningful drift;</li>
 * <li><b>formatting drift</b> ({@link BundlePlan#bytesWouldChange}) — the declarations are correct but the
 *     file is not in canonical form (blank lines, attribute order), so a reconcile would rewrite it.</li>
 * </ul>
 *
 * <p>The plan itself is computed <b>read-only</b> — it renders the {@link BundlePlan#desiredContent()
 * reconciled content} each bundle should have (foreign extensions preserved) without touching disk. When a
 * plan is built from files ({@link #forSingleProject(Path)} / {@link #forSplit(Path, Path, Path)}), it retains
 * each bundle's path so a subsequent, explicit {@link #apply()} can write the reconciled content back — the
 * plan/apply split behind a {@code --dry-run} reconcile. See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §6.
 */
public final class LineagePlan {

	/** The plan for one bundle: its diff, its current content, and the canonical content a reconcile would write. */
	public static final class BundlePlan {
		private final Role role;
		private final PluginXmlDiff diff;
		private final String currentContent;
		private final String desiredContent;
		private final Path path;

		BundlePlan(Role role, PluginXmlDiff diff, String currentContent, String desiredContent, Path path) {
			this.role = role;
			this.diff = diff;
			this.currentContent = currentContent;
			this.desiredContent = desiredContent;
			this.path = path;
		}

		public Role role() {
			return role;
		}

		public PluginXmlDiff diff() {
			return diff;
		}

		public String currentContent() {
			return currentContent;
		}

		/** The canonical, reconciled content this bundle should have (managed extensions rewritten, foreign kept). */
		public String desiredContent() {
			return desiredContent;
		}

		/** The file this bundle was read from, or {@code null} when the plan was built from content strings. */
		public Path path() {
			return path;
		}

		/** True when a reconcile would rewrite the file (declaration drift, or formatting alone). */
		public boolean bytesWouldChange() {
			return !currentContent.equals(desiredContent);
		}

		/** True when the bundle is already canonical and consistent with the model — nothing to do. */
		public boolean isClean() {
			return diff.isEmpty() && !bytesWouldChange();
		}
	}

	/** One source bundle for the plan: its role, its content, and the file it came from (null for a content string). */
	private record Source(Role role, String content, Path path) {
	}

	private final Lineage lineage;
	private final List<BundlePlan> bundles;

	private LineagePlan(Lineage lineage, List<BundlePlan> bundles) {
		this.lineage = lineage;
		this.bundles = bundles;
	}

	/** Plans a single-project bundle from its {@code plugin.xml} content. */
	public static LineagePlan forSingleProject(String pluginXml) throws ScaffoldException {
		return build(LineageImporter.fromSingleProject(pluginXml),
				List.of(new Source(Role.MODEL, pluginXml, null)));
	}

	/** Plans the three split bundles from their {@code plugin.xml} content (any may be blank). */
	public static LineagePlan forSplit(String livingXml, String legacyXml, String migrationXml)
			throws ScaffoldException {
		return build(LineageImporter.fromSplit(livingXml, legacyXml, migrationXml), List.of(
				new Source(Role.LIVING, livingXml, null),
				new Source(Role.LEGACY, legacyXml, null),
				new Source(Role.MIGRATION, migrationXml, null)));
	}

	/** Plans a single-project bundle from a {@code plugin.xml} file (retains the path for {@link #apply()}). */
	public static LineagePlan forSingleProject(Path pluginXml) throws ScaffoldException, IOException {
		return build(LineageImporter.fromSingleProject(readOrEmpty(pluginXml)),
				List.of(new Source(Role.MODEL, readOrEmpty(pluginXml), pluginXml)));
	}

	/** Plans the three split bundles from their {@code plugin.xml} files (any may be absent → blank; paths retained). */
	public static LineagePlan forSplit(Path livingXml, Path legacyXml, Path migrationXml)
			throws ScaffoldException, IOException {
		return build(LineageImporter.fromSplit(readOrEmpty(livingXml), readOrEmpty(legacyXml), readOrEmpty(migrationXml)),
				List.of(
						new Source(Role.LIVING, readOrEmpty(livingXml), livingXml),
						new Source(Role.LEGACY, readOrEmpty(legacyXml), legacyXml),
						new Source(Role.MIGRATION, readOrEmpty(migrationXml), migrationXml)));
	}

	private static LineagePlan build(Lineage lineage, List<Source> sources) throws ScaffoldException {
		List<BundlePlan> plans = new ArrayList<BundlePlan>();
		for (Source s : sources) {
			String current = s.content() == null ? "" : s.content();
			boolean blank = current.trim().isEmpty();
			PluginXmlModel currentModel = blank
					? new PluginXmlModel(List.of(), List.of(), List.of(), null) : PluginXmlModel.parse(current);
			PluginXmlModel desired = lineage.pluginXmlModel(s.role());
			PluginXmlDiff diff = PluginXmlDiff.between(currentModel, desired);
			String desiredContent = PluginXmlRenderer.reconcile(blank ? null : current, desired);
			plans.add(new BundlePlan(s.role(), diff, current, desiredContent, s.path()));
		}
		return new LineagePlan(lineage, plans);
	}

	/** The lineage reconstructed from the project. */
	public Lineage lineage() {
		return lineage;
	}

	public List<BundlePlan> bundles() {
		return bundles;
	}

	/** The bundles a reconcile would rewrite (declaration or formatting drift). */
	public List<BundlePlan> changed() {
		List<BundlePlan> out = new ArrayList<BundlePlan>();
		for (BundlePlan b : bundles) {
			if (b.bytesWouldChange()) {
				out.add(b);
			}
		}
		return out;
	}

	/** True when every bundle is already canonical and consistent — the project needs no reconcile. */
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

	/** A human-readable report: per bundle, its declaration diff and whether a reconcile would rewrite it. */
	public String render() {
		if (isClean()) {
			return "clean — every bundle is canonical and consistent with the model";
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
			sb.append(':');
			if (b.diff().isEmpty()) {
				sb.append(" formatting only (a reconcile would re-canonicalize it)\n");
			} else {
				sb.append('\n').append(b.diff().render());
			}
		}
		return sb.toString();
	}

	private static String readOrEmpty(Path p) throws IOException {
		return p != null && Files.isRegularFile(p) ? new String(Files.readAllBytes(p), StandardCharsets.UTF_8) : "";
	}
}
