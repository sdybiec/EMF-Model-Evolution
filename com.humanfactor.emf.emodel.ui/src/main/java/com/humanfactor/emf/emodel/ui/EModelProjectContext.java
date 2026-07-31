package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.ProjectLayout;
import com.humanfactor.emf.tools.project.SplitLayout;

/**
 * Adapts an {@code IProject} to what the engines need: its on-disk root {@link Path} and its
 * {@link EModelSettings} (read from {@code .settings}). Keeps the wizards free of resource/IO detail —
 * they compute previews and apply engine calls against {@link #root()} and {@link #settings()}, then
 * {@link #refresh()} the workspace.
 */
public final class EModelProjectContext {

	private final IProject project;
	private final Path root;
	private final EModelSettings settings;

	private EModelProjectContext(IProject project, Path root, EModelSettings settings) {
		this.project = project;
		this.root = root;
		this.settings = settings;
	}

	public static EModelProjectContext of(IProject project) throws Exception {
		Path root = new File(project.getLocation().toOSString()).toPath();
		Path prefs = root.resolve(EModelSettings.SETTINGS_PATH);
		EModelSettings settings = Files.isRegularFile(prefs)
				? EModelSettings.parse(new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8))
				: new EModelSettings();
		return new EModelProjectContext(project, root, settings);
	}

	public IProject project() {
		return project;
	}

	public Path root() {
		return root;
	}

	public EModelSettings settings() {
		return settings;
	}

	public String setting(String key, String fallback) {
		String v = settings.get(key);
		return (v != null && !v.isEmpty()) ? v : fallback;
	}

	/**
	 * The model (corpus) resources root. Honors the persisted {@code MODEL_DIRECTORY} when its
	 * {@code <host>/<Model>} corpus exists, otherwise detects the project's real layout — {@code model} for
	 * a PDE plug-in, {@code src/main/resources/model} for Maven — so the authoring actions read/write the
	 * corpus the project actually uses rather than the Maven convention.
	 */
	public Path modelDir() {
		return root.resolve(ProjectLayout.detectModelDirectory(root, host(),
				corpusSegment(), settings.get(EModelSettings.MODEL_DIRECTORY)));
	}

	/**
	 * The corpus directory segment (the framework's {@code packageId}) that the versioned Ecores live
	 * under — {@code <modelDir>/<host>/<segment>/<version>/}. It is the nsURI's path segment, which equals
	 * the model name for a green-field project but is recorded separately for a brown-field adopt whose
	 * nsURI keeps a segment that is not the model name (e.g. {@code extlibrary.ecore} vs {@code EXTLibrary}).
	 */
	public String corpusSegment() {
		return SplitLayout.corpusSegment(settings);
	}

	/**
	 * The model-file base name — the {@code <base>.ecore}/{@code <base>.evolution}/{@code .<ext>} stem: the
	 * recorded {@code MODEL_FILE_BASE_NAME}, else the model name lower-cased. The one home for the default
	 * that Write Evolution, the runtime adapter, the migration-test generator, split, and Lineage each derived
	 * inline.
	 */
	public String modelFileBaseName() {
		return SplitLayout.modelFileBaseName(settings);
	}

	/**
	 * The Java source root the generated copier/migrator/runtime code lives under. Honors the persisted
	 * {@code OUTPUT_DIRECTORY} when its {@code basePackage} folder exists, otherwise detects the project's
	 * real source folder — {@code src} (or {@code src-gen}) for a PDE plug-in, {@code src/main/java} for
	 * Maven — so, e.g., Generate Runtime Adapter lands the files in a PDE project's actual source folder
	 * rather than a stray {@code src/main/java}.
	 */
	public Path outputDir() {
		return root.resolve(ProjectLayout.detectOutputDirectory(root,
				settings.get(EModelSettings.BASE_PACKAGE), settings.get(EModelSettings.OUTPUT_DIRECTORY)));
	}

	/** The test Java source root the generated migration tests are written under. */
	public Path testOutputDir() {
		return root.resolve(setting(EModelSettings.TEST_OUTPUT_DIRECTORY, "src/test/java"));
	}

	/** The test resources root the generated sample fixtures are written under. */
	public Path testResourceDir() {
		return root.resolve(setting(EModelSettings.TEST_RESOURCE_DIRECTORY, "src/test/resources"));
	}

	/**
	 * The corpus grouping directory: the {@code host} setting when set, otherwise derived from
	 * {@code nsUriBase} (its authority, or — for an authority-less nsURI like the EMF sample's
	 * {@code http:///org/.../library} — the base's last path segment). See
	 * {@link ProjectLayout#corpusHost(String)}; this keeps the Lineage view and the authoring wizards
	 * reading the same {@code <host>/<segment>/<version>/} corpus that freeze-and-bump writes.
	 */
	public String host() {
		String h = settings.get(EModelSettings.HOST);
		if (h != null && !h.isEmpty()) {
			return h;
		}
		return ProjectLayout.corpusHost(setting(EModelSettings.NS_URI_BASE, ""));
	}

	// ===================== split-aware generated-code locations (delegating to SplitLayout) =====================
	// One home for "which project/package/FQN does generated code use", so the generator and every consumer
	// stay in step — the fix for a recurring class of "wrong location" regressions.

	/** Whether this project is a native Eclipse PDE plug-in (Java under {@code src}) vs a Maven/Tycho module. */
	public boolean isNativePde() {
		return SplitLayout.isNativePde(settings);
	}

	/** Whether this project's settings describe an Option B living/legacy/migration split. */
	public boolean isSplit() {
		return SplitLayout.isSplit(settings);
	}

	/** The base package the migration project's copiers/migrators/evolution builder live under. */
	public String migrationBasePackage() {
		return SplitLayout.migrationBasePackage(settings);
	}

	/** The split-aware Java source root for copiers/migrators (the migration project's, else this project's). */
	public Path copierOutputDir() {
		return SplitLayout.copierDirectory(root, settings, settings.get(EModelSettings.BASE_PACKAGE));
	}

	/**
	 * The split-aware corpus (model) input root: the legacy project's corpus on a split, else this project's own
	 * detected model directory. Detected off the corpus segment, so it matches {@link #modelDir()} off-split.
	 */
	public Path corpusInputDir() {
		return SplitLayout.corpusDirectory(root, settings, host());
	}

	/** The generated {@code <migrationBase>.builder.<Model>EvolutionBuilder} the runtime facade imports. */
	public String evolutionBuilderFqn() {
		return SplitLayout.evolutionBuilderFqn(settings);
	}

	/** The package the generated runtime adapter sits under (the runtime bundle's own name for a native-PDE split). */
	public String runtimeFacadeBasePackage() {
		return SplitLayout.runtimeFacadeBasePackage(settings, project.getName());
	}

	/** The generated {@code <facadeBase>.runtime.<Model>Upgrade} facade FQN (empty if the base is unknown). */
	public String runtimeFacadeFqn() {
		return SplitLayout.runtimeFacadeFqn(settings, project.getName());
	}

	/** The generated {@code <facadeBase>.runtime.<Model>BatchUpgradeConfigurer} FQN (empty if base unknown). */
	public String batchUpgradeConfigurerFqn() {
		return SplitLayout.batchUpgradeConfigurerFqn(settings, project.getName());
	}

	/** The migration sibling project (by recorded {@code MIGRATION_PROJECT_NAME}), or {@code null} if absent. */
	public IProject migrationProject() {
		return existingProject(settings.get(EModelSettings.MIGRATION_PROJECT_NAME));
	}

	/** The legacy sibling project (by recorded {@code LEGACY_PROJECT_NAME}), or {@code null} if absent. */
	public IProject legacyProject() {
		return existingProject(settings.get(EModelSettings.LEGACY_PROJECT_NAME));
	}

	/**
	 * The {@code plugin.xml} inside {@code target} at this project's packaging layout — the bundle root for a
	 * native PDE plug-in, {@code src/main/resources} for a Maven/Tycho module. Used to register a migrator
	 * extension in the bundle that actually owns the migrator class (an extension can only load a class from its
	 * own bundle). {@code null} if {@code target} has no on-disk location.
	 */
	public Path pluginXmlIn(IProject target) {
		if (target == null || target.getLocation() == null) {
			return null;
		}
		Path targetRoot = target.getLocation().toFile().toPath();
		return targetRoot.resolve(isNativePde() ? "plugin.xml" : "src/main/resources/plugin.xml");
	}

	/** The dedicated runtime sibling project (by recorded {@code RUNTIME_PROJECT_NAME}), or {@code null}. */
	public IProject runtimeProject() {
		return existingProject(settings.get(EModelSettings.RUNTIME_PROJECT_NAME));
	}

	/**
	 * The {@code <model>.evolution} snapshot's absolute file at THIS (the model) project's resource root — the
	 * one place that path is derived, so Write Evolution never recomputes it (and so it stays put even when the
	 * facade runs off a different project's classpath).
	 */
	public File evolutionResourceFile() {
		String fileBase = modelFileBaseName();
		String resourceDir = ProjectLayout
				.resolveResourceDirectory(setting(EModelSettings.MODEL_DIRECTORY, "src/main/resources/model"));
		String rel = (resourceDir.isEmpty() ? "" : resourceDir + "/") + fileBase + ".evolution";
		return new File(root.toFile(), rel);
	}

	private IProject existingProject(String name) {
		if (name == null || name.trim().isEmpty()) {
			return null;
		}
		IProject p = project.getWorkspace().getRoot().getProject(name);
		return (p != null && p.exists() && p.getLocation() != null) ? p : null;
	}

	public void refresh() throws Exception {
		project.refreshLocal(IResource.DEPTH_INFINITE, null);
	}

	/** Persist the (possibly updated) settings back to {@code .settings}. */
	public void saveSettings() throws Exception {
		Path prefs = root.resolve(EModelSettings.SETTINGS_PATH);
		Files.createDirectories(prefs.getParent());
		Files.write(prefs, settings.render().getBytes(StandardCharsets.UTF_8));
	}
}
