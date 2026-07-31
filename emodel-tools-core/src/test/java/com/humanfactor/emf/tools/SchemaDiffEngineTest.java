package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.detect.SchemaDelta.Change;
import com.humanfactor.emf.tools.detect.SchemaDelta.ChangeKind;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.engine.SchemaDiffEngine;

class SchemaDiffEngineTest {

	private static String ecore(String name, String version, String body) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
				+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
				+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
				+ " name=\"" + name + "\" nsURI=\"http://x/Library/" + version + "\" nsPrefix=\"" + name + "\">\n"
				+ body + "</ecore:EPackage>\n";
	}

	private static final String E = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString";
	private static final String I = "ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt";

	private Path write(Path dir, String file, String content) throws IOException {
		Path p = dir.resolve(file);
		Files.createDirectories(dir);
		Files.write(p, content.getBytes(StandardCharsets.UTF_8));
		return p;
	}

	private SchemaDelta diff(Path root, String sourceBody, String targetBody) throws Exception {
		Path s = write(root, "s.ecore", ecore("library230", "2.3.0", sourceBody));
		Path t = write(root, "t.ecore", ecore("library240", "2.4.0", targetBody));
		return SchemaDiffEngine.diff(s, t);
	}

	@Test
	void detectsAttributeTypeChange(@TempDir Path root) throws Exception {
		SchemaDelta delta = diff(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + I + "\"/>"
						+ "</eClassifiers>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Change change = single(delta, ChangeKind.FEATURE_TYPE_CHANGED);
		assertEquals("Book", change.getClassifier());
		assertEquals("pages", change.getMember());
		assertEquals("EInt -> EString", change.getDetail());
		assertEquals(EnumSet.of(MigrationScenario.ATTRIBUTE_TRANSFORM), scenarios(delta));
	}

	@Test
	void detectsContainmentMergeAsRestructure(@TempDir Path root) throws Exception {
		// Two containments removed + one added on the same class == a merge/split.
		SchemaDelta delta = diff(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"borrowedBooks\" upperBound=\"-1\""
						+ " eType=\"#//Book\" containment=\"true\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"returnedBooks\" upperBound=\"-1\""
						+ " eType=\"#//Book\" containment=\"true\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"books\" upperBound=\"-1\""
						+ " eType=\"#//Book\" containment=\"true\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>");
		assertTrue(scenarios(delta).contains(MigrationScenario.CONTAINMENT_RESTRUCTURE),
				"gaining and losing a containment on one class is a containment-restructure");
		assertEquals(2, count(delta, ChangeKind.FEATURE_REMOVED));
		assertEquals(1, count(delta, ChangeKind.FEATURE_ADDED));
	}

	@Test
	void detectsAddedAndRemovedClassesAndFeatures(@TempDir Path root) throws Exception {
		SchemaDelta delta = diff(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Gone\"/>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"sku\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Patron\"/>");
		assertEquals(1, count(delta, ChangeKind.CLASS_REMOVED));
		assertEquals(1, count(delta, ChangeKind.CLASS_ADDED));
		assertEquals(1, count(delta, ChangeKind.FEATURE_REMOVED)); // sku
		assertEquals(1, count(delta, ChangeKind.FEATURE_ADDED));   // isbn
		// A new class / new feature usually needs populating.
		assertTrue(scenarios(delta).contains(MigrationScenario.POST_COPY_FIXUP));
	}

	@Test
	void detectsEnumLiteralChanges(@TempDir Path root) throws Exception {
		SchemaDelta delta = diff(root,
				"<eClassifiers xsi:type=\"ecore:EEnum\" name=\"Category\">"
						+ "<eLiterals name=\"Mystery\"/><eLiterals name=\"Pulp\"/></eClassifiers>",
				"<eClassifiers xsi:type=\"ecore:EEnum\" name=\"Category\">"
						+ "<eLiterals name=\"Mystery\"/><eLiterals name=\"SciFi\"/></eClassifiers>");
		assertEquals(1, count(delta, ChangeKind.ENUM_LITERAL_ADDED));   // SciFi
		assertEquals(1, count(delta, ChangeKind.ENUM_LITERAL_REMOVED)); // Pulp
		// A removed literal that instances use needs remapping.
		assertTrue(scenarios(delta).contains(MigrationScenario.ENUM_LITERAL_REMAP));
	}

	@Test
	void detectsMultiplicityChange(@TempDir Path root) throws Exception {
		SchemaDelta delta = diff(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"tag\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"tag\" upperBound=\"-1\""
						+ " eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Change change = single(delta, ChangeKind.FEATURE_MULTIPLICITY_CHANGED);
		assertEquals("[0..1] -> [0..*]", change.getDetail());
		// An attribute single<->many change suggests the multiplicity-change scenario.
		assertEquals(MigrationScenario.MULTIPLICITY_CHANGE, change.getScenario());
		assertTrue(scenarios(delta).contains(MigrationScenario.MULTIPLICITY_CHANGE));
	}

	@Test
	void identicalSchemasProduceAnEmptyDelta(@TempDir Path root) throws Exception {
		String body = "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
				+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" eType=\"" + E + "\"/>"
				+ "</eClassifiers>";
		SchemaDelta delta = diff(root, body, body);
		assertTrue(delta.isEmpty());
		assertTrue(delta.render().contains("no structural changes"));
	}

	private SchemaDelta diffRenames(Path root, String sourceBody, String targetBody) throws Exception {
		Path s = write(root, "s.ecore", ecore("library230", "2.3.0", sourceBody));
		Path t = write(root, "t.ecore", ecore("library240", "2.4.0", targetBody));
		return SchemaDiffEngine.diff(s, t, true);
	}

	@Test
	void detectsFeatureRenameWithinAClass(@TempDir Path root) throws Exception {
		SchemaDelta delta = diffRenames(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"sku\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"isbn\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Change rename = single(delta, ChangeKind.FEATURE_RENAMED);
		assertEquals("Book", rename.getClassifier());
		assertEquals("isbn", rename.getMember());
		assertEquals("renamed from sku", rename.getDetail());
		assertEquals(0, count(delta, ChangeKind.FEATURE_ADDED));
		assertEquals(0, count(delta, ChangeKind.FEATURE_REMOVED));
	}

	@Test
	void doesNotMistakeAContainmentMergeForARename(@TempDir Path root) throws Exception {
		// Two removed + one added of the same signature is a merge, not a 1:1 rename.
		SchemaDelta delta = diffRenames(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"borrowedBooks\" upperBound=\"-1\""
						+ " eType=\"#//Book\" containment=\"true\"/>"
						+ "<eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"returnedBooks\" upperBound=\"-1\""
						+ " eType=\"#//Book\" containment=\"true\"/></eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"books\" upperBound=\"-1\""
						+ " eType=\"#//Book\" containment=\"true\"/></eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>");
		assertEquals(0, count(delta, ChangeKind.FEATURE_RENAMED), "ambiguous merge is not a rename");
		assertEquals(2, count(delta, ChangeKind.FEATURE_REMOVED));
		assertEquals(1, count(delta, ChangeKind.FEATURE_ADDED));
	}

	@Test
	void detectsFeatureMoveBetweenClasses(@TempDir Path root) throws Exception {
		SchemaDelta delta = diffRenames(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Writer\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"email\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Person\"/>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Writer\"/>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Person\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"email\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Change move = single(delta, ChangeKind.FEATURE_MOVED);
		assertEquals("Person", move.getClassifier());
		assertEquals("email", move.getMember());
		assertEquals("moved from Writer", move.getDetail());
		// A detected move suggests the feature-move scenario.
		assertEquals(MigrationScenario.FEATURE_MOVE, move.getScenario());
		assertTrue(scenarios(delta).contains(MigrationScenario.FEATURE_MOVE));
	}

	@Test
	void detectsClassRenameByIdenticalFeatureSet(@TempDir Path root) throws Exception {
		SchemaDelta delta = diffRenames(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Author\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Writer\">"
						+ "<eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" eType=\"" + E + "\"/>"
						+ "</eClassifiers>");
		Change rename = single(delta, ChangeKind.CLASS_RENAMED);
		assertEquals("Writer", rename.getClassifier());
		assertEquals("renamed from Author", rename.getDetail());
		assertEquals(0, count(delta, ChangeKind.CLASS_ADDED));
		assertEquals(0, count(delta, ChangeKind.CLASS_REMOVED));
	}

	@Test
	void supertypeChangeSuggestsSuperclassExtraction(@TempDir Path root) throws Exception {
		SchemaDelta delta = diff(root,
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>",
				"<eClassifiers xsi:type=\"ecore:EClass\" name=\"Publication\"/>"
						+ "<eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\" eSuperTypes=\"#//Publication\"/>");
		Change change = single(delta, ChangeKind.SUPERTYPE_CHANGED);
		assertEquals("Book", change.getClassifier());
		assertEquals(MigrationScenario.SUPERCLASS_EXTRACTION, change.getScenario());
		assertTrue(scenarios(delta).contains(MigrationScenario.SUPERCLASS_EXTRACTION));
	}

	@Test
	void rejectsMissingEcore(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> SchemaDiffEngine.diff(root.resolve("nope.ecore"), root.resolve("nope2.ecore")));
	}

	private static Change single(SchemaDelta delta, ChangeKind kind) {
		Change found = null;
		for (Change change : delta.getChanges()) {
			if (change.getKind() == kind) {
				assertFalse(found != null, "expected exactly one " + kind);
				found = change;
			}
		}
		assertTrue(found != null, "expected a " + kind + " change");
		return found;
	}

	private static int count(SchemaDelta delta, ChangeKind kind) {
		int n = 0;
		for (Change change : delta.getChanges()) {
			if (change.getKind() == kind) {
				n++;
			}
		}
		return n;
	}

	private static Set<MigrationScenario> scenarios(SchemaDelta delta) {
		return delta.getSuggestedScenarios().isEmpty() ? EnumSet.noneOf(MigrationScenario.class)
				: EnumSet.copyOf(delta.getSuggestedScenarios());
	}
}
