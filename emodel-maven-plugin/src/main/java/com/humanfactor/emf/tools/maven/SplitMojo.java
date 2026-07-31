package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.engine.LegacySplitExtractEngine;

/**
 * Splits an existing single-project (live-model) EModel project into the Option B
 * <b>living/legacy/migration</b> three-module reactor — moving the legacy versions and their generated
 * code into a separate project (see {@code docs/EModel-Living-Legacy-Split-Design.md}).
 *
 * <p>Non-destructive: it reads the current project and writes a fresh reactor under
 * {@code -Demf.targetDirectory}; review it, then replace the old project. The model coordinates default to
 * the project's {@code .settings} (falling back to prompts / {@code -Demf.*}).
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:split -Demf.targetDirectory=../widgets-split
 * }</pre>
 */
@Mojo(name = "split", requiresProject = false, threadSafe = true)
public class SplitMojo extends AbstractScaffoldMojo {

	/** The existing project to split. Default: the current project's base directory. */
	@Parameter(property = "emf.sourceDirectory", defaultValue = "${project.basedir}")
	private File sourceDirectory;

	/** Where to write the new living/legacy/migration reactor (must not already contain a reactor). */
	@Parameter(property = "emf.targetDirectory")
	private File targetDirectory;

	/** Maven groupId for the generated reactor. Default: the current project's groupId. */
	@Parameter(property = "emf.groupId", defaultValue = "${project.groupId}")
	private String groupId;

	/** Maven artifactId for the reactor (the modules are suffixed {@code -model}/{@code -legacy}/{@code -migration}). */
	@Parameter(property = "emf.artifactId", defaultValue = "${project.artifactId}")
	private String artifactId;

	/** Model name (e.g. {@code Widget}). Default: the {@code modelName} in the project's {@code .settings}. */
	@Parameter(property = "emf.modelName")
	private String modelName;

