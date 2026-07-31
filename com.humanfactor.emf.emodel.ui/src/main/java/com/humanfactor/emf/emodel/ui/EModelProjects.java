package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.EModelSettings.Role;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine;

/**
 * The one place the tooling answers "has this project adopted the EModel framework?" — reused by the
 * menu-gating {@link EModelPropertyTester} and the {@link com.humanfactor.emf.emodel.ui.decorators
 * project-label decorator} so the visible mark and the available actions never disagree.
 *
 * <p>A project qualifies when it carries Cambium settings that {@link EModelSettings#namesAModel() name
 * a model} — a {@code .settings/<qualifier>.prefs} with a {@code modelName} and {@code basePackage}.
 * Keying off the recorded settings (rather than the {@link com.humanfactor.emf.emodel.ui.nature.EModelNature
 * nature}) is deliberate: a project scaffolded headlessly by the Maven archetype has the settings but may
 * never have been opened in Eclipse to acquire the nature, and it is just as much an EModel project.
 */
public final class EModelProjects {

	private EModelProjects() {
	}

	/**
	 * True iff {@code project} <b>owns a living model</b> — it carries model-naming Cambium settings. This is
	 * the narrow predicate that gates model-authoring actions (freeze-and-bump, add-version, write-evolution):
	 * a legacy/migration sibling is managed but does not own the model, so it answers {@code false} here (and
	 * {@code true} to {@link #isManaged(IProject)}).
	 */
	public static boolean isEModelProject(IProject project) {
		return settingsOf(project) != null;
	}

	/**
	 * The project's {@link Role} in a Cambium-managed group, or {@code null} when the framework does not manage
	 * it. Answered from the project's own {@code .settings} role marker when present (a living project's is
	 * inferred from its model-naming settings); for a legacy/migration project generated before role markers
	 * existed — which carries no Cambium settings of its own — it falls back to a <b>relational</b> lookup: a
	 * living project in the workspace that names this project as its legacy/migration sibling. So both freshly
	 * generated and pre-existing splits read as one group.
	 */
	public static Role role(IProject project) {
		EModelSettings own = rawSettingsOf(project);
		if (own != null && own.role() != null) {
			return own.role();
		}
		return relationalRole(project);
	}

	/**
	 * True iff {@code project} belongs to a Cambium-managed group — it {@link #role(IProject) has a role}
	 * (living, legacy or migration). The predicate the project-label decorator answers through, so all three
	 * projects of a split wear the framework's mark, while {@link #isEModelProject(IProject)} stays the narrower
	 * "owns the model" gate for authoring actions.
	 */
	public static boolean isManaged(IProject project) {
		return role(project) != null;
	}

	/**
	 * The living project a legacy/migration sibling belongs to, resolved to a workspace project: first the
	 * sibling's own {@code livingProjectName} back-pointer, else the living project that names it. {@code null}
	 * for a living project (it is the owner) or an unmanaged one.
	 */
	public static IProject livingOwnerOf(IProject project) {
		EModelSettings own = rawSettingsOf(project);
		if (own != null) {
			String backPointer = own.get(EModelSettings.LIVING_PROJECT_NAME);
			if (backPointer != null && !backPointer.trim().isEmpty()) {
				IProject named = ResourcesPlugin.getWorkspace().getRoot().getProject(backPointer.trim());
				return named != null && named.isAccessible() ? named : null;
			}
		}
		return owningLivingProject(project);
	}

	/**
	 * A relational role for a project with no role marker of its own: {@link Role#LEGACY} / {@link Role#MIGRATION}
	 * when some living project in the workspace names it as that sibling, else {@code null}.
	 */
	private static Role relationalRole(IProject project) {
		if (project == null || project.getName() == null) {
			return null;
		}
		for (IProject candidate : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
			EModelSettings s = settingsOf(candidate);
			if (s == null) {
				continue; // only a living project (names a model) can name siblings
			}
			if (project.getName().equals(s.get(EModelSettings.LEGACY_PROJECT_NAME))) {
				return Role.LEGACY;
			}
			if (project.getName().equals(s.get(EModelSettings.MIGRATION_PROJECT_NAME))) {
				return Role.MIGRATION;
			}
		}
		return null;
	}

	/** The living project that names {@code sibling} as its legacy/migration project, or {@code null}. */
	private static IProject owningLivingProject(IProject sibling) {
		if (sibling == null || sibling.getName() == null) {
			return null;
		}
		for (IProject candidate : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
			EModelSettings s = settingsOf(candidate);
			if (s != null && (sibling.getName().equals(s.get(EModelSettings.LEGACY_PROJECT_NAME))
					|| sibling.getName().equals(s.get(EModelSettings.MIGRATION_PROJECT_NAME)))) {
				return candidate;
			}
		}
		return null;
	}

	/**
	 * The tip (latest) version of {@code project}'s lineage, e.g. {@code "1.1.0"}, or {@code null} when the
	 * project is not an EModel project or has no versioned corpus yet. A light directory scan; the label
	 * decorator caches the result so it is not recomputed on every paint.
	 */
	public static String tipVersion(IProject project) {
		EModelSettings settings = settingsOf(project);
		if (settings == null || project.getLocation() == null) {
			return null;
		}
		try {
			Path root = new File(project.getLocation().toOSString()).toPath();
			return LineageOverviewEngine.tipVersion(root, settings);
		} catch (Exception e) {
			return null;
		}
	}

	/** The project's parsed Cambium settings iff it is an accessible EModel project (names a model), else {@code null}. */
	private static EModelSettings settingsOf(IProject project) {
		EModelSettings raw = rawSettingsOf(project);
		return raw != null && raw.namesAModel() ? raw : null;
	}

	/**
	 * The project's parsed Cambium {@code .settings} if the file is present, else {@code null} — <b>not</b> gated
	 * on {@link EModelSettings#namesAModel()}, so a legacy/migration sibling's role-marker-only settings are
	 * returned too (that is how {@link #role(IProject)} reads a sibling's role).
	 */
	private static EModelSettings rawSettingsOf(IProject project) {
		if (project == null || !project.isAccessible() || project.getLocation() == null) {
			return null;
		}
		try {
			Path prefs = new File(project.getLocation().toOSString()).toPath().resolve(EModelSettings.SETTINGS_PATH);
			if (!Files.isRegularFile(prefs)) {
				return null;
			}
			return EModelSettings.parse(new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8));
		} catch (Exception e) {
			return null;
		}
	}
}
