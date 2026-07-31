package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine;
import com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.Customization;
import com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap;

/**
 * Verifies the frozen-customization detector and the copy step over a synthetic source tree: a living
 * {@code library} root with a {@code @generated NOT} method (and a plain {@code @generated} one), and a
 * frozen {@code library230} twin regenerated as plain {@code @generated}.
 */
class FrozenCodeCustomizationEngineTest {

	private static final String BASE = "com.example";

	private Path src;

	private void write(Path root, String pkgPath, String fileName, String body) throws IOException {
		Path dir = root.resolve(pkgPath);
		Files.createDirectories(dir);
		Files.write(dir.resolve(fileName), body.getBytes(StandardCharsets.UTF_8));
	}

	/** A living BookImpl with one @generated NOT method (getTitle) and one plain @generated method (getPages). */
	private static String livingBookImpl(String pkg) {
		return "package " + pkg + ";\n\n"
				+ "public class BookImpl {\n"
				+ "\t/**\n\t * <!-- begin-user-doc --><!-- end-user-doc -->\n\t * @generated\n\t */\n"
				+ "\tpublic int getPages() {\n\t\treturn 0;\n\t}\n\n"
				+ "\t/**\n\t * <!-- begin-user-doc --><!-- end-user-doc -->\n\t * @generated NOT\n\t */\n"
				+ "\t@Override\n"
				+ "\tpublic String getTitle() {\n\t\treturn \"custom: \" + this.hashCode();\n\t}\n"
				+ "}\n";
	}

	/** The frozen twin: BookImpl regenerated as plain @generated (getTitle is NOT customized). */
	private static String frozenBookImpl(String pkg) {
		return "package " + pkg + ";\n\n"
				+ "public class BookImpl {\n"
				+ "\t/**\n\t * <!-- begin-user-doc --><!-- end-user-doc -->\n\t * @generated\n\t */\n"
				+ "\tpublic int getPages() {\n\t\treturn 0;\n\t}\n\n"
				+ "\t/**\n\t * <!-- begin-user-doc --><!-- end-user-doc -->\n\t * @generated\n\t */\n"
				+ "\tpublic String getTitle() {\n\t\treturn null;\n\t}\n"
				+ "}\n";
	}

	private void seedLivingAndFrozen(Path root) throws IOException {
		write(root, "com/example/library/impl", "BookImpl.java", livingBookImpl(BASE + ".library.impl"));
		write(root, "com/example/library230/impl", "BookImpl.java", frozenBookImpl(BASE + ".library230.impl"));
	}

	@Test
	void detectsMissingCustomizationInFrozenTwin(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		seedLivingAndFrozen(src);

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detect(src, BASE);
		assertEquals(1, gaps.size(), "one frozen root");
		FrozenGap gap = gaps.get(0);
		assertEquals("library230", gap.getFrozenRoot());
		assertEquals("library", gap.getLivingRoot());
		assertEquals(1, gap.getMissing().size(), "only the @generated NOT method is missing");
		Customization c = gap.getMissing().get(0);
		assertEquals("getTitle", c.getMemberName());
		assertEquals("BookImpl", c.getSimpleClassName());
		assertTrue(c.isMethod());
		assertEquals("impl/BookImpl.java", c.getClassRelPath());
	}

	@Test
	void noGapWhenFrozenAlreadyCarriesTheCustomization(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		write(src, "com/example/library/impl", "BookImpl.java", livingBookImpl(BASE + ".library.impl"));
		// Frozen twin already marks getTitle @generated NOT.
		write(src, "com/example/library230/impl", "BookImpl.java", livingBookImpl(BASE + ".library230.impl"));

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detect(src, BASE);
		assertTrue(gaps.isEmpty(), "the frozen twin already carries the customization");
	}

	@Test
	void noFrozenRootYieldsNoGaps(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		write(src, "com/example/library/impl", "BookImpl.java", livingBookImpl(BASE + ".library.impl"));

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detect(src, BASE);
		assertTrue(gaps.isEmpty(), "no version-stamped sibling to pair against");
	}

	@Test
	void migrateCopiesTheMissingMethodIntoTheFrozenClass(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		seedLivingAndFrozen(src);

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detect(src, BASE);
		List<Customization> unplaced = FrozenCodeCustomizationEngine.migrate(gaps.get(0));
		assertTrue(unplaced.isEmpty(), "the method was placed");

		Path frozen = src.resolve("com/example/library230/impl/BookImpl.java");
		String after = new String(Files.readAllBytes(frozen), StandardCharsets.UTF_8);
		assertTrue(after.contains("@generated NOT"), "the copied method keeps @generated NOT");
		assertTrue(after.contains("\"custom: \""), "the customized body was copied");

		// Re-detecting now finds nothing — the customization is present as @generated NOT.
		List<FrozenGap> after2 = FrozenCodeCustomizationEngine.detect(src, BASE);
		assertTrue(after2.isEmpty(), "the gap closes once migrated");
	}

