package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.engine.LineageDocEngine;

class LineageDocEngineTest {

	private static final String E = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString";
	private static final String I = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt";

	private static String ecore(String version, String body) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
				+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
				+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
				+ " name=\"lib\" nsURI=\"http://x/Library/" + version + "\" nsPrefix=\"lib\">\n" + body
				+ "</ecore:EPackage>\n";
	}

	private Path write(Path dir, String version, String body) throws IOException {
		Path p = dir.resolve(version + ".ecore");
		Files.write(p, ecore(version, body).getBytes(StandardCharsets.UTF_8));
		return p;
	}

	@Test
	void generatesMermaidAndAStepTable(@TempDir Path root) throws Exception {
		Path v1 = write(root, "1.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + I + "\"/>"
				+ "</eClassifiers>");
		Path v2 = write(root, "2.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>");
		Path v3 = write(root, "3.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + E + "\"/>"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>");

		String doc = LineageDocEngine.generate("Library", Arrays.asList(v1, v2, v3));

		assertTrue(doc.contains("```mermaid"), "has a mermaid block");
		assertTrue(doc.contains("V1_0_0[\"1.0.0\"] -->|attribute-transform| V2_0_0[\"2.0.0\"]"),
				"1.0.0->2.0.0 edge labelled by its scenario");
		assertTrue(doc.contains("V2_0_0[\"2.0.0\"] -->|post-copy-fixup| V3_0_0[\"3.0.0\"]"),
				"2.0.0->3.0.0 edge (added feature)");
		assertTrue(doc.contains("| 1.0.0 → 2.0.0 |"), "step table row");
		assertTrue(doc.contains("Book.pages EInt -> EString"), "delta summarised in the table");
		assertTrue(doc.contains("+Book.isbn"), "added feature summarised");
		assertTrue(doc.contains("`attribute-transform`"), "scenario column populated");
	}

	@Test
	void marksAPassthroughStep(@TempDir Path root) throws Exception {
		String body = "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>";
		Path v1 = write(root, "1.0.0", body);
		Path v2 = write(root, "1.1.0", body);
		String doc = LineageDocEngine.generate("Library", Arrays.asList(v1, v2));
		assertTrue(doc.contains("-->|passthrough|"), "unchanged step labelled passthrough");
		assertTrue(doc.contains("_(no structural change)_"));
	}

	@Test
	void requiresAtLeastTwoVersions(@TempDir Path root) throws Exception {
		Path v1 = write(root, "1.0.0", "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>");
		assertThrows(ScaffoldException.class,
				() -> LineageDocEngine.generate("Library", Collections.singletonList(v1)));
	}
}
