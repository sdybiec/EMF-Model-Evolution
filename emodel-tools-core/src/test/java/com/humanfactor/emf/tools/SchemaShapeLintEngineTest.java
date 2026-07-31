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

import com.humanfactor.emf.tools.engine.SchemaShapeLintEngine.LintReport;
import com.humanfactor.emf.tools.engine.SchemaShapeLintEngine.Shape;
import com.humanfactor.emf.tools.engine.SchemaShapeLintEngine;

/**
 * {@link SchemaShapeLintEngine} flags feature-map-backed shapes and nothing else, and diff mode
 * reports only the shapes a version adds.
 */
class SchemaShapeLintEngineTest {

	private static final String HEADER = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n"
			+ "    xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
			+ "    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"library\"\n"
			+ "    nsURI=\"http://acme.com/library\" nsPrefix=\"library\">\n";
	private static final String FOOTER = "</ecore:EPackage>\n";

	private static final String STRING = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString";
	private static final String FEATURE_MAP_ENTRY = "ecore:EDataType "
			+ "http://www.eclipse.org/emf/2003/XMLType#//EFeatureMapEntry";

	/** A clean class: a plain attribute and a plain containment — no risky shapes. */
	private static final String CLEAN = "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + STRING + "\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"pages\" upperBound=\"-1\"\n"
			+ "        containment=\"true\" eType=\"#//Page\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Page\"/>\n";

	/** A feature typed as EFeatureMapEntry — the direct feature-map hazard. */
	private static final String FEATURE_MAP = "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Chapter\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"content\" upperBound=\"-1\"\n"
			+ "        eType=\"" + FEATURE_MAP_ENTRY + "\"/>\n"
			+ "  </eClassifiers>\n";

	/** A group feature (EFeatureMapEntry + ExtendedMetaData kind=group) — feature-map backed. */
	private static final String GROUP = "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Section\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"group\" upperBound=\"-1\"\n"
			+ "        eType=\"" + FEATURE_MAP_ENTRY + "\">\n"
			+ "      <eAnnotations source=\"http:///org/eclipse/emf/ecore/util/ExtendedMetaData\">\n"
			+ "        <details key=\"kind\" value=\"group\"/>\n"
			+ "        <details key=\"name\" value=\"group:0\"/>\n"
			+ "      </eAnnotations>\n"
			+ "    </eStructuralFeatures>\n"
			+ "  </eClassifiers>\n";

	/** A mixed-content class (ExtendedMetaData kind=mixed on the class). */
	private static final String MIXED = "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Article\">\n"
			+ "    <eAnnotations source=\"http:///org/eclipse/emf/ecore/util/ExtendedMetaData\">\n"
			+ "      <details key=\"name\" value=\"\"/>\n"
			+ "      <details key=\"kind\" value=\"mixed\"/>\n"
			+ "    </eAnnotations>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"headline\" eType=\"" + STRING + "\"/>\n"
			+ "  </eClassifiers>\n";

	private static Path write(Path dir, String name, String body) throws IOException {
		Path file = dir.resolve(name);
		Files.write(file, (HEADER + body + FOOTER).getBytes(StandardCharsets.UTF_8));
		return file;
	}

	@Test
	void cleanSchemaHasNoFindings(@TempDir Path dir) throws Exception {
		LintReport report = SchemaShapeLintEngine.lint(write(dir, "clean.ecore", CLEAN));
		assertTrue(report.isEmpty(), "a plain attribute + unbounded containment is not flagged");
		assertTrue(report.render().contains("no performance-risky shapes"));
	}

	@Test
	void flagsFeatureMapTypedFeature(@TempDir Path dir) throws Exception {
		LintReport report = SchemaShapeLintEngine.lint(write(dir, "fm.ecore", CLEAN + FEATURE_MAP));
		assertEquals(1, report.getFindings().size());
		assertEquals(Shape.FEATURE_MAP, report.getFindings().get(0).getShape());
		assertEquals("Chapter.content", report.getFindings().get(0).location());
	}

	@Test
	void flagsGroupFeatureOnce(@TempDir Path dir) throws Exception {
		// The group feature is both EFeatureMapEntry-typed and kind=group; report it once, as a feature map.
		LintReport report = SchemaShapeLintEngine.lint(write(dir, "group.ecore", GROUP));
		assertEquals(1, report.getFindings().size());
		assertEquals(Shape.FEATURE_MAP, report.getFindings().get(0).getShape());
		assertEquals("Section.group", report.getFindings().get(0).location());
	}

	@Test
	void flagsMixedContentClass(@TempDir Path dir) throws Exception {
		LintReport report = SchemaShapeLintEngine.lint(write(dir, "mixed.ecore", CLEAN + MIXED));
		assertEquals(1, report.getFindings().size());
		assertEquals(Shape.MIXED_CONTENT, report.getFindings().get(0).getShape());
		assertEquals("Article", report.getFindings().get(0).location());
	}

	@Test
	void diffModeReportsOnlyNewShapes(@TempDir Path dir) throws Exception {
		Path baseline = write(dir, "v1.ecore", CLEAN + FEATURE_MAP);
		Path target = write(dir, "v2.ecore", CLEAN + FEATURE_MAP + GROUP);
		LintReport report = SchemaShapeLintEngine.lintNew(baseline, target);
		assertEquals(1, report.getFindings().size(), "only the newly-added group feature is reported");
		assertEquals(Shape.FEATURE_MAP, report.getFindings().get(0).getShape());
		assertEquals("Section.group", report.getFindings().get(0).location());
		assertTrue(report.render().contains("new vs v1.ecore"));
	}

	@Test
	void diffModeIsEmptyWhenNoNewShapes(@TempDir Path dir) throws Exception {
		Path baseline = write(dir, "a.ecore", CLEAN + FEATURE_MAP);
		Path target = write(dir, "b.ecore", CLEAN + FEATURE_MAP);
		assertFalse(SchemaShapeLintEngine.lintNew(baseline, target).getFindings().size() > 0,
				"a version that adds no risky shape yields no findings");
	}
}