	@Test
	void migrateIsIdempotent(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		seedLivingAndFrozen(src);
		FrozenGap gap = FrozenCodeCustomizationEngine.detect(src, BASE).get(0);
		FrozenCodeCustomizationEngine.migrate(gap);
		Path frozen = src.resolve("com/example/library230/impl/BookImpl.java");
		String once = new String(Files.readAllBytes(frozen), StandardCharsets.UTF_8);
		// Migrating the same (now stale) gap again must not duplicate the method.
		FrozenCodeCustomizationEngine.migrate(gap);
		String twice = new String(Files.readAllBytes(frozen), StandardCharsets.UTF_8);
		assertEquals(once, twice, "a second migrate is a no-op");
	}

	@Test
	void rewritesLivingRootReferenceToFrozenRoot() {
		String member = "\t/** @generated NOT */\n\tpublic com.example.library.Book make() {\n"
				+ "\t\treturn new com.example.library.impl.BookImpl();\n\t}\n";
		String rewritten = FrozenCodeCustomizationEngine.rewriteRootReference(member, "library", "library230");
		assertTrue(rewritten.contains("com.example.library230.Book"));
		assertTrue(rewritten.contains("com.example.library230.impl.BookImpl"));
		assertFalse(rewritten.contains("com.example.library.Book"));
	}

	@Test
	void detectsMissingCustomizationAcrossASplit(@TempDir Path tmp) throws IOException {
		// Split layout: living customizations in the living project, frozen twin extracted to the legacy project.
		Path living = tmp.resolve("living/src");
		Path legacy = tmp.resolve("legacy/src");
		write(living, "com/example/library/impl", "BookImpl.java", livingBookImpl(BASE + ".library.impl"));
		write(legacy, "com/example/library230/impl", "BookImpl.java", frozenBookImpl(BASE + ".library230.impl"));

		// Co-located detection on the legacy project alone finds nothing — the living root is not there.
		assertTrue(FrozenCodeCustomizationEngine.detect(legacy, BASE).isEmpty(), "no living root co-located in legacy");

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detectAcrossProjects(living, legacy, BASE);
		assertEquals(1, gaps.size());
		FrozenGap gap = gaps.get(0);
		assertEquals("library230", gap.getFrozenRoot());
		assertEquals("library", gap.getLivingRoot());
		assertEquals("getTitle", gap.getMissing().get(0).getMemberName());
	}

	@Test
	void migratesAcrossASplitIntoTheLegacyProject(@TempDir Path tmp) throws IOException {
		// Project roots (not source roots): detectAcrossProjects(projectRoots) resolves src/ under each.
		Path livingProject = tmp.resolve("living");
		Path legacyProject = tmp.resolve("legacy");
		write(livingProject.resolve("src"), "com/example/library/impl", "BookImpl.java",
				livingBookImpl(BASE + ".library.impl"));
		write(legacyProject.resolve("src"), "com/example/library230/impl", "BookImpl.java",
				frozenBookImpl(BASE + ".library230.impl"));

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detectAcrossProjects(livingProject, legacyProject, BASE,
				null);
		assertEquals(1, gaps.size());
		assertTrue(FrozenCodeCustomizationEngine.migrate(gaps.get(0)).isEmpty(), "the method was placed");

		Path frozen = legacyProject.resolve("src/com/example/library230/impl/BookImpl.java");
		String after = new String(Files.readAllBytes(frozen), StandardCharsets.UTF_8);
		assertTrue(after.contains("@generated NOT") && after.contains("\"custom: \""), "the customized body was copied");
		assertTrue(FrozenCodeCustomizationEngine.detectAcrossProjects(livingProject, legacyProject, BASE, null).isEmpty(),
				"the gap closes once migrated");
	}

