package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Component;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.sonatype.plexus.build.incremental.BuildContext;

import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.scaffold.VersionScaffold;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Scaffolds the model side of a new EModel version — the "add a version" on-ramp.
 * Writes a minimal but valid {@code .ecore} (and, for a generated version, the
 * matching {@code .genmodel}) under the corpus layout
 * {@code <host>/<ModelName>/<version>/} so the files land where a scanning evolution
 * builder expects them (see docs/Library-Evolution-Test-Cases.md §4).
 *
 * <p>Runs standalone (no project required):
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:add-version \
 *     -Demf.modelName=Library -Demf.version=2.4.0 -Demf.generated=true \
 *     -Demf.basePackage=com.humanfactor.emf.emodel.manager.test.model \
 *     -Demf.modelDirectory=test.model/src/main/resources/model
 * }</pre>
 *
 * <p>The Ecore is a one-class skeleton; edit it to add the real schema. This goal
 * scaffolds only the model files (steps 1-2). To wire the version into the migration
 * chain, run the {@code new-migrator} goal for the predecessor step, then follow the
 * remaining §4 steps (instance data, builder wiring, docs).
 *
 * <p>{@code modelName} and {@code version} (and {@code basePackage} for a generated
 * version) may be omitted; on an interactive build the goal prompts for them (under
 * {@code -B}/{@code --batch-mode} it fails naming what to pass).
 */
@Mojo(name = "add-version", requiresProject = false, threadSafe = true)
public class AddVersionMojo extends AbstractScaffoldMojo {

	/** Model name, e.g. {@code Library}. Prompted if omitted. */
	@Parameter(property = "emf.modelName")
	private String modelName;

	/** The new version, e.g. {@code 2.4.0}. Prompted if omitted. */
	@Parameter(property = "emf.version")
	private String version;

	/** Also emit a {@code .genmodel} skeleton (generated versions). */
	@Parameter(property = "emf.generated", defaultValue = "false")
	private boolean generated;

	/** Base Java package; required when {@code generated=true} (the genmodel needs it). */
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** Corpus model root the versioned directory is created under. */
	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;

	/** nsURI base; default {@code http://www.humanfactor.com}. */
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;

	// --- optional convention overrides ---
	@Parameter(property = "emf.rootClassName")
	private String rootClassName;
	@Parameter(property = "emf.packageName")
	private String packageName;
	@Parameter(property = "emf.nsPrefix")
	private String nsPrefix;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Overwrite existing files instead of skipping them. */
	@Parameter(property = "emf.overwrite", defaultValue = "false")
	private boolean overwrite;

	@Component
	private BuildContext buildContext;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		version = require(version, "version", "New version (e.g. 2.4.0)");
		if (generated) {
			basePackage = require(basePackage, "basePackage",
					"Base Java package for the genmodel (e.g. com.humanfactor.emf.emodel.manager.test.model)");
		}

		VersionSpec spec = new VersionSpec()
				.setModelName(modelName)
				.setVersion(version)
				.setGenerated(generated)
				.setBasePackage(basePackage)
				.setNsUriBase(nsUriBase)
				.setRootClassName(rootClassName)
				.setPackageName(packageName)
				.setNsPrefix(nsPrefix)
				.setModelFileBaseName(modelFileBaseName);

		Path modelRoot = modelDirectory.toPath();
		getLog().info("Scaffolding " + modelName + " v" + version + (generated ? " (generated)" : " (dynamic)")
				+ " into " + modelRoot);
		try {
			List<Path> written = VersionScaffold.generate(spec, modelRoot, overwrite);
			if (written.isEmpty()) {
				getLog().info("Nothing written — the model files already exist (pass -Demf.overwrite=true to replace).");
			} else {
				for (Path p : written) {
					getLog().info("  created " + p);
					if (buildContext != null) {
						buildContext.refresh(p.toFile());
					}
				}
				getLog().info("Generated " + written.size() + " file(s). Next: edit the Ecore to add the real schema"
						+ (generated ? ", reload + regenerate the genmodel," : ",")
						+ " add a gutenberg instance, then run the new-migrator goal for the predecessor step and"
						+ " wire it into your scanning evolution builder (see docs/Library-Evolution-Test-Cases.md §4).");
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("Failed to write scaffolding: " + e.getMessage(), e);
		}
	}
}
