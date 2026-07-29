package com.humanfactor.emf.emodel.ui.commands;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.ProjectScaffold;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;

/**
 * Shared logic for generating a project's runtime adapter ({@code <Model>Upgrade} +
 * {@code <Model>BatchUpgradeConfigurer}) from its {@code .settings}, threading the Strategy-B
 * {@code legacyNsUri} bridge. Used by both the command handler and the Lineage view action.
 *
 * <p><b>Where it writes.</b> For a <b>native-PDE split</b> the adapter is the consumer-facing seam, so it goes
 * in its own dedicated {@code <livingBsn>.runtime} plug-in (created + imported on first use) that requires the
 * migration bundle — keeping the migration bundle to migrators/copiers and the model bundles to schema. For a
 * Maven/Tycho split (one reactor, no separate-project convention) it goes in the migration module; for a single
 * project, in that project.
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
		String migOutRel = s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY);
		String migBase = ctx.setting(EModelSettings.MIGRATION_BASE_PACKAGE, base);
		String builderFqn = migBase + ".builder." + model + "EvolutionBuilder";

		if (isSet(migOutRel) && isNativePde(s)) {
			// Native-PDE split: a dedicated runtime plug-in. The facade lives in its own <livingBsn>.runtime
			// package (that bundle's own name), while MIGRATOR_PACKAGE + the evolution builder key off the
			// migration bundle it requires.
			RuntimeTarget rt = ensureRuntimeProject(ctx, migBase);
			RuntimeAdapterScaffold.generate(model, rt.facadeBase, migBase, prefix, ext, builderFqn, rt.srcDir, false,
					aliases);
			rt.project.refreshLocal(IResource.DEPTH_INFINITE, null);
			return;
		}

		if (isSet(migOutRel)) {
			// Maven/Tycho split: the builder + migrators live in the MIGRATION module, so the adapter goes there
			// (one reactor — no separate runtime project). Generating it in the model module would import a
			// <base>.builder package the model module does not have.
			Path migOutDir = ctx.root().resolve(migOutRel).normalize();
			RuntimeAdapterScaffold.generate(model, migBase, prefix, ext, builderFqn, migOutDir, false, aliases);
			IProject migProject = migrationProject(s);
			if (migProject != null) {
				com.humanfactor.emf.emodel.ui.wizards.PdeManifest
						.ensureFrameworkRequireBundle(migProject.getLocation().toFile().toPath());
				migProject.refreshLocal(IResource.DEPTH_INFINITE, null);
			} else {
				ctx.refresh();
			}
			return;
		}

		// Single project: the builder is in this project under <base>.builder.
		String singleBuilderFqn = base + ".builder." + model + "EvolutionBuilder";
		RuntimeAdapterScaffold.generate(model, base, prefix, ext, singleBuilderFqn, ctx.outputDir(), false, aliases);
		// PDE: the generated <Model>Upgrade facade imports the framework bundles (EModelUpgrades,
		// EModelEvolutionUtil, the evolution builder) — ensure they are on Require-Bundle so it resolves
		// even when generate-runtime is run without a prior adopt. No-op for a Maven project.
		com.humanfactor.emf.emodel.ui.wizards.PdeManifest.ensureFrameworkRequireBundle(ctx.root());
		ctx.refresh();
	}

	/**
	 * The project {@link #generate} writes into — resolved (and, for a native-PDE split, <b>created</b>) up
	 * front so callers can snapshot it for the undo history: the dedicated {@code .runtime} plug-in for a
	 * native-PDE split, the migration project for a Maven/Tycho split, else {@code modelProject}. Snapshotting
	 * the model project instead would capture nothing (the adapter is written elsewhere), so Undo would fall
	 * through to the previous command (e.g. the Freeze and Bump) and leave the adapter behind. Creating the
	 * runtime plug-in here (a structural, one-time action like Split Project) means the subsequent facade write
	 * inside the undoable operation is what Undo takes back.
	 */
	public static IProject prepareTargetProject(IProject modelProject) throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(modelProject);
		EModelSettings s = ctx.settings();
		if (s.get(EModelSettings.MODEL_NAME) == null || s.get(EModelSettings.BASE_PACKAGE) == null) {
			return modelProject;
		}
		String migOutRel = s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY);
		if (isSet(migOutRel) && isNativePde(s)) {
			return ensureRuntimeProject(ctx, ctx.setting(EModelSettings.MIGRATION_BASE_PACKAGE,
					s.get(EModelSettings.BASE_PACKAGE))).project;
		}
		if (isSet(migOutRel)) {
			IProject mig = migrationProject(s);
			if (mig != null) {
				return mig;
			}
		}
		return modelProject;
	}

	/**
	 * Ensures the dedicated {@code <livingBsn>.runtime} PDE plug-in exists (envelope written + imported into the
	 * workspace), records its name on the model project's settings, and returns where the facade goes. The
	 * envelope write is non-destructive, so re-running only refreshes the generated Java.
	 */
	private static RuntimeTarget ensureRuntimeProject(EModelProjectContext ctx, String migBase) throws Exception {
		String livingBsn = ctx.project().getName();
		String runtimeBsn = livingBsn + ".runtime";
		Path runtimeRoot = ctx.root().getParent().resolve(runtimeBsn);
		String migBsn = ctx.setting(EModelSettings.MIGRATION_PROJECT_NAME, migBase);
		ProjectScaffold.writeRuntimeBundleEnvelope(runtimeRoot, runtimeBsn, migBsn, livingBsn);
		IProject runtimeProject = importProjectAt(runtimeRoot);
		if (!runtimeBsn.equals(ctx.settings().get(EModelSettings.RUNTIME_PROJECT_NAME))) {
			ctx.settings().set(EModelSettings.RUNTIME_PROJECT_NAME, runtimeBsn);
			ctx.saveSettings();
			ctx.refresh();
		}
		// facadeBase = livingBsn -> the facade lands in <livingBsn>.runtime, matching the runtime bundle's name.
		return new RuntimeTarget(runtimeProject, runtimeRoot.resolve("src"), livingBsn);
	}

	/** Loads a project's {@code .project} at {@code projectDir} and creates/opens it in the workspace if absent. */
	private static IProject importProjectAt(Path projectDir) throws Exception {
		IWorkspace ws = ResourcesPlugin.getWorkspace();
		IProjectDescription desc = ws
				.loadProjectDescription(new org.eclipse.core.runtime.Path(projectDir.resolve(".project").toString()));
		desc.setLocationURI(projectDir.toUri());
		IProject project = ws.getRoot().getProject(desc.getName());
		if (!project.exists()) {
			project.create(desc, null);
		}
		if (!project.isOpen()) {
			project.open(null);
		}
		return project;
	}

	private static IProject migrationProject(EModelSettings s) {
		String name = s.get(EModelSettings.MIGRATION_PROJECT_NAME);
		if (!isSet(name)) {
			return null;
		}
		IProject mig = ResourcesPlugin.getWorkspace().getRoot().getProject(name);
		return (mig != null && mig.exists() && mig.getLocation() != null) ? mig : null;
	}

	/** A native-PDE project keeps its Java under {@code src} (Maven/Tycho use {@code src/main/java}). */
	private static boolean isNativePde(EModelSettings s) {
		return "src".equals(s.get(EModelSettings.OUTPUT_DIRECTORY));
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

	private static final class RuntimeTarget {
		final IProject project;
		final Path srcDir;
		final String facadeBase;

		RuntimeTarget(IProject project, Path srcDir, String facadeBase) {
			this.project = project;
			this.srcDir = srcDir;
			this.facadeBase = facadeBase;
		}
	}
}