	/** Java base package. Default: the {@code basePackage} in the project's {@code .settings}. */
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** nsURI base (e.g. {@code http://acme.com}). Default: the {@code nsUriBase} in the project's {@code .settings}. */
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;

	/** Corpus host segment (e.g. {@code acme.com}). Default: the {@code host} in the project's {@code .settings}. */
	@Parameter(property = "emf.host")
	private String host;

	/** Ecore/instance file base name. Default: the {@code .settings} value, else the lowercased model name. */
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** The framework version the generated poms depend on. */
	@Parameter(property = "emf.emodelVersion", defaultValue = "1.0.0-SNAPSHOT")
	private String emodelVersion;

	/**
	 * Preserve the original project as the living module (adding the legacy + migration modules alongside)
	 * instead of writing a fresh three-module reactor that orphans it. The original is left untouched but for
	 * an additive {@code .settings} routing {@code freeze-and-bump} to the generated siblings.
	 */
	@Parameter(property = "emf.preserveOriginal", defaultValue = "false")
	private boolean preserveOriginal;

	/**
	 * Packaging of the generated modules: {@code maven} (default), {@code tycho} ({@code eclipse-plugin} PDE
	 * built by Maven/Tycho), or {@code pde} (<b>native</b>, pom-less Eclipse PDE plug-ins built by PDE).
	 */
	@Parameter(property = "emf.packaging", defaultValue = "maven")
	private String packaging;

	/** The living project's name/bundle (preserve-original only). Default: the source project's artifactId. */
	@Parameter(property = "emf.livingProjectName")
	private String livingProjectName;

	/**
	 * The framework runtime p2 site a Tycho split's {@code .target} resolves the framework bundles from
	 * (default: a placeholder to edit). A published site URL, or a local {@code file:} URL of the releng
	 * repository output. Only used with {@code -Demf.packaging=tycho}.
	 */
	@Parameter(property = "emf.frameworkP2Repo")
	private String frameworkP2Repo;

	public void execute() throws MojoFailureException {
		Path source = sourceDirectory.toPath();
		EModelSettings settings = loadSettings(source);

		modelName = require(coalesce(modelName, settings.get(EModelSettings.MODEL_NAME)), "modelName",
				"Model name (e.g. Widget)");
		basePackage = require(coalesce(basePackage, settings.get(EModelSettings.BASE_PACKAGE)), "basePackage",
				"Java base package (e.g. com.acme.widget)");
		nsUriBase = require(coalesce(nsUriBase, settings.get(EModelSettings.NS_URI_BASE)), "nsUriBase",
				"nsURI base (e.g. http://acme.com)");
		host = require(coalesce(host, settings.get(EModelSettings.HOST)), "host", "Corpus host (e.g. acme.com)");
		modelFileBaseName = coalesce(modelFileBaseName, settings.get(EModelSettings.MODEL_FILE_BASE_NAME),
				modelName.toLowerCase());
		String target = require(targetDirectory == null ? null : targetDirectory.getPath(), "targetDirectory",
				"Where to write the split reactor (e.g. ../" + artifactId + "-split)");
		targetDirectory = new File(target);

		String pkg = packaging == null ? "" : packaging.trim();
		EModelProjectSpec.PackagingStyle style = "tycho".equalsIgnoreCase(pkg) ? EModelProjectSpec.PackagingStyle.TYCHO
				: "pde".equalsIgnoreCase(pkg) ? EModelProjectSpec.PackagingStyle.PDE
						: EModelProjectSpec.PackagingStyle.MAVEN;
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId(groupId).setArtifactId(artifactId)
				.setBasePackage(basePackage).setModelName(modelName)
				.setNsUriBase(nsUriBase).setHost(host)
				.setModelFileBaseName(modelFileBaseName)
				// Brown-field: carry the nsURI segment so the generated living module records NS_URI_SEGMENT and its
				// corpus reads resolve <host>/<segment>/ rather than <host>/<modelName>/ (else Lineage shows 0).
				.setNsUriSegment(settings.get(EModelSettings.NS_URI_SEGMENT))
				.setEmodelVersion(emodelVersion)
				.setLivingProjectName(coalesce(livingProjectName, artifactId))
				.setFrameworkP2Repo(frameworkP2Repo);

		LegacySplitExtractEngine.Options options = new LegacySplitExtractEngine.Options()
				.setPreserveOriginal(preserveOriginal).setPackaging(style);

		try {
			LegacySplitExtractEngine.Result result = LegacySplitExtractEngine.extract(source, spec,
					targetDirectory.toPath(), options);
			if (preserveOriginal) {
				getLog().info("split " + modelName + ": preserved " + source.getFileName() + " as the living module; "
						+ "wrote the " + style.name().toLowerCase() + " legacy + migration reactor to " + targetDirectory);
				getLog().info("  living:   " + source + " (untouched; .settings now route freeze-and-bump to the reactor)");
			} else {
				getLog().info("split " + modelName + ": wrote a " + style.name().toLowerCase()
						+ " living/legacy/migration reactor to " + targetDirectory);
				getLog().info("  living  (model/):     the tip + " + result.getLivingPackages());
			}
			getLog().info("  legacy  (legacy/):    " + result.getLegacyPackages().size() + " frozen generated package(s) "
					+ result.getLegacyPackages() + " + the frozen corpus + plugin.xml");
			getLog().info("  migration (migration/): " + result.getMigrationPackages()
					+ " (evolution builder regenerated to name the living + legacy projects)");
			getLog().info("  " + result.getWritten().size() + " files written. The source project is preserved — "
					+ "review " + targetDirectory + (preserveOriginal ? "." : ", then replace the old project with it."));
		} catch (IllegalStateException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("split failed: " + e.getMessage(), e);
		}
	}

	private EModelSettings loadSettings(Path source) {
		Path prefs = source.resolve(EModelSettings.SETTINGS_PATH);
		try {
			if (Files.isRegularFile(prefs)) {
				return EModelSettings.parse(new String(Files.readAllBytes(prefs), StandardCharsets.UTF_8));
			}
		} catch (IOException ignored) {
			// fall through to an empty settings — the required values are then prompted / passed
		}
		return new EModelSettings();
	}

	private static String coalesce(String... values) {
		for (String v : values) {
			if (v != null && !v.trim().isEmpty()) {
				return v.trim();
			}
		}
		return null;
	}
}
