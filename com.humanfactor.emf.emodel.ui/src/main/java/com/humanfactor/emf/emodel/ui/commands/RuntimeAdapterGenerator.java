package com.humanfactor.emf.emodel.ui.commands;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;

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
		// The nsURI prefix keys off the corpus segment, which for a brown-field adopt is not the model name
		// (e.g. the EMF sample's nsURI segment is 'extlibrary', its model name 'EXTLibrary').
		String prefix = ctx.setting(EModelSettings.NS_URI_BASE, "") + "/" + ctx.corpusSegment();
		String ext = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
		Map<String, String> aliases = legacyAliases(s.get(EModelSettings.LEGACY_NS_URI));

		// Living/legacy/migration split: the <Model>EvolutionBuilder, migrators and copiers live in the
		// MIGRATION project under the migration base package — so the runtime adapter (whose facade imports that
		// builder and scans that migrator package) must be generated THERE, not in the model project this action
		// runs on. Generating it in the model project would import a <base>.builder package the model project
		// does not have (the reported "EvolutionBuilder cannot be resolved" / "import ... cannot be resolved").
		String migProjectName = s.get(EModelSettings.MIGRATION_PROJECT_NAME);
		String migOutRel = s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY);
		if (isSet(migOutRel)) {
			String migBase = ctx.setting(EModelSettings.MIGRATION_BASE_PACKAGE, base);
			String builderFqn = migBase + ".builder." + model + "EvolutionBuilder";
			Path migOutDir = ctx.root().resolve(migOutRel).normalize();
			RuntimeAdapterScaffold.generate(model, migBase, prefix, ext, builderFqn, migOutDir, false, aliases);
			IProject migProject = isSet(migProjectName)
					? ResourcesPlugin.getWorkspace().getRoot().getProject(migProjectName) : null;
			if (migProject != null && migProject.exists() && migProject.getLocation() != null) {
				// PDE: keep the migration bundle's Require-Bundle complete for the facade's framework imports.
				com.humanfactor.emf.emodel.ui.wizards.PdeManifest
						.ensureFrameworkRequireBundle(migProject.getLocation().toFile().toPath());
				migProject.refreshLocal(IResource.DEPTH_INFINITE, null);
			} else {
				ctx.refresh();
			}
			return;
		}

		// Single project: the builder is in this project under <base>.builder.
		String builderFqn = base + ".builder." + model + "EvolutionBuilder";
		RuntimeAdapterScaffold.generate(model, base, prefix, ext, builderFqn, ctx.outputDir(), false, aliases);
		// PDE: the generated <Model>Upgrade facade imports the framework bundles (EModelUpgrades,
		// EModelEvolutionUtil, the evolution builder) — ensure they are on Require-Bundle so it resolves
		// even when generate-runtime is run without a prior adopt. No-op for a Maven project.
		com.humanfactor.emf.emodel.ui.wizards.PdeManifest.ensureFrameworkRequireBundle(ctx.root());
		ctx.refresh();
	}

	/**
	 * The project {@link #generate} actually writes into — the MIGRATION project for a split (where the
	 * evolution builder, migrators and the generated facade live), else {@code modelProject}. Callers snapshot
	 * THIS project for the undo history so Ctrl+Z takes back exactly the generated files; snapshotting the model
	 * project would capture nothing (the split writes elsewhere), so Undo would fall through to the previous
	 * command (e.g. the Freeze and Bump) and leave the adapter behind referencing reverted code.
	 */
	public static IProject targetProject(IProject modelProject) throws Exception {
		EModelSettings s = EModelProjectContext.of(modelProject).settings();
		String migProjectName = s.get(EModelSettings.MIGRATION_PROJECT_NAME);
		if (isSet(s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY)) && isSet(migProjectName)) {
			IProject mig = ResourcesPlugin.getWorkspace().getRoot().getProject(migProjectName);
			if (mig != null && mig.exists()) {
				return mig;
			}
		}
		return modelProject;
	}

	private static boolean isSet(String value) {
		return value != null && !value.trim().isEmpty();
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
