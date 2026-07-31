package com.humanfactor.emf.tools.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.scaffold.MigrationTestScaffold;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Orchestrates {@code new-migration-test}: generates the source-version fixtures (via
 * {@link SampleInstanceEngine}), the schema delta (via {@link SchemaDiffEngine}), and the
 * functional/performance/memory tests (via {@link MigrationTestScaffold}), and writes them into a
 * project. The dependency-free core shared by the Maven goal and the Eclipse "Generate Migration
 * Test" action, so both produce identical artifacts. Returns the files it wrote (existing files are
 * skipped unless {@code overwrite}).
 */
public final class MigrationTestGenerator {

	private MigrationTestGenerator() {
	}

	/** Resolved inputs for {@link #generate(Spec)}. */
	public static final class Spec {
		private String modelName;
		private Version sourceVersion;
		private Version targetVersion;
		private String basePackage;
		private Path sourceEcore;
		private Path targetEcore; // optional — drives the functional test's delta checklist
		private Path testOutputDir;
		private Path testResourceDir;
		private String fileExtension;
		private boolean withProfiles;
		private boolean overwrite;

		public Spec setModelName(String v) {
			this.modelName = v;
			return this;
		}

		public Spec setSourceVersion(Version v) {
			this.sourceVersion = v;
			return this;
		}

		public Spec setTargetVersion(Version v) {
			this.targetVersion = v;
			return this;
		}

		public Spec setBasePackage(String v) {
			this.basePackage = v;
			return this;
		}

		public Spec setSourceEcore(Path v) {
			this.sourceEcore = v;
			return this;
		}

		public Spec setTargetEcore(Path v) {
			this.targetEcore = v;
			return this;
		}

		public Spec setTestOutputDir(Path v) {
			this.testOutputDir = v;
			return this;
		}

		public Spec setTestResourceDir(Path v) {
			this.testResourceDir = v;
			return this;
		}

		public Spec setFileExtension(String v) {
			this.fileExtension = v;
			return this;
		}

		public Spec setWithProfiles(boolean v) {
			this.withProfiles = v;
			return this;
		}

		public Spec setOverwrite(boolean v) {
			this.overwrite = v;
			return this;
		}
	}

	/**
	 * Generates the fixtures and tests for {@code spec} and returns the files written (skips existing
	 * ones unless {@code overwrite}).
	 */
	public static List<Path> generate(Spec spec) throws ScaffoldException, IOException {
		if (spec.sourceEcore == null || !Files.isRegularFile(spec.sourceEcore)) {
			throw new ScaffoldException("source Ecore not found: " + spec.sourceEcore);
		}
		String ecoreXml = new String(Files.readAllBytes(spec.sourceEcore), StandardCharsets.UTF_8);
		String testPackage = spec.basePackage + ".upgrade";
		String facadeFqn = spec.basePackage + ".runtime." + spec.modelName + "Upgrade";
		Path testPackageDir = spec.testOutputDir.resolve(testPackage.replace('.', '/'));
		Path fixturesDir = spec.testResourceDir.resolve("fixtures");
		String ext = spec.fileExtension;
		String lower = spec.modelName.toLowerCase();
		List<Path> written = new ArrayList<Path>();

		SchemaDelta delta = null;
		if (spec.targetEcore != null && Files.isRegularFile(spec.targetEcore)) {
			delta = SchemaDiffEngine.diff(spec.sourceEcore, spec.targetEcore, true);
		}

		// Functional: a populated source-version fixture + the delta-driven round-trip test.
		String fixtureName = lower + "-" + spec.sourceVersion + "." + ext;
		String fixtureResourcePath = "fixtures/" + fixtureName;
		SampleInstanceEngine.Result fixture = SampleInstanceEngine.generateSized(ecoreXml, spec.modelName, 12, 1L);
		write(fixturesDir.resolve(fixtureName), fixture.getXmi(), spec.overwrite, written);
		String functional = MigrationTestScaffold.renderFunctional(spec.modelName, spec.sourceVersion,
				spec.targetVersion, testPackage, facadeFqn, fixtureResourcePath, delta);
		String functionalClass = spec.modelName + "Migration" + spec.sourceVersion.classSuffix() + "To"
				+ spec.targetVersion.classSuffix() + "Test";
		write(testPackageDir.resolve(functionalClass + ".java"), functional, spec.overwrite, written);

		if (spec.withProfiles) {
			List<String[]> sized = new ArrayList<String[]>();
			for (int size : new int[] { 20, 200 }) {
				String name = lower + "-" + spec.sourceVersion + "-" + size + "." + ext;
				SampleInstanceEngine.Result data = SampleInstanceEngine.generateSized(ecoreXml, spec.modelName, size, 1L);
				write(fixturesDir.resolve(name), data.getXmi(), spec.overwrite, written);
				sized.add(new String[] { String.valueOf(size), "fixtures/" + name });
			}
			String largest = sized.get(sized.size() - 1)[1];
			write(testPackageDir.resolve(spec.modelName + "MigrationPerformanceTest.java"),
					MigrationTestScaffold.renderPerformance(spec.modelName, testPackage, facadeFqn, sized),
					spec.overwrite, written);
			write(testPackageDir.resolve(spec.modelName + "MigrationMemoryTest.java"),
					MigrationTestScaffold.renderMemory(spec.modelName, testPackage, facadeFqn, largest),
					spec.overwrite, written);
		}
		return written;
	}

	/** The convention-based path of a step's functional test, relative to a project root. */
	public static Path functionalTestPath(Path testOutputDir, String basePackage, String modelName,
			Version sourceVersion, Version targetVersion) {
		String className = modelName + "Migration" + sourceVersion.classSuffix() + "To"
				+ targetVersion.classSuffix() + "Test";
		return testOutputDir.resolve((basePackage + ".upgrade").replace('.', '/')).resolve(className + ".java");
	}

	private static void write(Path file, String content, boolean overwrite, List<Path> written) throws IOException {
		if (Files.exists(file) && !overwrite) {
			return;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file);
	}
}
