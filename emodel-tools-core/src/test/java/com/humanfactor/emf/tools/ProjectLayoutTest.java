package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.project.ProjectLayout;

class ProjectLayoutTest {

	private static Path write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static String genmodel(String modelDirectory) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\"\n"
				+ "    modelDirectory=\"" + modelDirectory + "\" modelName=\"MyModel\"/>\n";
	}

	private static String dotClasspath(String... srcEntries) {
		StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<classpath>\n");
		for (String e : srcEntries) {
			sb.append(e).append("\n");
		}
		sb.append("  <classpathentry kind=\"con\" path=\"org.eclipse.jdt.launching.JRE_CONTAINER\"/>\n");
		sb.append("  <classpathentry kind=\"output\" path=\"bin\"/>\n</classpath>\n");
		return sb.toString();
	}

	@Test
	void corpusHostIsTheAuthorityOrTheLastPathSegmentWhenThereIsNone() {
		// Common case: the authority is the corpus grouping dir.
		assertEquals("acme.com", ProjectLayout.corpusHost("http://acme.com/Foo"));
		assertEquals("www.humanfactor.com", ProjectLayout.corpusHost("http://www.humanfactor.com"));
		// Authority + path: still the authority.
		assertEquals("acme.com", ProjectLayout.corpusHost("http://acme.com/models"));
		// No authority (the EMF sample): fall back to the base's last path segment, never empty, so the
		// corpus does not collapse onto the model dir.
		assertEquals("library", ProjectLayout.corpusHost("http:///org/eclipse/emf/examples/library"));
		assertEquals("", ProjectLayout.corpusHost(null));
	}

	@Test
	void genmodelModelDirectoryDropsTheLeadingProjectSegment(@TempDir Path root) throws Exception {
		assertEquals("src", ProjectLayout.genmodelSourceDirectory(write(root.resolve("m.genmodel"),
				genmodel("/MyModel/src"))), "the PDE/EMF layout: project source folder is src");
		assertEquals("src/main/java", ProjectLayout.genmodelSourceDirectory(write(root.resolve("m2.genmodel"),
				genmodel("/my-model/src/main/java"))), "a Maven-layout genmodel keeps its nested source path");
		assertNull(ProjectLayout.genmodelSourceDirectory(root.resolve("absent.genmodel")), "no genmodel -> null");
	}

	@Test
	void outputDirectoryPrefersTheGenmodelOverEverythingElse(@TempDir Path root) throws Exception {
		write(root.resolve("model/my.genmodel"), genmodel("/MyModel/src"));
		write(root.resolve(".classpath"), dotClasspath("  <classpathentry kind=\"src\" path=\"other\"/>"));
		assertEquals("src", ProjectLayout.resolveOutputDirectory(root, root.resolve("model/my.genmodel"),
				"com.acme", "src/main/java"), "the genmodel wins");
	}

	@Test
	void outputDirectoryFallsBackToTheClasspathSourceFolder(@TempDir Path root) throws Exception {
		write(root.resolve(".classpath"), dotClasspath("  <classpathentry kind=\"src\" path=\"src\"/>"));
		assertEquals("src", ProjectLayout.resolveOutputDirectory(root, null, null, "src/main/java"),
				"no genmodel -> the single .classpath source folder");
	}

	@Test
	void outputDirectoryPicksTheSourceFolderThatHoldsTheBasePackage(@TempDir Path root) throws Exception {
		write(root.resolve(".classpath"), dotClasspath(
				"  <classpathentry kind=\"src\" path=\"src\"/>",
				"  <classpathentry kind=\"src\" path=\"src-gen\"/>"));
		Files.createDirectories(root.resolve("src-gen/com/acme")); // base package already lives under src-gen
		assertEquals("src-gen", ProjectLayout.resolveOutputDirectory(root, null, "com.acme", "src/main/java"),
				"the source folder that already holds the base package is chosen");
	}

	@Test
	void classpathSourceFoldersPutTestFoldersLastAndSkipProjectRefs(@TempDir Path root) throws Exception {
		write(root.resolve(".classpath"), dotClasspath(
				"  <classpathentry kind=\"src\" path=\"/OtherProject\"/>",
				"  <classpathentry kind=\"src\" output=\"target/test-classes\" path=\"src/test/java\">",
				"    <attributes><attribute name=\"test\" value=\"true\"/></attributes>",
				"  </classpathentry>",
				"  <classpathentry kind=\"src\" path=\"src\"/>"));
		assertEquals(java.util.Arrays.asList("src", "src/test/java"),
				ProjectLayout.classpathSourceDirectories(root),
				"main source first, test source last, the /OtherProject reference dropped");
	}

	@Test
	void outputDirectoryFallsBackWhenNothingIsDetectable(@TempDir Path root) throws Exception {
		assertEquals("src/main/java", ProjectLayout.resolveOutputDirectory(root, null, "com.acme", "src/main/java"),
				"no genmodel, no .classpath -> the given fallback");
	}

	@Test
	void resourceDirectoryIsTheModelFoldersBundleRoot() {
		assertEquals("src/main/resources", ProjectLayout.resolveResourceDirectory("src/main/resources/model"),
				"a Maven corpus ships the .evolution from src/main/resources");
		assertEquals("", ProjectLayout.resolveResourceDirectory("model"),
				"a PDE plug-in ships it from the project root");
		assertEquals("src/main/resources", ProjectLayout.resolveResourceDirectory("src/main/resources/model/"),
				"a trailing slash is ignored");
		assertEquals("schemas", ProjectLayout.resolveResourceDirectory("schemas"),
				"a non-conventional model folder is treated as the resource root itself");
	}

	@Test
	void modelDirectoryIsTheEcoresModelAncestor(@TempDir Path root) throws Exception {
		assertEquals("model", ProjectLayout.resolveModelDirectory(root, root.resolve("model/widget.ecore"),
				"src/main/resources/model"), "a PDE project keeps its Ecores in model/");
		assertEquals("src/main/resources/model", ProjectLayout.resolveModelDirectory(root,
				root.resolve("src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore"), "fallback"),
				"a Maven corpus resolves to its model root, not the version dir");
		assertEquals("schemas", ProjectLayout.resolveModelDirectory(root, root.resolve("schemas/widget.ecore"),
				"fallback"), "no model/ ancestor -> the Ecore's own folder");
		assertEquals("fallback", ProjectLayout.resolveModelDirectory(root, root.resolve("widget.ecore"), "fallback"),
				"an Ecore at the project root -> the fallback");
	}

	private static void corpus(Path modelDir, String host, String model) throws Exception {
		Files.createDirectories(modelDir.resolve(host).resolve(model).resolve("1.0.0"));
	}

	@Test
	void detectHonorsThePersistedSettingWhenItsCorpusExists(@TempDir Path root) throws Exception {
		corpus(root.resolve("custom/models"), "acme.com", "Widget");
		assertEquals("custom/models", ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", "custom/models"),
				"the persisted MODEL_DIRECTORY is honored when its <host>/<Model> corpus is present");
	}

	@Test
	void detectFindsThePdeModelFolderWhenTheSettingIsAbsent(@TempDir Path root) throws Exception {
		corpus(root.resolve("model"), "acme.com", "Widget");
		assertEquals("model", ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", null),
				"a PDE plug-in's model/ corpus is detected with no persisted setting");
	}

	@Test
	void detectFindsTheMavenModelFolderWhenTheSettingIsAbsent(@TempDir Path root) throws Exception {
		corpus(root.resolve("src/main/resources/model"), "acme.com", "Widget");
		assertEquals("src/main/resources/model",
				ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", ""),
				"a Maven corpus root is detected with no persisted setting");
	}

	@Test
	void detectFallsBackToProbingWhenThePersistedSettingHasNoCorpus(@TempDir Path root) throws Exception {
		corpus(root.resolve("model"), "acme.com", "Widget");
		assertEquals("model", ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", "src/main/resources/model"),
				"a stale setting whose corpus is missing gives way to the probed PDE model/ folder");
	}

	@Test
	void detectScansForANonConventionalCorpusRoot(@TempDir Path root) throws Exception {
		corpus(root.resolve("schemas/ecore"), "acme.com", "Widget");
		assertEquals("schemas/ecore", ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", null),
				"a corpus under a non-conventional folder is found by scanning");
	}

	@Test
	void detectSkipsBuildOutputWhenScanning(@TempDir Path root) throws Exception {
		corpus(root.resolve("target/classes"), "acme.com", "Widget"); // a copied-to-output corpus must be ignored
		corpus(root.resolve("schemas"), "acme.com", "Widget");
		assertEquals("schemas", ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", null),
				"a corpus under target/ is skipped in favor of the real source folder");
	}

	@Test
	void detectFallsBackToTheMavenDefaultWhenNothingIsFound(@TempDir Path root) throws Exception {
		assertEquals("src/main/resources/model", ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", ""),
				"no corpus anywhere -> the Maven convention");
		assertEquals("kept/setting",
				ProjectLayout.detectModelDirectory(root, "acme.com", "Widget", "kept/setting"),
				"no corpus, but a persisted setting -> keep the setting rather than override it");
	}

	private static void pkg(Path sourceDir, String basePackage) throws Exception {
		Files.createDirectories(sourceDir.resolve(basePackage.replace('.', '/')));
	}

	@Test
	void detectOutputHonorsThePersistedSettingWhenItHoldsTheBasePackage(@TempDir Path root) throws Exception {
		pkg(root.resolve("src-gen"), "com.acme.widget");
		assertEquals("src-gen", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", "src-gen"),
				"the persisted OUTPUT_DIRECTORY is honored when its base-package folder is present");
	}

	@Test
	void detectOutputFindsThePdeSourceFolderWhenTheSettingIsAbsent(@TempDir Path root) throws Exception {
		pkg(root.resolve("src"), "com.acme.widget");
		assertEquals("src", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", null),
				"a PDE plug-in's src/ source folder is detected with no persisted setting");
	}

	@Test
	void detectOutputFollowsTheGenmodelSourceFolder(@TempDir Path root) throws Exception {
		write(root.resolve("model/my.genmodel"), genmodel("/MyModel/src-gen"));
		pkg(root.resolve("src-gen"), "com.acme.widget");
		assertEquals("src-gen", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", null),
				"the genmodel's declared source folder is preferred when it holds the base package");
	}

	@Test
	void detectOutputFollowsTheClasspathSourceFolderHoldingTheBasePackage(@TempDir Path root) throws Exception {
		write(root.resolve(".classpath"), dotClasspath(
				"  <classpathentry kind=\"src\" path=\"src\"/>",
				"  <classpathentry kind=\"src\" path=\"src-gen\"/>"));
		pkg(root.resolve("src-gen"), "com.acme.widget"); // generated code lives under src-gen, not src
		assertEquals("src-gen", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", null),
				"the .classpath source folder that already holds the base package is chosen");
	}

	@Test
	void detectOutputFallsBackToProbingWhenThePersistedSettingHasNoPackage(@TempDir Path root) throws Exception {
		pkg(root.resolve("src"), "com.acme.widget");
		assertEquals("src", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", "src/main/java"),
				"a stale setting whose base-package folder is missing gives way to the probed src/ folder");
	}

	@Test
	void detectOutputFallsBackToTheMavenDefaultWhenNothingIsFound(@TempDir Path root) throws Exception {
		assertEquals("src/main/java", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", ""),
				"no generated code anywhere -> the Maven convention");
		assertEquals("kept/src", ProjectLayout.detectOutputDirectory(root, "com.acme.widget", "kept/src"),
				"no generated code, but a persisted setting -> keep the setting rather than override it");
	}
}
