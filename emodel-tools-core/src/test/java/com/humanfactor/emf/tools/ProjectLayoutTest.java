package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
}
