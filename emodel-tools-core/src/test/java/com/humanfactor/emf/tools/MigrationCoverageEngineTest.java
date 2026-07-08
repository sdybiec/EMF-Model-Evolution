package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.MigrationCoverageEngine.CoverageReport;
import com.humanfactor.emf.tools.SchemaDelta.Change;
import com.humanfactor.emf.tools.SchemaDelta.ChangeKind;

class MigrationCoverageEngineTest {

	private static String ecore(String version, String body) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
				+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
				+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
				+ " name=\"m\" nsURI=\"http://x/M/" + version + "\" nsPrefix=\"m\">\n" + body + "</ecore:EPackage>\n";
	}

	private static final String E = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString";
	private static final String I = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt";

	/** Book with a retyped 'pages' (needs handling) and an added 'isbn' (needs handling). */
	private SchemaDelta bookDelta(Path root) throws Exception {
		Path s = root.resolve("s.ecore");
		Path t = root.resolve("t.ecore");
		Files.write(s, ecore("1.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + I + "\"/>"
				+ "</eClassifiers>").getBytes(StandardCharsets.UTF_8));
		Files.write(t, ecore("2.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + E + "\"/>"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>").getBytes(StandardCharsets.UTF_8));
		return SchemaDiffEngine.diff(s, t, true);
	}

	@Test
	void flagsChangesTheCopierDoesNotMention(@TempDir Path root) throws Exception {
		SchemaDelta delta = bookDelta(root);
		// A copier that handles 'pages' but forgets 'isbn'.
		String copier = "class C { void copyAttribute(EAttribute a, EObject s, EObject t) {"
				+ " if (a.getName().equals(\"pages\")) { t.eSet(target, String.valueOf(s.eGet(a))); } } }";
		CoverageReport report = MigrationCoverageEngine.check(delta, copier);

		assertTrue(report.hasGaps());
		assertEquals(1, report.getUnaddressed().size());
		Change gap = report.getUnaddressed().get(0);
		assertEquals(ChangeKind.FEATURE_ADDED, gap.getKind());
		assertEquals("isbn", gap.getMember());
		assertTrue(report.render().contains("isbn"));
	}

	@Test
	void passesWhenEveryNeededChangeIsMentioned(@TempDir Path root) throws Exception {
		SchemaDelta delta = bookDelta(root);
		String copier = "handles pages and isbn both";
		CoverageReport report = MigrationCoverageEngine.check(delta, copier);
		assertFalse(report.hasGaps());
		assertEquals(2, report.getAddressed().size());
		assertTrue(report.render().contains("OK -"));
	}

	@Test
	void ignoresChangesNameMatchingHandlesAutomatically(@TempDir Path root) throws Exception {
		// A pure feature removal needs no copier code — an empty copier still "covers" it.
		Path s = root.resolve("s.ecore");
		Path t = root.resolve("t.ecore");
		Files.write(s, ecore("1.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"legacy\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>").getBytes(StandardCharsets.UTF_8));
		Files.write(t, ecore("2.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>")
				.getBytes(StandardCharsets.UTF_8));
		SchemaDelta delta = SchemaDiffEngine.diff(s, t, true);
		CoverageReport report = MigrationCoverageEngine.check(delta, "class C {}");
		assertFalse(report.hasGaps(), "a removed feature does not need copier code");
	}

	@Test
	void renameCoveredByReferencingEitherName(@TempDir Path root) throws Exception {
		Path s = root.resolve("s.ecore");
		Path t = root.resolve("t.ecore");
		Files.write(s, ecore("1.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"sku\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>").getBytes(StandardCharsets.UTF_8));
		Files.write(t, ecore("2.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>").getBytes(StandardCharsets.UTF_8));
		SchemaDelta delta = SchemaDiffEngine.diff(s, t, true); // -> FEATURE_RENAMED sku->isbn

		// A mapToDifferentFeature that switches on the OLD name still counts as addressed.
		CoverageReport report = MigrationCoverageEngine.check(delta,
				"if (feature.getName().equals(\"sku\")) return target.getEStructuralFeature(\"isbn\");");
		assertFalse(report.hasGaps());
	}

	/** The real corpus V2_3_0 copier must cover the real 2.3.0 -> 2.4.0 delta. */
	@Test
	void realCorpusCopierCoversItsStep() throws Exception {
		Path source = Path.of("../test.model.library/src/main/resources/model/library.ecore");
		Path target = Path.of(
				"../test.model/src/main/resources/model/www.humanfactor.com/Library/2.4.0/library.ecore");
		Path copier = Path.of("../test/src/test/java/com/humanfactor/emf/emodel/manager/test/"
				+ "upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		org.junit.jupiter.api.Assumptions.assumeTrue(Files.isRegularFile(source) && Files.isRegularFile(target)
				&& Files.isRegularFile(copier), "corpus files present (skipped if run outside the reactor)");

		SchemaDelta delta = SchemaDiffEngine.diff(source, target, true);
		CoverageReport report = MigrationCoverageEngine.check(delta,
				new String(Files.readAllBytes(copier), StandardCharsets.UTF_8));
		assertFalse(report.hasGaps(), "V2_3_0 should address every change of its step:\n" + report.render());
	}
}
