package com.humanfactor.emf.emodel.ui.commands;

import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.core.resources.IProject;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;

/**
 * Shared logic for generating a project's runtime adapter ({@code <Model>Upgrade} +
 * {@code <Model>BatchUpgradeConfigurer}) from its {@code .settings}, threading the Strategy-B
 * {@code legacyNsUri} bridge. Used by both the command handler and the Lineage view action.
 */
public final class RuntimeAdapterGenerator {

	private RuntimeAdapterGenerator() {
	}

	public static void generate(IProject project) throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(project);
		EModelSettings s = ctx.settings();
		String model = s.get(EModelSettings.MODEL_NAME);
		String base = s.get(EModelSettings.BASE_PACKAGE);
		if (model == null || base == null) {
			throw new IllegalStateException("Project has no EModel settings — adopt or create it first.");
		}
		String prefix = ctx.setting(EModelSettings.NS_URI_BASE, "") + "/" + model;
		String ext = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
		String builderFqn = base + ".builder." + model + "EvolutionBuilder";
		RuntimeAdapterScaffold.generate(model, base, prefix, ext, builderFqn, ctx.outputDir(), false,
				legacyAliases(s.get(EModelSettings.LEGACY_NS_URI)));
		// PDE: the generated <Model>Upgrade facade imports the framework bundles (EModelUpgrades,
		// EModelEvolutionUtil, the evolution builder) — ensure they are on Require-Bundle so it resolves
		// even when generate-runtime is run without a prior adopt. No-op for a Maven project.
		com.humanfactor.emf.emodel.ui.wizards.PdeManifest.ensureFrameworkRequireBundle(ctx.root());
		ctx.refresh();
	}

	private static Map<String, String> legacyAliases(String spec) {
		Map<String, String> aliases = new LinkedHashMap<String, String>();
		if (spec != null && !spec.trim().isEmpty()) {
			int eq = spec.lastIndexOf('=');
			if (eq > 0 && eq < spec.length() - 1) {
				aliases.put(spec.substring(0, eq).trim(), spec.substring(eq + 1).trim());
			}
		}
		return aliases;
	}
}
