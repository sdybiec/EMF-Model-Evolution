package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;
import com.humanfactor.emf.tools.scaffold.TychoScaffold;

/**
 * A Maven/Tycho split's runtime adapter lives in a dedicated runtime MODULE (sibling of migration), mirroring
 * the native-PDE runtime bundle. These tests pin the module envelope (depends on / requires the migration
 * module, exports the facade for Tycho), the source layout, and the reactor-pom splice that joins it to the build.
 */
class RuntimeModuleScaffoldTest {

	private static EModelProjectSpec split(PackagingStyle style) {
		return new EModelProjectSpec().setGroupId("com.acme").setArtifactId("widget").setBasePackage("com.acme.widget")
				.setModelName("Widget").setNsUriBase("http://acme.com").setHost("acme.com").setModelFileBaseName("widget")
				.setSplit(true).setPackaging(style);
	}

	private static String read(Path p) throws Exception {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	@Test
	void mavenRuntimePomDependsOnTheMigrationModule() {
		String pom = ProjectScaffold.renderRuntimePom(split(PackagingStyle.MAVEN));
		assertTrue(pom.contains("<artifactId>widget-runtime</artifactId>"), pom);
		assertTrue(pom.contains("<packaging>jar</packaging>"), pom);
		assertTrue(pom.contains("<artifactId>widget-migration</artifactId>"), "depends on the migration module");
	}

	@Test
	void tychoRuntimePomIsAnEclipsePluginWithoutTheEmodelGoal() {
		String pom = TychoScaffold.runtimePom(split(PackagingStyle.TYCHO));
		assertTrue(pom.contains("<artifactId>widget-runtime</artifactId>"), pom);
		assertTrue(pom.contains("<packaging>eclipse-plugin</packaging>"), pom);
		assertFalse(pom.contains("emodel-maven-plugin"), "the runtime bundle runs no emodel goals");
	}

	@Test
	void mavenEnvelopeWritesAnImportableJarModule(@TempDir Path root) throws Exception {
		Path runtime = root.resolve("runtime");
		ProjectScaffold.writeRuntimeModuleEnvelope(split(PackagingStyle.MAVEN), runtime);
		assertTrue(Files.isRegularFile(runtime.resolve("pom.xml")), "pom");
		String dotProject = read(runtime.resolve(".project"));
		assertTrue(dotProject.contains("<name>runtime</name>"), "the .project name is the module dir");
		assertTrue(dotProject.contains("org.eclipse.m2e.core.maven2Nature"), "m2e nature so it imports without a round-trip");
		assertFalse(Files.exists(runtime.resolve("META-INF/MANIFEST.MF")), "a plain Maven jar has no OSGi manifest");
		assertTrue(Files.isDirectory(runtime.resolve("src/main/java")), "Maven-layout source folder");
	}

	@Test
	void tychoEnvelopeRequiresMigrationAndExportsTheFacade(@TempDir Path root) throws Exception {
		Path runtime = root.resolve("runtime");
		ProjectScaffold.writeRuntimeModuleEnvelope(split(PackagingStyle.TYCHO), runtime);
		String manifest = read(runtime.resolve("META-INF/MANIFEST.MF"));
		assertTrue(manifest.contains("Bundle-SymbolicName: widget-runtime"), manifest);
		assertTrue(manifest.contains("widget-migration"), "requires the migration bundle");
		assertTrue(manifest.contains("Export-Package: com.acme.widget.runtime"), "exports the facade package");
		String dotProject = read(runtime.resolve(".project"));
		assertTrue(dotProject.contains("org.eclipse.pde.PluginNature"), "PDE nature");
		assertTrue(Files.isRegularFile(runtime.resolve("build.properties")), "build.properties");
	}

	@Test
	void withModuleInsertsOnceAndIsIdempotent() {
		String reactor = "<project>\n  <modules>\n    <module>model</module>\n    <module>legacy</module>\n"
				+ "    <module>migration</module>\n  </modules>\n</project>\n";
		String once = ProjectScaffold.withModule(reactor, "runtime");
		assertTrue(once.contains("<module>runtime</module>"), "runtime module added:\n" + once);
		assertEquals(1, count(once, "<module>migration</module>"), "the migration module is preserved");
		assertEquals(1, count(once, "<module>runtime</module>"), "added exactly once");
		assertEquals(once, ProjectScaffold.withModule(once, "runtime"), "second call is a no-op");
	}

	@Test
	void withModuleLeavesAPomWithoutModulesUnchanged() {
		String pom = "<project>\n  <artifactId>leaf</artifactId>\n</project>\n";
		assertEquals(pom, ProjectScaffold.withModule(pom, "runtime"));
	}

	private static int count(String haystack, String needle) {
		int n = 0;
		for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + needle.length())) {
			n++;
		}
		return n;
	}
}
