package com.humanfactor.emf.tools.compare;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.detect.RenameDetector;

/**
 * The EMF Compare proximity detector over two real {@code .ecore} files. It reliably pairs a feature
 * renamed within a class that still matches (the case the exact-signature heuristic misses when the
 * feature was also retyped), which is the reason to reach for EMF Compare.
 */
class CompareRenameDetectorTest {

	private static final String E = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString";
	private static final String I = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt";

	@Test
	void detectsAFeatureRenameByProximity(@TempDir Path root) throws Exception {
		// Book matches by name; within it, isbn -> isbnNumber is the leftover pairing (title/pages same).
		Path source = ecore(root, "source.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Path target = ecore(root, "target.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbnNumber\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");

		DetectedRenames renames = new CompareRenameDetector().detect(source, target);

		assertEquals(1, renames.getFeatureRenames().size(), "one feature rename detected");
		DetectedRenames.FeatureRename rename = renames.getFeatureRenames().get(0);
		assertEquals("Book", rename.getEClassName());
		assertEquals("isbn", rename.getOldName());
		assertEquals("isbnNumber", rename.getNewName());
	}

	@Test
	void detectsARenamedAndRetypedFeatureTheHeuristicMisses(@TempDir Path root) throws Exception {
		// pages: EInt -> pageCount: EString — name AND type changed, so the exact-signature heuristic
		// cannot pair it; proximity (shared class + position) still does.
		Path source = ecore(root, "s.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + I + "\"/>"
						+ "</eClassifiers>");
		Path target = ecore(root, "t.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pageCount\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");

		DetectedRenames renames = new CompareRenameDetector().detect(source, target);
		assertTrue(renames.getFeatureRenames().stream()
				.anyMatch(r -> "pages".equals(r.getOldName()) && "pageCount".equals(r.getNewName())),
				"proximity pairs a renamed-and-retyped feature the heuristic cannot");
	}

	@Test
	void isDiscoverableByName() throws Exception {
		RenameDetector detector = RenameDetector.forName("compare");
		assertNotNull(detector);
		assertEquals(CompareRenameDetector.class, detector.getClass());
	}

	/**
	 * The {@code all} merge is genuinely more thorough than either alone: it picks up the class
	 * rename by identical feature set (the heuristic's strength — compare's proximity misses it here)
	 * <em>and</em> the renamed-and-retyped feature (compare's strength — the exact heuristic misses).
	 */
	@Test
	void mergeUnionsWhatEachDetectorAloneMisses(@TempDir Path root) throws Exception {
		// Patron -> Member: identical feature set {name} — heuristic catches, compare's proximity may not.
		// Book.pages(EInt) -> pageCount(EString): renamed+retyped — compare catches, heuristic cannot.
		Path source = ecore(root, "s.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Patron\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + I + "\"/>"
						+ "</eClassifiers>");
		Path target = ecore(root, "t.ecore",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Member\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pageCount\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");

		DetectedRenames merged = RenameDetector.forName("all").detect(source, target);

		assertTrue(merged.getClassRenames().stream()
				.anyMatch(r -> "Patron".equals(r.getOldName()) && "Member".equals(r.getNewName())),
				"merge includes the heuristic's identical-feature-set class rename");
		assertTrue(merged.getFeatureRenames().stream()
				.anyMatch(r -> "pages".equals(r.getOldName()) && "pageCount".equals(r.getNewName())),
				"merge includes compare's renamed-and-retyped feature");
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
