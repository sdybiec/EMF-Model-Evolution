package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.MigrationTestScaffold;
import com.humanfactor.emf.tools.SampleInstanceEngine;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.SchemaDelta;
import com.humanfactor.emf.tools.SchemaDiffEngine;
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

	/**
	 * Also scaffold a performance and a memory profile test for the model (with sized fixtures),
	 * driven through the generated {@code <Model>Upgrade} facade. Requires the runtime adapter
	 * (emodel:generate-runtime).
	 */
	@Parameter(property = "emf.withProfiles", defaultValue = "false")
	private boolean withProfiles;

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
			String ecoreXml = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
			String testPackage = basePackage + ".upgrade";
			String facadeFqn = basePackage + ".runtime." + modelName + "Upgrade";
			Path testPackageDir = testOutputDirectory.toPath().resolve(testPackage.replace('.', '/'));

			// The schema diff drives the functional test's per-change checklist (if the target is present).
			SchemaDelta delta = null;
			Path target = modelDirectory.toPath().resolve(conventions.getHost()).resolve(modelName)
					.resolve(targetVersion).resolve(ext + ".ecore");
			if (Files.isRegularFile(target)) {
				delta = SchemaDiffEngine.diff(source, target, true);
			}

			// 1. Functional: a populated source-version fixture + a delta-driven round-trip test.
			String fixtureFileName = modelName.toLowerCase() + "-" + sourceVersion + "." + ext;
			String fixtureResourcePath = "fixtures/" + fixtureFileName;
			SampleInstanceEngine.Result fixture = SampleInstanceEngine.generateSized(ecoreXml, modelName, 12, 1L);
			write(testResourceDirectory.toPath().resolve("fixtures").resolve(fixtureFileName), fixture.getXmi(),
					"fixture (" + fixture.getObjectCount() + " objects)");
			String functional = MigrationTestScaffold.renderFunctional(modelName, srcV, tgtV, testPackage, facadeFqn,
					fixtureResourcePath, delta);
			String functionalClass = modelName + "Migration" + srcV.classSuffix() + "To" + tgtV.classSuffix() + "Test";
			write(testPackageDir.resolve(functionalClass + ".java"), functional, "functional test");

			// 2. Optional performance + memory profiles over sized fixtures of the source version.
			if (withProfiles) {
				List<String[]> sized = new ArrayList<String[]>();
				for (int size : new int[] { 20, 200 }) {
					String name = modelName.toLowerCase() + "-" + sourceVersion + "-" + size + "." + ext;
					SampleInstanceEngine.Result data = SampleInstanceEngine.generateSized(ecoreXml, modelName, size, 1L);
					write(testResourceDirectory.toPath().resolve("fixtures").resolve(name), data.getXmi(),
							"sized fixture (" + data.getObjectCount() + " objects)");
					sized.add(new String[] { String.valueOf(size), "fixtures/" + name });
				}
				String largest = sized.get(sized.size() - 1)[1];
				write(testPackageDir.resolve(modelName + "MigrationPerformanceTest.java"),
						MigrationTestScaffold.renderPerformance(modelName, testPackage, facadeFqn, sized),
						"performance profile test");
				write(testPackageDir.resolve(modelName + "MigrationMemoryTest.java"),
						MigrationTestScaffold.renderMemory(modelName, testPackage, facadeFqn, largest),
						"memory profile test");
			}

			getLog().info("Next: strengthen " + functionalClass + " with the value assertions in its delta checklist"
					+ (withProfiles ? "; the profile tests run as-is." : "."));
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
