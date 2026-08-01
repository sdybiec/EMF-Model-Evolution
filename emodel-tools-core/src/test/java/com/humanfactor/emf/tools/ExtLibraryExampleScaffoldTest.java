package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.scaffold.ExtLibraryExampleScaffold;

/**
 * Structure test for {@link ExtLibraryExampleScaffold}: it drives the real adopt + freeze-and-bump engines,
 * so this asserts the shape of the provisioned brown-field example — an adopted 1.0.0 baseline plus an
 * additive 1.1.0 with a scaffolded migrator, recorded settings, and a README. (Compiling + running the
 * migration is the acceptance harness's job; here we prove the generation wiring.)
 */
class ExtLibraryExampleScaffoldTest {

	@Test
	void generatesAnAdoptedAndEvolvedExtLibraryExample(@TempDir Path root) throws Exception {
		Path project = root.resolve("extlibrary");
		List<Path> written = ExtLibraryExampleScaffold.generate(project);
		assertFalse(written.isEmpty(), "the example scaffold wrote files");

		// Two corpus versions: the adopted baseline and the evolved tip.
		Path ecoreV1 = onlyEcoreUnder(project, "/1.0.0/");
		Path ecoreV2 = onlyEcoreUnder(project, "/1.1.0/");
		String v1 = read(ecoreV1);
		String v2 = read(ecoreV2);

		// Brown-field identity was discovered from the ecore, and the versioned nsURI was kept.
		assertTrue(v1.contains("nsURI=\"http://www.eclipse.org/emf/examples/library/extlibrary/1.0.0\""),
				"baseline kept its versioned nsURI (Strategy A)");
		assertTrue(v2.contains("/extlibrary/1.1.0\""), "the tip nsURI was bumped to 1.1.0");

		// The additive delta lives only on the tip.
		assertFalse(v1.contains("name=\"subtitle\""), "1.0.0 has no subtitle");
		assertTrue(v2.contains("name=\"subtitle\""), "1.1.0 adds Book.subtitle");

		// Adopt generated the authoring artifacts, and freeze-and-bump scaffolded the step's migrator.
		List<Path> java = filesUnder(project.resolve("src/main/java"), ".java");
		assertTrue(java.stream().anyMatch(p -> p.getFileName().toString().contains("VersionCopier")),
				"adopt generated the base copier: " + names(java));
		assertTrue(java.stream().anyMatch(p -> p.getFileName().toString().endsWith("EvolutionBuilder.java")),
				"adopt generated the evolution builder: " + names(java));
		assertTrue(java.stream().anyMatch(p -> p.getFileName().toString().contains("Migrator")),
				"freeze-and-bump scaffolded the 1.0.0 -> 1.1.0 migrator: " + names(java));

		// Recorded identity: kept nsURI, and the brown-field segment (extlibrary) differs from the model name.
		Path settingsFile = project.resolve(EModelSettings.SETTINGS_PATH);
		assertTrue(Files.isRegularFile(settingsFile), "the adopt settings were written");
		EModelSettings s = EModelSettings.parse(read(settingsFile));
		assertEquals("keep", s.get(EModelSettings.NS_URI_STRATEGY), "adopted with Strategy A (keep)");
		assertEquals("1.0.0", s.get(EModelSettings.BASELINE_VERSION), "baseline recorded");
		assertEquals("extlibrary", s.get(EModelSettings.NS_URI_SEGMENT),
				"the brown-field nsURI segment (differs from the model name) is recorded");
		assertFalse(s.get(EModelSettings.MODEL_NAME).equals(s.get(EModelSettings.NS_URI_SEGMENT)),
				"model name and nsURI segment genuinely differ (the brown-field case)");

		assertTrue(Files.isRegularFile(project.resolve("README.md")), "a README was written");
	}

	@Test
	void writesBuildConfigSoTheProjectCompilesInTheIde(@TempDir Path root) throws Exception {
		Path project = root.resolve("extlibrary-example");
		ExtLibraryExampleScaffold.generate(project);

		// .classpath: the Maven source folders + a JRE container (so java.lang.Object resolves) + the Maven
		// container — not a bare 'src' source root with no JRE (the reported "incomplete build path").
		Path dotClasspath = project.resolve(".classpath");
		assertTrue(Files.isRegularFile(dotClasspath), "a .classpath was written");
		String classpath = read(dotClasspath);
		assertTrue(classpath.contains("kind=\"src\" path=\"src/main/java\""), "sources are src/main/java, not src");
		assertTrue(classpath.contains("kind=\"src\" path=\"src/main/resources\""), "resources on the classpath");
		assertTrue(classpath.contains("JRE_CONTAINER"), "the JRE container is on the classpath");

		// pom.xml: so m2e configures the classpath and resolves the EMF + emodel dependencies.
		Path pom = project.resolve("pom.xml");
		assertTrue(Files.isRegularFile(pom), "a pom.xml was written");
		String pomXml = read(pom);
		assertTrue(pomXml.contains("<artifactId>extlibrary-example</artifactId>"), "artifactId matches the project");
		assertTrue(pomXml.contains("com.humanfactor.emf") && pomXml.contains("emodel"),
				"the emodel dependency is declared");

		// .project: the m2e + JDT + EModel natures and their builders.
		Path dotProject = project.resolve(".project");
		assertTrue(Files.isRegularFile(dotProject), "a .project was written");
		String dotProjectXml = read(dotProject);
		assertTrue(dotProjectXml.contains("<name>extlibrary-example</name>"), ".project name matches the folder");
		assertTrue(dotProjectXml.contains("org.eclipse.jdt.core.javanature"), "the JDT nature is present");
		assertTrue(dotProjectXml.contains("org.eclipse.jdt.core.javabuilder"), "the JDT builder is present");
	}

	private static Path onlyEcoreUnder(Path project, String versionDir) throws IOException {
		List<Path> hits = filesUnder(project.resolve("src/main/resources/model"), ".ecore").stream()
				.filter(p -> p.toString().replace('\\', '/').contains(versionDir)).collect(Collectors.toList());
		assertEquals(1, hits.size(), "exactly one ecore under " + versionDir + " (got " + names(hits) + ")");
		return hits.get(0);
	}

	private static List<Path> filesUnder(Path dir, String suffix) throws IOException {
		if (!Files.isDirectory(dir)) {
			return List.of();
		}
		try (Stream<Path> s = Files.walk(dir)) {
			return s.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(suffix))
					.collect(Collectors.toList());
		}
	}

	private static String names(List<Path> paths) {
		return paths.stream().map(p -> p.getFileName().toString()).collect(Collectors.toList()).toString();
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