	/** A minimal ecore declaring EClass Book with a single EOperation, plus a plain feature. */
	private static String bookEcore(String opName) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmlns:xmi=\"http://www.omg.org/XMI\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
				+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"library\""
				+ " nsURI=\"http://acme.com/library/1.0.0\" nsPrefix=\"library\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">\n"
				+ "    <eOperations name=\"" + opName + "\"/>\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\"/>\n"
				+ "  </eClassifiers>\n"
				+ "</ecore:EPackage>\n";
	}

	/** BookImpl with an @generated NOT EOperation (borrow) and an @generated NOT feature getter (getTitle). */
	private static String livingBookImplWithOperation() {
		return "package com.example.library.impl;\n\npublic class BookImpl {\n"
				+ "\t/** @generated NOT */\n\tpublic boolean borrow() {\n\t\treturn isAvailable();\n\t}\n\n"
				+ "\t/** @generated NOT */\n\tpublic String getTitle() {\n\t\treturn \"x\";\n\t}\n}\n";
	}

	@Test
	void classifiesEOperationVersusFeatureAccessor(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		write(src, "com/example/library/impl", "BookImpl.java", livingBookImplWithOperation());
		write(src, "com/example/library230/impl", "BookImpl.java",
				"package com.example.library230.impl;\npublic class BookImpl {}\n");
		Path ecore = tmp.resolve("book.ecore");
		Files.write(ecore, bookEcore("borrow").getBytes(StandardCharsets.UTF_8));

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detect(src, BASE);
		assertEquals(1, gaps.size());
		FrozenCodeCustomizationEngine.tagEOperations(gaps.get(0).getMissing(),
				FrozenCodeCustomizationEngine.eOperationKeys(ecore));

		boolean sawBorrow = false, sawTitle = false;
		for (Customization c : gaps.get(0).getMissing()) {
			if (c.getMemberName().equals("borrow")) {
				assertTrue(c.isEOperation(), "borrow is an EOperation");
				sawBorrow = true;
			}
			if (c.getMemberName().equals("getTitle")) {
				assertFalse(c.isEOperation(), "getTitle is a feature accessor, not an EOperation");
				sawTitle = true;
			}
		}
		assertTrue(sawBorrow && sawTitle);
		assertEquals("Book", FrozenCodeCustomizationEngine.eclassOf("BookImpl"));
	}

	@Test
	void movesOperationBodyIntoTheModelAndReMarksGenerated(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		write(src, "com/example/library/impl", "BookImpl.java", livingBookImplWithOperation());
		Path ecore = tmp.resolve("library.ecore");
		Files.write(ecore, bookEcore("borrow").getBytes(StandardCharsets.UTF_8));

		FrozenCodeCustomizationEngine.MoveResult result = FrozenCodeCustomizationEngine
				.moveOperationBodiesToModel(ecore, src.resolve("com/example/library"));
		assertTrue(result.getMoved().contains("BookImpl.borrow()"), "the operation body moved into the model");
		assertTrue(result.getSkipped().isEmpty(), "nothing skipped");

		String ecoreAfter = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		assertTrue(ecoreAfter.contains("http://www.eclipse.org/emf/2002/GenModel"), "the GenModel annotation was added");
		assertTrue(ecoreAfter.contains("key=\"body\""), "a body detail was written");
		assertTrue(ecoreAfter.contains("return isAvailable();"), "the operation body is in the annotation");

		String implAfter = new String(Files.readAllBytes(src.resolve("com/example/library/impl/BookImpl.java")),
				StandardCharsets.UTF_8);
		// The operation is re-marked @generated (single source of truth); the feature getter stays @generated NOT.
		assertFalse(implAfter.contains("@generated NOT */\n\tpublic boolean borrow()"),
				"the borrow doc is no longer @generated NOT");
		assertTrue(implAfter.contains("@generated */\n\tpublic boolean borrow()"),
				"the borrow doc is now plain @generated");
		assertTrue(implAfter.contains("@generated NOT */\n\tpublic String getTitle()"),
				"the feature getter stays @generated NOT");
	}

	@Test
	void moveIsANoOpForNonOperationCustomizations(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		// getTitle is a feature accessor, not in the ecore's EOperations.
		write(src, "com/example/library/impl", "BookImpl.java", livingBookImpl(BASE + ".library.impl"));
		Path ecore = tmp.resolve("library.ecore");
		Files.write(ecore, bookEcore("borrow").getBytes(StandardCharsets.UTF_8));

		FrozenCodeCustomizationEngine.MoveResult result = FrozenCodeCustomizationEngine
				.moveOperationBodiesToModel(ecore, src.resolve("com/example/library"));
		assertTrue(result.getMoved().isEmpty(), "getTitle is not an EOperation — nothing moves");
		String ecoreAfter = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		assertFalse(ecoreAfter.contains("key=\"body\""), "no body annotation written for a non-operation");
	}

	@Test
	void extractsFieldCustomization(@TempDir Path tmp) throws IOException {
		src = tmp.resolve("src");
		String living = "package com.example.library.impl;\n\npublic class LibraryImpl {\n"
				+ "\t/** @generated NOT */\n\tprotected static final int LIMIT = 42;\n"
				+ "\t/** @generated */\n\tpublic int size() { return 0; }\n}\n";
		String frozen = "package com.example.library230.impl;\n\npublic class LibraryImpl {\n"
				+ "\t/** @generated */\n\tpublic int size() { return 0; }\n}\n";
		write(src, "com/example/library/impl", "LibraryImpl.java", living);
		write(src, "com/example/library230/impl", "LibraryImpl.java", frozen);

		List<FrozenGap> gaps = FrozenCodeCustomizationEngine.detect(src, BASE);
		assertEquals(1, gaps.size());
		Customization c = gaps.get(0).getMissing().get(0);
		assertEquals("LIMIT", c.getMemberName());
		assertFalse(c.isMethod(), "a field, not a method");
	}
}
