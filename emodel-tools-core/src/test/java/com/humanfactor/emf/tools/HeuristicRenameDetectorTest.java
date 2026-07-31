package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.detect.HeuristicRenameDetector;
import com.humanfactor.emf.tools.detect.RenameDetector;
import com.humanfactor.emf.tools.spec.MigratorSpec;

class HeuristicRenameDetectorTest {

	private static final String E = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString";

	@Test
	void detectsClassAndFeatureRenames(@TempDir Path root) throws Exception {
		// Author -> Writer (identical feature set = class rename); Book.isbn -> sku (same signature).
		Path source = ecore(root, "source.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Author\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Path target = ecore(root, "target.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Writer\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"sku\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");

		DetectedRenames renames = new HeuristicRenameDetector().detect(source, target);

		assertEquals(1, renames.getClassRenames().size());
		assertEquals("Author", renames.getClassRenames().get(0).getOldName());
		assertEquals("Writer", renames.getClassRenames().get(0).getNewName());

		assertEquals(1, renames.getFeatureRenames().size());
		assertEquals("Book", renames.getFeatureRenames().get(0).getEClassName());
		assertEquals("isbn", renames.getFeatureRenames().get(0).getOldName());
		assertEquals("sku", renames.getFeatureRenames().get(0).getNewName());
	}

	@Test
	void appliesDetectedRenamesToASpec(@TempDir Path root) throws Exception {
		Path source = ecore(root, "s.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Path target = ecore(root, "t.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"sku\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");

		MigratorSpec spec = new MigratorSpec().setModelName("Library").setSourceVersion("1.0.0")
				.setTargetVersion("1.1.0").setBasePackage("com.acme");
		new HeuristicRenameDetector().detect(source, target).applyTo(spec);

		assertTrue(spec.hasRenames());
		assertEquals(1, spec.getFeatureRenames().size());
		assertEquals("isbn", spec.getFeatureRenames().get(0).getOldName());
		assertEquals("sku", spec.getFeatureRenames().get(0).getNewName());
	}

	@Test
	void isDiscoverableByName() throws Exception {
		RenameDetector detector = RenameDetector.forName("heuristic");
		assertSame(HeuristicRenameDetector.class, detector.getClass());
		// Default (null/blank) resolves to heuristic too.
		assertEquals("heuristic", RenameDetector.forName(null).name());
	}

	private static Path ecore(Path dir, String name, String classifiers) throws IOException {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
				+ "<ecore:EPackage xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
				+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"m\" nsURI=\"urn:" + name
				+ "\" nsPrefix=\"m\">" + classifiers + "</ecore:EPackage>";
		Path file = dir.resolve(name);
		Files.write(file, xml.getBytes(StandardCharsets.UTF_8));
		return file;
	}
}
