package com.humanfactor.emf.emodel.ui.wizards;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.humanfactor.emf.tools.render.BuildPropertiesEngine;

/**
 * Keeps a PDE plug-in's {@code build.properties} shipping what Cambium adds — the model folder (so the
 * evolved {@code .ecore}s reach the runtime bundle and the scan can find them) and, once wired, the
 * {@code plugin.xml}. A no-op for a Maven project (no {@code build.properties}; m2e handles resources),
 * and best-effort: it never fails the generation over a {@code build.properties} edit.
 */
final class PdeBuildProperties {

	private PdeBuildProperties() {
	}

	/**
	 * Ensure {@code modelFolder} (as a folder) and, when it exists, {@code pluginXmlRel} are in the
	 * project's {@code build.properties} {@code bin.includes}. Either argument may be {@code null}/empty.
	 */
	static void ensure(Path projectRoot, String modelFolder, String pluginXmlRel) {
		if (projectRoot == null) {
			return;
		}
		try {
			List<String> entries = new ArrayList<String>();
			if (modelFolder != null && !modelFolder.trim().isEmpty()) {
				String folder = modelFolder.trim();
				entries.add(folder.endsWith("/") ? folder : folder + "/");
			}
			if (pluginXmlRel != null && !pluginXmlRel.trim().isEmpty()
					&& Files.isRegularFile(projectRoot.resolve(pluginXmlRel.trim()))) {
				entries.add(pluginXmlRel.trim());
			}
			if (!entries.isEmpty()) {
				BuildPropertiesEngine.ensureBinIncludes(projectRoot.resolve("build.properties"), entries);
			}
		} catch (Exception ignored) {
			// build.properties maintenance is best-effort; never fail generation over it
		}
	}
}
