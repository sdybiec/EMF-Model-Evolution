package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.engine.MigrationTestGenerator;

class MigrationTestGeneratorTest {

	private static final String D = "http://www.eclipse.org/emf/2002/Ecore#//";

	private static String ecore(String feature) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmlns:xmi=\"http://www.omg.org/XMI\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
				+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\""
				+ " nsURI=\"http://acme.com/Widget/V\" nsPrefix=\"widget\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\">\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"" + feature + "\" eType=\"ecore:EDataType "
				+ D + "EString\"/>\n"
				+ "  </eClassifiers>\n"
				+ "</ecore:EPackage>\n";
	}

	private static Path write(Path dir, String name, String content) throws IOException {
		Path file = dir.resolve(name);
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private MigrationTestGenerator.Spec spec(Path source, Path target, Path testJava, Path testRes, boolean profiles)
			throws Exception {
		return new MigrationTestGenerator.Spec().setModelName("Widget").setSourceVersion(Version.parse("1.0.0"))
				.setTargetVersion(Version.parse("2.0.0")).setBasePackage("com.acme.model").setSourceEcore(source)
				.setTargetEcore(target).setTestOutputDir(testJava).setTestResourceDir(testRes)
				.setFileExtension("widget").setWithProfiles(profiles).setOverwrite(false);
	}

	@Test
	void generatesFunctionalTestAndFixture(@TempDir Path dir) throws Exception {
		Path source = write(dir, "src.ecore", ecore("label"));
		Path target = write(dir, "tgt.ecore", ecore("label")); // no change -> empty delta, still valid
		Path testJava = dir.resolve("java");
		Path testRes = dir.resolve("res");

		List<Path> written = MigrationTestGenerator.generate(spec(source, target, testJava, testRes, false));

		Path functional = testJava.resolve("com/acme/model/upgrade/WidgetMigrationV1_0_0ToV2_0_0Test.java");
		Path fixture = testRes.resolve("fixtures/widget-1.0.0.widget");
		assertTrue(Files.isRegularFile(functional), "functional test written");
		assertTrue(Files.isRegularFile(fixture), "source fixture written");
		assertTrue(written.contains(functional) && written.contains(fixture), "both returned as written");
		assertTrue(new String(Files.readAllBytes(functional), StandardCharsets.UTF_8).contains("WidgetUpgrade"),
				"the test drives the facade");
	}

	@Test
	void withProfilesAlsoGeneratesPerformanceAndMemoryTests(@TempDir Path dir) throws Exception {
		Path source = write(dir, "src.ecore", ecore("label"));
		Path testJava = dir.resolve("java");
		Path testRes = dir.resolve("res");

		MigrationTestGenerator.generate(spec(source, null, testJava, testRes, true));

		assertTrue(Files.isRegularFile(testJava.resolve("com/acme/model/upgrade/WidgetMigrationPerformanceTest.java")),
				"performance test written");
		assertTrue(Files.isRegularFile(testJava.resolve("com/acme/model/upgrade/WidgetMigrationMemoryTest.java")),
				"memory test written");
		assertTrue(Files.isRegularFile(testRes.resolve("fixtures/widget-1.0.0-20.widget")), "small sized fixture");
		assertTrue(Files.isRegularFile(testRes.resolve("fixtures/widget-1.0.0-200.widget")), "large sized fixture");
	}

	@Test
	void functionalTestPathFollowsTheConvention() throws Exception {
		Path path = MigrationTestGenerator.functionalTestPath(Path.of("src/test/java"), "com.acme.model", "Widget",
				Version.parse("1.0.0"), Version.parse("2.0.0"));
		assertTrue(path.toString().replace('\\', '/')
				.endsWith("src/test/java/com/acme/model/upgrade/WidgetMigrationV1_0_0ToV2_0_0Test.java"));
	}
}
