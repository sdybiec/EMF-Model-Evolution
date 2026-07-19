package com.humanfactor.emf.emodel.ui.commands;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.resources.IProject;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.MigrationTestGenerator;
import com.humanfactor.emf.tools.ModelDiscovery;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.Version;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;

/**
 * Shared logic for generating a project's migration tests (a delta-driven functional round-trip test
 * plus, optionally, performance/memory profile tests) from its {@code .settings}, delegating to the
 * dependency-free {@link MigrationTestGenerator} so the action produces byte-identical artifacts to
 * the {@code new-migration-test} Maven goal. Used by the command handler, the Lineage view action,
 * and the missing-test marker quick-fix.
 */
public final class MigrationTestGeneratorUI {

	private MigrationTestGeneratorUI() {
	}

	/**
	 * Generates the test and fixtures for a single {@code from -> to} step. Existing files are skipped
	 * unless {@code overwrite}. Returns the files written and refreshes the workspace.
	 */
	public static List<Path> generateStep(IProject project, Version from, Version to, boolean withProfiles, boolean overwrite)
			throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(project);
		MigrationTestGenerator.Spec spec = specFor(ctx, from, to, withProfiles, overwrite);
		List<Path> written = MigrationTestGenerator.generate(spec);
		ctx.refresh();
		return written;
	}

	/**
	 * Generates a functional test for every lineage step that lacks one, skipping steps already tested.
	 * Returns all files written (empty when every step already has a test) and refreshes the workspace.
	 */
	public static List<Path> generateMissing(IProject project) throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(project);
		List<Version> versions = orderedVersions(ctx);
		List<Path> written = new ArrayList<Path>();
		String base = ctx.settings().get(EModelSettings.BASE_PACKAGE);
		String model = ctx.settings().get(EModelSettings.MODEL_NAME);
		if (base == null || model == null) {
			throw new IllegalStateException("Project has no EModel settings — adopt or create it first.");
		}
		for (int i = 1; i < versions.size(); i++) {
			Version from = versions.get(i - 1);
			Version to = versions.get(i);
			Path test = MigrationTestGenerator.functionalTestPath(ctx.testOutputDir(), base, model, from, to);
			if (!Files.isRegularFile(test)) {
				written.addAll(MigrationTestGenerator.generate(specFor(ctx, from, to, false, false)));
			}
		}
		ctx.refresh();
		return written;
	}

	/** The lineage versions in order, or an empty list if fewer than two are present. */
	public static List<Version> orderedVersions(EModelProjectContext ctx) throws Exception {
		String model = ctx.settings().get(EModelSettings.MODEL_NAME);
		List<Version> versions = new ArrayList<Version>();
		if (model == null) {
			return versions;
		}
		String base = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
		for (String v : ModelDiscovery.findVersions(ctx.modelDir(), ctx.host(), model)) {
			if (ModelDiscovery.findVersionEcore(ctx.modelDir(), ctx.host(), model, v, base) != null) {
				try {
					versions.add(Version.parse(v));
				} catch (ScaffoldException ignored) {
					// not a version — skip
				}
			}
		}
		return versions;
	}

	private static MigrationTestGenerator.Spec specFor(EModelProjectContext ctx, Version from, Version to,
			boolean withProfiles, boolean overwrite) {
		EModelSettings s = ctx.settings();
		String model = s.get(EModelSettings.MODEL_NAME);
		String base = s.get(EModelSettings.BASE_PACKAGE);
		if (model == null || base == null) {
			throw new IllegalStateException("Project has no EModel settings — adopt or create it first.");
		}
		String ext = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
		Path source = ModelDiscovery.findVersionEcore(ctx.modelDir(), ctx.host(), model, from.toString(), ext);
		Path target = ModelDiscovery.findVersionEcore(ctx.modelDir(), ctx.host(), model, to.toString(), ext);
		return new MigrationTestGenerator.Spec().setModelName(model).setSourceVersion(from).setTargetVersion(to)
				.setBasePackage(base).setSourceEcore(source)
				.setTargetEcore(target != null && Files.isRegularFile(target) ? target : null)
				.setTestOutputDir(ctx.testOutputDir()).setTestResourceDir(ctx.testResourceDir()).setFileExtension(ext)
				.setWithProfiles(withProfiles).setOverwrite(overwrite);
	}
}
