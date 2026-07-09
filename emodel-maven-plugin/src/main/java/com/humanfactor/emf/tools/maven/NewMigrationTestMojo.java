package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.MigrationTestScaffold;
import com.humanfactor.emf.tools.SampleInstanceEngine;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.Version;
import com.humanfactor.emf.tools.VersionSpec;

/**
 * Scaffolds a round-trip test for a migration step: a sample source-version instance fixture
 * (generated from the source Ecore by {@link SampleInstanceEngine}) plus a JUnit test skeleton
 * ({@link MigrationTestScaffold}) that loads the fixture, upgrades it, and {@code fail()}s until you
 * implement the assertions — so a new step is red until its migration is verified. Migrators are the
 * logic-heavy artifacts; this gives them a starting test and a ready fixture instead of a blank page.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:new-migration-test \
 *     -Demf.modelName=Widget -Demf.sourceVersion=1.0.0 -Demf.targetVersion=2.0.0 \
 *     -Demf.basePackage=com.acme.model
 * }</pre>
 * In a configured project (see the On-Ramp) it's just the three version/name-free bits.
 */
@Mojo(name = "new-migration-test", requiresProject = false, threadSafe = true)
public class NewMigrationTestMojo extends AbstractScaffoldMojo {

	@Parameter(property = "emf.modelName")
	private String modelName;
	@Parameter(property = "emf.sourceVersion")
	private String sourceVersion;
	@Parameter(property = "emf.targetVersion")
	private String targetVersion;
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** Overrides the source Ecore location (otherwise resolved by convention from the model dir). */
	@Parameter(property = "emf.sourceEcore")
	private File sourceEcore;
	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Test source root the test class is written under. */
	@Parameter(property = "emf.testOutputDirectory", defaultValue = "src/test/java")
	private File testOutputDirectory;
	/** Test resources root the sample fixture is written under. */
	@Parameter(property = "emf.testResourceDirectory", defaultValue = "src/test/resources")
	private File testResourceDirectory;

	/** Overwrite an existing fixture / test instead of skipping. */
	@Parameter(property = "emf.overwrite", defaultValue = "false")
	private boolean overwrite;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Widget)");
		sourceVersion = require(sourceVersion, "sourceVersion", "Source version (e.g. 1.0.0)");
		targetVersion = require(targetVersion, "targetVersion", "Target version (e.g. 2.0.0)");
		basePackage = require(basePackage, "basePackage", "Base Java package (e.g. com.acme.model)");

		VersionSpec conventions = new VersionSpec().setModelName(modelName).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		String ext = conventions.getModelFileBaseName();
		Path source = sourceEcore != null ? sourceEcore.toPath()
				: modelDirectory.toPath().resolve(conventions.getHost()).resolve(modelName).resolve(sourceVersion)
						.resolve(ext + ".ecore");
		if (!Files.isRegularFile(source)) {
			throw new MojoFailureException("source Ecore not found: " + source);
		}

		try {
			Version srcV = Version.parse(sourceVersion);
			Version tgtV = Version.parse(targetVersion);

			// 1. Fixture: a sample source-version instance, under src/test/resources/fixtures/.
			String ecoreXml = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
			SampleInstanceEngine.Result fixture = SampleInstanceEngine.generate(ecoreXml, modelName);
			String fixtureFileName = modelName.toLowerCase() + "-" + sourceVersion + "." + ext;
			String fixtureResourcePath = "fixtures/" + fixtureFileName;
			Path fixtureFile = testResourceDirectory.toPath().resolve("fixtures").resolve(fixtureFileName);
			write(fixtureFile, fixture.getXmi(), "fixture (" + fixture.getAttributeCount() + " sample attribute(s))");

			// 2. Test: a round-trip skeleton next to the copiers, red until implemented.
			String testPackage = basePackage + ".upgrade";
			String testSource = MigrationTestScaffold.render(modelName, srcV, tgtV, testPackage, fixtureResourcePath);
			String className = modelName + "Migration" + srcV.classSuffix() + "To" + tgtV.classSuffix() + "Test";
			Path testFile = testOutputDirectory.toPath().resolve(testPackage.replace('.', '/'))
					.resolve(className + ".java");
			write(testFile, testSource, "test skeleton");

			getLog().info("Next: fill in the three TODOs in " + className + " to assert the migration.");
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("new-migration-test failed: " + e.getMessage(), e);
		}
	}

	private void write(Path file, String content, String label) throws IOException {
		if (Files.exists(file) && !overwrite) {
			getLog().info("  " + label + ": exists, skipped (pass -Demf.overwrite=true to replace) — " + file);
			return;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		getLog().info("  created " + label + ": " + file);
	}
}
