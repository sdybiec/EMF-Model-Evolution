package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.resources.IProject;

import com.humanfactor.emf.tools.project.EModelSettings;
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

	/** True iff {@code project} is an accessible project carrying model-naming Cambium settings. */
	public static boolean isEModelProject(IProject project) {
		return settingsOf(project) != null;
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

	/** The project's parsed Cambium settings iff it is an accessible EModel project, else {@code null}. */
	private static EModelSettings settingsOf(IProject project) {
		if (project == null || !project.isAccessible() || project.getLocation() == null) {
			return null;
		}
		try {
			Path prefs = new File(project.getLocation().toOSString()).toPath().resolve(EModelSettings.SETTINGS_PATH);
			if (!Files.isRegularFile(prefs)) {
				return null;
			}
			EModelSettings settings = EModelSettings.parse(
					new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8));
			return settings.namesAModel() ? settings : null;
		} catch (Exception e) {
			return null;
		}
	}
}
