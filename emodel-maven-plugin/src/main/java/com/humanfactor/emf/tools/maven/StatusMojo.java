package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.engine.LineageStatusEngine;
import com.humanfactor.emf.tools.engine.LineageStatusEngine.Report;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * A whole-lineage health dashboard for a model. It discovers every version under the corpus layout
 * {@code <host>/<Model>/<version>/<base>.ecore}, and for each consecutive step reports whether the
 * copier/migrator pair exists, whether the copier addresses that step's schema delta, and whether
 * the copier still carries unimplemented {@code TODO} hooks — aggregating the per-step checks
 * ({@code diff-versions}, {@code check-coverage}) into one command ({@link LineageStatusEngine}).
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:status \
 *     -Demf.modelName=Library -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
 *     -Demf.modelDirectory=test.model/src/main/resources/model \
 *     -Demf.outputDirectory=test/src/test/java
 * }</pre>
 * With the plugin's {@code <configuration>} set (see the On-Ramp), it's just {@code mvn emodel:status}.
 * Add {@code -Demf.failOnIssues=true} to fail the build on a missing migrator or a coverage gap.
 */
@Mojo(name = "status", requiresProject = false, threadSafe = true)
public class StatusMojo extends AbstractScaffoldMojo {

	@Parameter(property = "emf.modelName")
	private String modelName;

	@Parameter(property = "emf.basePackage")
	private String basePackage;

	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;

	@Parameter(property = "emf.outputDirectory", defaultValue = "src/main/java")
	private File outputDirectory;

	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;

	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Fail the build when any step is missing a migrator or leaves a change unaddressed. */
	@Parameter(property = "emf.failOnIssues", defaultValue = "false")
	private boolean failOnIssues;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		basePackage = require(basePackage, "basePackage",
				"Base Java package the copier/migrator pairs live under (e.g. com.acme.model)");

		VersionSpec conventions = new VersionSpec().setModelName(modelName).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		Path modelRoot = modelDirectory.toPath().resolve(conventions.getHost()).resolve(modelName);
		if (!Files.isDirectory(modelRoot)) {
			throw new MojoFailureException("no versions found under " + modelRoot);
		}
		String ecoreFileName = conventions.getModelFileBaseName() + ".ecore";

		List<Version> versions = discoverVersions(modelRoot, ecoreFileName);
		if (versions.size() < 2) {
			throw new MojoFailureException("need at least two versions under " + modelRoot + " (found "
					+ versions.size() + ")");
		}
		List<Path> ecores = new ArrayList<Path>();
		for (Version version : versions) {
			ecores.add(modelRoot.resolve(version.toString()).resolve(ecoreFileName));
		}

		try {
			Report report = LineageStatusEngine.analyze(modelName, versions, ecores, basePackage,
					outputDirectory.toPath());
			for (String line : report.render().split("\n", -1)) {
				getLog().info(line);
			}
			if (failOnIssues && report.hasBlockingIssues()) {
				throw new MojoFailureException("Lineage has " + report.getStepsMissingMigrator()
						+ " step(s) missing a migrator and " + report.getStepsWithGaps()
						+ " with coverage gaps (see above).");
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("status failed: " + e.getMessage(), e);
		}
	}

	/** Version subdirectories of {@code modelRoot} that contain the Ecore, ordered oldest-first. */
	private List<Version> discoverVersions(Path modelRoot, String ecoreFileName) throws MojoFailureException {
		List<Version> versions = new ArrayList<Version>();
		try (java.util.stream.Stream<Path> entries = Files.list(modelRoot)) {
			for (Path entry : (Iterable<Path>) entries::iterator) {
				if (!Files.isDirectory(entry) || !Files.isRegularFile(entry.resolve(ecoreFileName))) {
					continue;
				}
				try {
					versions.add(Version.parse(entry.getFileName().toString()));
				} catch (ScaffoldException ignored) {
					// not a version directory — skip
				}
			}
		} catch (IOException e) {
			throw new MojoFailureException("could not list versions under " + modelRoot + ": " + e.getMessage(), e);
		}
		Collections.sort(versions, Comparator.naturalOrder());
		return versions;
	}
}
