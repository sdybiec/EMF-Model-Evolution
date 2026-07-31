package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.scaffold.MigratorScaffold;
import com.humanfactor.emf.tools.engine.LineageStatusEngine;

class LineageStatusEngineTest {

	/** A one-class Widget Ecore at {@code version} with the given {@code EString} attributes. */
	private static String ecore(String version, String... attrs) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
				.append("<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"")
				.append(" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"")
				.append(" xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\"")
				.append(" name=\"widget\" nsURI=\"http://acme.com/Widget/").append(version).append("\" nsPrefix=\"widget\">\n")
				.append("  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\">\n");
		for (String attr : attrs) {
			sb.append("    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"").append(attr)
					.append("\" eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n");
		}
		sb.append("  </eClassifiers>\n</ecore:EPackage>\n");
		return sb.toString();
	}

	private Path writeEcore(Path root, String version, String... attrs) throws IOException {
		Path dir = root.resolve("corpus/acme.com/Widget/" + version);
		Files.createDirectories(dir);
		Path ecore = dir.resolve("widget.ecore");
		Files.write(ecore, ecore(version, attrs).getBytes(StandardCharsets.UTF_8));
		return ecore;
	}

	private void scaffoldStep(Path root, String from, String to) throws Exception {
		MigratorScaffold.generate(new MigratorSpec().setModelName("Widget").setSourceVersion(from)
				.setTargetVersion(to).setBasePackage("com.acme.model").setNsUriBase("http://acme.com"),
				root.resolve("java"), false);
	}

	@Test
	void reportsPresenceCoverageAndStubsPerStep(@TempDir Path root) throws Exception {
		Path v1 = writeEcore(root, "1.0.0", "name");
		Path v2 = writeEcore(root, "1.1.0", "name", "size");
		Path v3 = writeEcore(root, "2.0.0", "name", "size", "color");
		scaffoldStep(root, "1.0.0", "1.1.0"); // only the first step gets a migrator

		LineageStatusEngine.Report report = LineageStatusEngine.analyze("Widget",
				Arrays.asList(Version.parse("1.0.0"), Version.parse("1.1.0"), Version.parse("2.0.0")),
				Arrays.asList(v1, v2, v3), "com.acme.model", root.resolve("java"));

		List<LineageStatusEngine.StepStatus> steps = report.getSteps();
		assertEquals(2, steps.size(), "two consecutive steps for three versions");

		LineageStatusEngine.StepStatus step0 = steps.get(0);
		assertTrue(step0.isCopierExists() && step0.isMigratorExists(), "step 0 was scaffolded");
		assertTrue(step0.hasStubs(), "the freshly scaffolded copier still has TODO hooks");

		LineageStatusEngine.StepStatus step1 = steps.get(1);
		assertFalse(step1.isMigratorExists(), "step 1 has no migrator yet");
		assertTrue(step1.hasBlockingIssue(), "a missing migrator is a blocking issue");

		assertEquals(1, report.getStepsMissingMigrator());
		assertTrue(report.hasBlockingIssues());
		assertTrue(report.render().contains("MISSING"), "the dashboard flags the missing step");
		assertTrue(report.render().contains("Widget lineage"), "the dashboard names the model");
	}

	@Test
	void aFullyImplementedStepReadsAsOk(@TempDir Path root) throws Exception {
		Path v1 = writeEcore(root, "1.0.0", "name");
		Path v2 = writeEcore(root, "1.1.0", "name", "size");
		scaffoldStep(root, "1.0.0", "1.1.0");

		// Replace the stub copier with one that addresses the added `size` and carries no TODO.
		Path copier = root.resolve("java/com/acme/model/upgrade/WidgetUpgradeNameMatchingCopierV1_0_0.java");
		String done = "package com.acme.model.upgrade;\n"
				+ "class WidgetUpgradeNameMatchingCopierV1_0_0 {\n"
				+ "  // sets size on the target — the added feature is handled\n"
				+ "  void copy() { /* size */ }\n"
				+ "}\n";
		Files.write(copier, done.getBytes(StandardCharsets.UTF_8));

		LineageStatusEngine.Report report = LineageStatusEngine.analyze("Widget",
				Arrays.asList(Version.parse("1.0.0"), Version.parse("1.1.0")), Arrays.asList(v1, v2),
				"com.acme.model", root.resolve("java"));

		LineageStatusEngine.StepStatus step = report.getSteps().get(0);
		assertFalse(step.hasStubs(), "no TODO markers remain");
		assertEquals(0, step.getUnaddressed(), "the added feature is mentioned, so nothing is unaddressed");
		assertFalse(step.hasBlockingIssue());
		assertFalse(report.hasBlockingIssues());
		assertTrue(report.render().contains("OK"));
	}

	@Test
	void rejectsTooFewOrMismatchedVersions(@TempDir Path root) throws Exception {
		Path v1 = writeEcore(root, "1.0.0", "name");
		assertThrows(ScaffoldException.class, () -> LineageStatusEngine.analyze("Widget",
				Arrays.asList(Version.parse("1.0.0")), Arrays.asList(v1), "com.acme.model", root.resolve("java")));
		assertThrows(ScaffoldException.class, () -> LineageStatusEngine.analyze("Widget",
				Arrays.asList(Version.parse("1.0.0"), Version.parse("1.1.0")), Arrays.asList(v1),
				"com.acme.model", root.resolve("java")));
	}
}
