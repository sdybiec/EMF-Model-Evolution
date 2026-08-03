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
		List<Path> java = filesUnder(project.resolve("src"), ".java");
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

		Path readme = project.resolve("README.md");
		assertTrue(Files.isRegularFile(readme), "a README was written");
		// The README documents the native-PDE prerequisite: set a target platform carrying the Cambium + EMF
		// runtime, since (unlike Maven) the bundles resolve via Require-Bundle, not from ~/.m2.
		String readmeText = read(readme);
		assertTrue(readmeText.contains("target platform"), "the README documents the target-platform requirement");
		assertTrue(readmeText.contains("com.humanfactor.emf.emodel.runtime.feature.feature.group"),
				"the README names the EModel Runtime feature to install");
		assertTrue(readmeText.contains("org.eclipse.emf.sdk.feature.group"),
				"the README names the EMF SDK feature to install");
	}

	@Test
	void writesNativePdeBuildConfigSoItResolvesAgainstTheInstalledBundles(@TempDir Path root) throws Exception {
		Path project = root.resolve("extlibrary-example");
		ExtLibraryExampleScaffold.generate(project);

		// A native PDE plug-in: it resolves the Cambium runtime through Require-Bundle against the target
		// platform (the INSTALLED bundles), not by m2e pulling artifacts out of ~/.m2 — so NO pom.xml.
		assertFalse(Files.isRegularFile(project.resolve("pom.xml")), "native PDE has no pom.xml");

		// MANIFEST.MF: the plug-in identity + Require-Bundle on the installed Cambium framework and EMF runtime.
		Path manifest = project.resolve("META-INF/MANIFEST.MF");
		assertTrue(Files.isRegularFile(manifest), "a MANIFEST.MF was written");
		String mf = read(manifest);
		assertTrue(mf.contains("Bundle-SymbolicName: extlibrary-example"), "the BSN matches the project");
		assertTrue(mf.contains("Require-Bundle:"), "dependencies resolve via Require-Bundle");
		assertTrue(mf.contains("com.humanfactor.emf.emodel"), "requires the installed Cambium framework bundle");
		assertTrue(mf.contains("org.eclipse.emf.ecore"), "requires the installed EMF runtime");

		// build.properties: compile src/ and ship the model/ corpus (there is no Maven resources step).
		Path buildProps = project.resolve("build.properties");
		assertTrue(Files.isRegularFile(buildProps), "a build.properties was written");
		String bp = read(buildProps);
		assertTrue(bp.contains("source.. = src/"), "src/ is the compiled source folder");
		assertTrue(bp.contains("model/"), "the model/ corpus ships in the bundle");

		// .classpath: the src source folder + a JRE container (so java.lang.Object resolves) + the PDE
		// requiredPlugins container — not a bare 'src' with no JRE (the reported "incomplete build path"), and
		// no m2e container.
		Path dotClasspath = project.resolve(".classpath");
		assertTrue(Files.isRegularFile(dotClasspath), "a .classpath was written");
		String classpath = read(dotClasspath);
		assertTrue(classpath.contains("kind=\"src\" path=\"src\""), "sources are src");
		assertTrue(classpath.contains("JRE_CONTAINER"), "the JRE container is on the classpath");
		assertTrue(classpath.contains("org.eclipse.pde.core.requiredPlugins"),
				"the PDE requiredPlugins container resolves Require-Bundle from the target platform");
		assertFalse(classpath.contains("MAVEN2_CLASSPATH_CONTAINER"), "no m2e container");

		// .project: the PDE + JDT + EModel natures and their builders — no m2e.
		Path dotProject = project.resolve(".project");
		assertTrue(Files.isRegularFile(dotProject), "a .project was written");
		String dotProjectXml = read(dotProject);
		assertTrue(dotProjectXml.contains("<name>extlibrary-example</name>"), ".project name matches the folder");
		assertTrue(dotProjectXml.contains("org.eclipse.pde.PluginNature"), "the PDE nature is present");
		assertTrue(dotProjectXml.contains("org.eclipse.jdt.core.javanature"), "the JDT nature is present");
		assertFalse(dotProjectXml.contains("m2e"), "no m2e nature/builder");
	}

	private static Path onlyEcoreUnder(Path project, String versionDir) throws IOException {
		List<Path> hits = filesUnder(project.resolve("model"), ".ecore").stream()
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
