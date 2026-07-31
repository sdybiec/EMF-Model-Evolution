package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.detect.RenameDetector;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.engine.SchemaDiffEngine;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Reports the structural schema delta between two versions of a model's Ecore — which
 * classifiers/features were added, removed, or changed — and the migration scenario(s) those
 * changes imply. It answers "what does my migrator have to handle for this step?" before you
 * write it (and which {@code -Demf.scenario} to pass {@code new-migrator}).
 *
 * <p>Two ways to name the two Ecores. By path:
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:diff-versions \
 *     -Demf.sourceEcore=.../Library/2.3.0/library.ecore \
 *     -Demf.targetEcore=.../Library/2.4.0/library.ecore
 * }</pre>
 * Or by version, resolved against the corpus layout {@code <host>/<Model>/<version>/<base>.ecore}:
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:diff-versions \
 *     -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
 *     -Demf.modelDirectory=test.model/src/main/resources/model
 * }</pre>
 */
@Mojo(name = "diff-versions", requiresProject = false, threadSafe = true)
public class DiffVersionsMojo extends AbstractScaffoldMojo {

	/** Source (older) version's {@code .ecore}. If set with {@code targetEcore}, version params are ignored. */
	@Parameter(property = "emf.sourceEcore")
	private File sourceEcore;

	/** Target (newer) version's {@code .ecore}. */
	@Parameter(property = "emf.targetEcore")
	private File targetEcore;

	/** Model name, for version-based resolution. Prompted if needed and omitted. */
	@Parameter(property = "emf.modelName")
	private String modelName;

	/** Source version, e.g. {@code 2.3.0} (version-based mode). */
	@Parameter(property = "emf.sourceVersion")
	private String sourceVersion;

	/** Target version, e.g. {@code 2.4.0} (version-based mode). */
	@Parameter(property = "emf.targetVersion")
	private String targetVersion;

	/** Corpus model root, for version-based resolution. */
	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;

	/** nsURI base (version-based path resolution); default {@code http://www.humanfactor.com}. */
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;

	/** Ecore/genmodel base filename (version-based path resolution); default {@code <model>}. */
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Pair unambiguous remove/add sets into renames and moves rather than reporting them separately. */
	@Parameter(property = "emf.detectRenames", defaultValue = "true")
	private boolean detectRenames;

	/**
	 * The rename detector to also report renames as ready-to-declare pairs: {@code heuristic}
	 * (built-in, and what the delta above already uses), {@code compare} (EMF Compare proximity —
	 * needs the {@code emodel-tools-compare} module), or {@code all} (both, merged). The delta itself
	 * always uses the heuristic; this adds a copy-paste rename block from the chosen matcher.
	 */
	@Parameter(property = "emf.matcher", defaultValue = "heuristic")
	private String matcher;

	public void execute() throws MojoFailureException {
		Path source;
		Path target;
		if (sourceEcore != null && targetEcore != null) {
			source = sourceEcore.toPath();
			target = targetEcore.toPath();
		} else {
			modelName = require(modelName, "modelName", "Model name (e.g. Library)");
			sourceVersion = require(sourceVersion, "sourceVersion", "Source version (e.g. 2.3.0)");
			targetVersion = require(targetVersion, "targetVersion", "Target version (e.g. 2.4.0)");
			source = resolveEcore(sourceVersion);
			target = resolveEcore(targetVersion);
		}

		try {
			SchemaDelta delta = SchemaDiffEngine.diff(source, target, detectRenames);
			for (String line : delta.render().split("\n", -1)) {
				getLog().info(line);
			}
			reportRenames(source, target);
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("diff-versions failed: " + e.getMessage(), e);
		}
	}

	/**
	 * Runs the selected {@link RenameDetector} and prints its renames as ready-to-declare pairs plus
	 * the {@code new-migrator} command to bake them in — so the diff feeds the migrator directly.
	 */
	private void reportRenames(Path source, Path target) throws MojoFailureException, IOException {
		DetectedRenames detected;
		RenameDetector detector;
		try {
			detector = RenameDetector.forName(matcher);
			detected = detector.detect(source, target);
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		}
		getLog().info("");
		if (detected.isEmpty()) {
			getLog().info("Renames (" + detector.name() + " matcher): none detected.");
			return;
		}
		getLog().info("Renames (" + detector.name() + " matcher) — declare these in the copier:");
		for (String line : detected.render().split("\n", -1)) {
			if (!line.isEmpty()) {
				getLog().info(line);
			}
		}
		getLog().info("  -> new-migrator -Demf.autoRenames=true -Demf.matcher=" + matcher + " ...");
	}

	/** {@code <modelDirectory>/<host>/<Model>/<version>/<base>.ecore} via the corpus convention. */
	private Path resolveEcore(String version) {
		VersionSpec spec = new VersionSpec().setModelName(modelName).setVersion(version).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		return modelDirectory.toPath().resolve(spec.getHost()).resolve(modelName).resolve(version)
				.resolve(spec.getModelFileBaseName() + ".ecore");
	}
}
