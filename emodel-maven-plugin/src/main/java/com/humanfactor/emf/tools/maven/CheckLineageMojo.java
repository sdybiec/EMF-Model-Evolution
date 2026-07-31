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

import com.humanfactor.emf.tools.engine.LineageIntegrityEngine;
import com.humanfactor.emf.tools.engine.LineageIntegrityEngine.Report;
import com.humanfactor.emf.tools.engine.LineageIntegrityEngine.Violation;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Checks a model lineage's structural integrity as a build gate ({@link LineageIntegrityEngine}):
 * unique version-carrying nsURIs, migrator steps that join distinct present versions and increase,
 * and a step graph with a single terminal, no cycles, and every version reaching it — the invariants
 * the corpus's {@code LibraryLineageInvariantsTest} asserts, here for any project.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:check-lineage \
 *     -Demf.modelName=Library -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
 *     -Demf.modelDirectory=test.model/src/main/resources/model -Demf.outputDirectory=test/src/test/java
 * }</pre>
 * In a configured project it's just {@code mvn emodel:check-lineage}. Fails the build on any
 * violation by default ({@code -Demf.failOnViolations=false} to only report).
 */
@Mojo(name = "check-lineage", requiresProject = false, threadSafe = true)
public class CheckLineageMojo extends AbstractScaffoldMojo {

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

	/** Fail the build on any integrity violation. */
	@Parameter(property = "emf.failOnViolations", defaultValue = "true")
	private boolean failOnViolations;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		basePackage = require(basePackage, "basePackage",
				"Base Java package the migrators live under (e.g. com.acme.model)");

		VersionSpec conventions = new VersionSpec().setModelName(modelName).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		Path modelRoot = modelDirectory.toPath().resolve(conventions.getHost()).resolve(modelName);
		if (!Files.isDirectory(modelRoot)) {
			throw new MojoFailureException("no versions found under " + modelRoot);
		}
		String ecoreFileName = conventions.getModelFileBaseName() + ".ecore";

		List<Version> versions = discoverVersions(modelRoot, ecoreFileName);
		if (versions.isEmpty()) {
			throw new MojoFailureException("no versions found under " + modelRoot);
		}
		List<Path> ecores = new ArrayList<Path>();
		for (Version version : versions) {
			ecores.add(modelRoot.resolve(version.toString()).resolve(ecoreFileName));
		}

		try {
			Report report = LineageIntegrityEngine.analyze(versions, ecores, basePackage, outputDirectory.toPath());
			getLog().info("check-lineage: " + report.getVersionCount() + " version(s), " + report.getStepCount()
					+ " migrator step(s)");
			if (report.isClean()) {
				getLog().info("  OK - lineage is internally consistent (unique nsURIs, single terminal, no cycles).");
				return;
			}
			for (Violation v : report.getViolations()) {
				getLog().warn("  [" + v.getCategory() + "] " + v.getMessage());
			}
			if (failOnViolations) {
				throw new MojoFailureException(report.getViolations().size()
						+ " lineage integrity violation(s) (see above).");
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("check-lineage failed: " + e.getMessage(), e);
		}
	}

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
