package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;

import com.humanfactor.emf.tools.EModelSettings;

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

	/** The model resources root, defaulting to the corpus convention. */
	public Path modelDir() {
		return root.resolve(setting(EModelSettings.MODEL_DIRECTORY, "src/main/resources/model"));
	}

	/** The Java source root, defaulting to the corpus convention. */
	public Path outputDir() {
		return root.resolve(setting(EModelSettings.OUTPUT_DIRECTORY, "src/main/java"));
	}

	/** The test Java source root the generated migration tests are written under. */
	public Path testOutputDir() {
		return root.resolve(setting(EModelSettings.TEST_OUTPUT_DIRECTORY, "src/test/java"));
	}

	/** The test resources root the generated sample fixtures are written under. */
	public Path testResourceDir() {
		return root.resolve(setting(EModelSettings.TEST_RESOURCE_DIRECTORY, "src/test/resources"));
	}

	/** The nsURI authority, from the {@code host} setting or derived from {@code nsUriBase}. */
	public String host() {
		String h = settings.get(EModelSettings.HOST);
		if (h != null && !h.isEmpty()) {
			return h;
		}
		String ns = setting(EModelSettings.NS_URI_BASE, "");
		int scheme = ns.indexOf("://");
		String rest = scheme < 0 ? ns : ns.substring(scheme + 3);
		int slash = rest.indexOf('/');
		return slash < 0 ? rest : rest.substring(0, slash);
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
