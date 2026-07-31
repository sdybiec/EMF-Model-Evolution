package com.humanfactor.emf.emodel.ui.wizards;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import com.humanfactor.emf.tools.render.ManifestEngine;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;

/**
 * Ensures a PDE plug-in's {@code META-INF/MANIFEST.MF} requires the framework bundles Cambium's generated
 * copier and evolution builder import — otherwise the generated classes do not resolve in an EMF/PDE
 * project. A no-op for a Maven project (no {@code MANIFEST.MF}; it declares dependencies in its pom), and
 * best-effort: it never fails the generation over a manifest edit.
 */
public final class PdeManifest {

	/** The framework bundles imported by the generated base copier and {@code <Model>EvolutionBuilder}. */
	private static final List<String> FRAMEWORK_BUNDLES = Arrays.asList(
			"com.humanfactor.emf.emodel",
			"com.humanfactor.emf.emodel.evolutionbuilder",
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	private PdeManifest() {
	}

	/**
	 * Add the framework bundles to {@code Require-Bundle} (idempotent) when the project is a PDE bundle, and
	 * raise its {@code Bundle-RequiredExecutionEnvironment} to the framework floor ({@code JavaSE-17}) — the
	 * framework bundles run on JavaSE-17, so a lower BREE draws PDE's "execution environment is lower than one
	 * of the plug-in's dependencies". No-op for a Maven project (no {@code MANIFEST.MF}).
	 */
	public static void ensureFrameworkRequireBundle(Path projectRoot) {
		if (projectRoot == null) {
			return;
		}
		try {
			Path manifest = projectRoot.resolve("META-INF/MANIFEST.MF");
			ManifestEngine.ensureRequireBundle(manifest, FRAMEWORK_BUNDLES);
			ManifestEngine.ensureMinimumExecutionEnvironment(manifest, ProjectScaffold.FRAMEWORK_EXECUTION_ENVIRONMENT);
		} catch (Exception ignored) {
			// best-effort; never fail generation over a manifest edit
		}
	}
}
