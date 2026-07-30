package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.humanfactor.emf.tools.Lineage.Role;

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
 * <p>Read-only: it computes the {@link BundlePlan#desiredContent() reconciled content} each bundle should
 * have (foreign extensions preserved) so a caller can apply it, but writes nothing itself. See {@code
 * docs/EModel-V2-Model-Driven-Generation-Design.md} §6.
 */
public final class LineagePlan {

	/** The plan for one bundle: its diff, its current content, and the canonical content a reconcile would write. */
	public static final class BundlePlan {
		private final Role role;
		private final PluginXmlDiff diff;
		private final String currentContent;
		private final String desiredContent;

		BundlePlan(Role role, PluginXmlDiff diff, String currentContent, String desiredContent) {
			this.role = role;
			this.diff = diff;
			this.currentContent = currentContent;
			this.desiredContent = desiredContent;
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

		/** True when a reconcile would rewrite the file (declaration drift, or formatting alone). */
		public boolean bytesWouldChange() {
			return !currentContent.equals(desiredContent);
		}

		/** True when the bundle is already canonical and consistent with the model — nothing to do. */
		public boolean isClean() {
			return diff.isEmpty() && !bytesWouldChange();
		}
	}

	private final Lineage lineage;
	private final List<BundlePlan> bundles;

	private LineagePlan(Lineage lineage, List<BundlePlan> bundles) {
		this.lineage = lineage;
		this.bundles = bundles;
	}

	/** Plans a single-project bundle from its {@code plugin.xml} content. */
	public static LineagePlan forSingleProject(String pluginXml) throws ScaffoldException {
		Map<Role, String> contents = new LinkedHashMap<Role, String>();
		contents.put(Role.MODEL, pluginXml);
		return build(LineageImporter.fromSingleProject(pluginXml), contents);
	}

	/** Plans the three split bundles from their {@code plugin.xml} content (any may be blank). */
	public static LineagePlan forSplit(String livingXml, String legacyXml, String migrationXml)
			throws ScaffoldException {
		Map<Role, String> contents = new LinkedHashMap<Role, String>();
		contents.put(Role.LIVING, livingXml);
		contents.put(Role.LEGACY, legacyXml);
		contents.put(Role.MIGRATION, migrationXml);
		return build(LineageImporter.fromSplit(livingXml, legacyXml, migrationXml), contents);
	}

	/** Plans a single-project bundle from a {@code plugin.xml} file. */
	public static LineagePlan forSingleProject(Path pluginXml) throws ScaffoldException, IOException {
		return forSingleProject(read(pluginXml));
	}

	/** Plans the three split bundles from their {@code plugin.xml} files (any may be absent → blank). */
	public static LineagePlan forSplit(Path livingXml, Path legacyXml, Path migrationXml)
			throws ScaffoldException, IOException {
		return forSplit(readOrEmpty(livingXml), readOrEmpty(legacyXml), readOrEmpty(migrationXml));
	}

	private static LineagePlan build(Lineage lineage, Map<Role, String> contents) throws ScaffoldException {
		List<BundlePlan> plans = new ArrayList<BundlePlan>();
		for (Map.Entry<Role, String> e : contents.entrySet()) {
			Role role = e.getKey();
			String current = e.getValue() == null ? "" : e.getValue();
			boolean blank = current.trim().isEmpty();
			PluginXmlModel currentModel = blank
					? new PluginXmlModel(List.of(), List.of(), List.of(), null) : PluginXmlModel.parse(current);
			PluginXmlModel desired = lineage.pluginXmlModel(role);
			PluginXmlDiff diff = PluginXmlDiff.between(currentModel, desired);
			String desiredContent = PluginXmlRenderer.reconcile(blank ? null : current, desired);
			plans.add(new BundlePlan(role, diff, current, desiredContent));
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

	/** True when every bundle is already canonical and consistent — the project needs no reconcile. */
	public boolean isClean() {
		for (BundlePlan b : bundles) {
			if (!b.isClean()) {
				return false;
			}
		}
		return true;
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
			sb.append(b.role()).append(':');
			if (b.diff().isEmpty()) {
				sb.append(" formatting only (a reconcile would re-canonicalize it)\n");
			} else {
				sb.append('\n').append(b.diff().render());
			}
		}
		return sb.toString();
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	private static String readOrEmpty(Path p) throws IOException {
		return p != null && Files.isRegularFile(p) ? read(p) : "";
	}
}
