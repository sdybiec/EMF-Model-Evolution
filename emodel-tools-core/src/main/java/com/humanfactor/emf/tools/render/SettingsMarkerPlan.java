package com.humanfactor.emf.tools.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.EModelSettings.Role;

/**
 * A plan for reconciling a split's <b>sibling role markers</b> — the {@code cambiumRole} /
 * {@code livingProjectName} entries in the legacy and migration projects' {@code .settings} that make them
 * self-describing as part of the managed group (so the label decorator and group-membership checks recognize
 * them without a workspace-wide reverse lookup). The fourth artifact of the spec-driven reconcile family,
 * alongside {@link LineagePlan}, {@link ManifestPlan} and {@link BuildPropertiesPlan}.
 *
 * <p>Only a split has siblings, so a single-project reconcile yields an empty (clean) plan. The reconcile is
 * <b>additive</b> — it parses each sibling's existing {@code .settings}, sets the two marker keys, and re-renders,
 * preserving every other recorded setting. Unlike {@code build.properties}, a <em>missing</em> marker file is
 * created rather than skipped: that is exactly how a split generated before role markers existed gets repaired
 * (the living project's own {@code projectName} is the back-pointer stamped into each sibling). Computed
 * read-only, retaining each sibling's path so an explicit {@link #apply()} writes it back — the plan/apply split
 * behind a {@code --dry-run} reconcile.
 */
public final class SettingsMarkerPlan {

	/** The plan for one sibling: its role, the file, and the current vs. reconciled {@code .settings} content. */
	public static final class Marker {
		private final Role role;
		private final Path path;
		private final String currentContent;
		private final String desiredContent;

		Marker(Role role, Path path, String currentContent, String desiredContent) {
			this.role = role;
			this.path = path;
			this.currentContent = currentContent;
			this.desiredContent = desiredContent;
		}

		public Role role() {
			return role;
		}

		/** The sibling's {@code .settings} file. */
		public Path path() {
			return path;
		}

		public String currentContent() {
			return currentContent;
		}

		/** The reconciled {@code .settings} content (existing keys kept, the role marker set). */
		public String desiredContent() {
			return desiredContent;
		}

		/** True when a reconcile would rewrite (or create) the file — the marker is missing or stale. */
		public boolean bytesWouldChange() {
			return !desiredContent.equals(currentContent);
		}

		public boolean isClean() {
			return !bytesWouldChange();
		}
	}

	private final List<Marker> markers;

	private SettingsMarkerPlan(List<Marker> markers) {
		this.markers = markers;
	}

	/** An empty (always clean) plan — a single project has no siblings to mark. */
	public static SettingsMarkerPlan empty() {
		return new SettingsMarkerPlan(new ArrayList<Marker>());
	}

	/**
	 * Plans the legacy + migration siblings' role markers, back-pointing to the living project. The living
	 * project name is read from the living project's own {@code .settings} ({@code projectName}) so it is right
	 * for a preserve-original split too (whose living project is not the generated {@code <id>-model}); it falls
	 * back to the living root's directory name when unrecorded.
	 */
	public static SettingsMarkerPlan forSplit(Path livingRoot, Path legacyRoot, Path migrationRoot)
			throws IOException {
		String livingProjectName = livingProjectName(livingRoot);
		List<Marker> markers = new ArrayList<Marker>();
		addMarker(markers, Role.LEGACY, legacyRoot, livingProjectName);
		addMarker(markers, Role.MIGRATION, migrationRoot, livingProjectName);
		return new SettingsMarkerPlan(markers);
	}

	private static void addMarker(List<Marker> markers, Role role, Path moduleRoot, String livingProjectName)
			throws IOException {
		if (moduleRoot == null) {
			return;
		}
		Path file = moduleRoot.resolve(EModelSettings.SETTINGS_PATH);
		String current = Files.isRegularFile(file)
				? new String(Files.readAllBytes(file), StandardCharsets.UTF_8) : "";
		EModelSettings settings = EModelSettings.parse(current);
		settings.set(EModelSettings.ROLE, role.wire());
		if (livingProjectName != null) {
			settings.set(EModelSettings.LIVING_PROJECT_NAME, livingProjectName);
		}
		markers.add(new Marker(role, file, current, settings.render()));
	}

	private static String livingProjectName(Path livingRoot) throws IOException {
		if (livingRoot == null) {
			return null;
		}
		Path prefs = livingRoot.resolve(EModelSettings.SETTINGS_PATH);
		if (Files.isRegularFile(prefs)) {
			EModelSettings living = EModelSettings.parse(
					new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8));
			String recorded = living.get(EModelSettings.PROJECT_NAME);
			if (recorded != null && !recorded.trim().isEmpty()) {
				return recorded;
			}
		}
		Path name = livingRoot.getFileName();
		return name == null ? null : name.toString();
	}

	public List<Marker> markers() {
		return markers;
	}

	/** The siblings a reconcile would rewrite (their marker is missing or stale). */
	public List<Marker> changed() {
		List<Marker> out = new ArrayList<Marker>();
		for (Marker m : markers) {
			if (m.bytesWouldChange()) {
				out.add(m);
			}
		}
		return out;
	}

	/** True when every sibling already carries its role marker — nothing to do. */
	public boolean isClean() {
		for (Marker m : markers) {
			if (!m.isClean()) {
				return false;
			}
		}
		return true;
	}

	/** Applies the plan: writes each changed sibling's reconciled {@code .settings} (creating it if absent). */
	public List<Path> apply() throws IOException {
		List<Path> written = new ArrayList<Path>();
		for (Marker m : markers) {
			if (m.bytesWouldChange()) {
				if (m.path().getParent() != null) {
					Files.createDirectories(m.path().getParent());
				}
				Files.write(m.path(), m.desiredContent().getBytes(StandardCharsets.UTF_8));
				written.add(m.path());
			}
		}
		return written;
	}

	/** A human-readable report: per sibling, the role marker a reconcile would set. */
	public String render() {
		if (isClean()) {
			return "clean — every sibling carries its role marker";
		}
		StringBuilder sb = new StringBuilder();
		for (Marker m : markers) {
			if (m.isClean()) {
				continue;
			}
			sb.append(m.role()).append(" (").append(m.path()).append("):\n");
			sb.append("  + cambiumRole=").append(m.role().wire()).append('\n');
		}
		return sb.toString();
	}
}
