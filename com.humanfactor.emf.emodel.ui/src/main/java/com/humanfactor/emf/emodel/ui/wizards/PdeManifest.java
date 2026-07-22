package com.humanfactor.emf.emodel.ui.wizards;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import com.humanfactor.emf.tools.ManifestEngine;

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

	/** Add the framework bundles to {@code Require-Bundle} (idempotent) when the project is a PDE bundle. */
	public static void ensureFrameworkRequireBundle(Path projectRoot) {
		if (projectRoot == null) {
			return;
		}
		try {
			ManifestEngine.ensureRequireBundle(projectRoot.resolve("META-INF/MANIFEST.MF"), FRAMEWORK_BUNDLES);
		} catch (Exception ignored) {
			// best-effort; never fail generation over a manifest edit
		}
	}
}
