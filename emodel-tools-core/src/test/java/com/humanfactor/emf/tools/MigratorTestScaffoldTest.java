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

import com.humanfactor.emf.tools.scaffold.MigratorTestScaffold;
import com.humanfactor.emf.tools.spec.MigratorSpec;

class MigratorTestScaffoldTest {

	private MigratorSpec librarySpec(String from, String to) {
		return new MigratorSpec()
				.setModelName("Library")
				.setSourceVersion(from)
				.setTargetVersion(to)
				.setBasePackage("com.humanfactor.emf.emodel.manager.test");
	}

	@Test
	void generatesARunnableMigratorTestAssertingTheVersionStep(@TempDir Path testRoot) throws Exception {
		List<Path> written = MigratorTestScaffold.generate(librarySpec("2.3.0", "2.4.0"), testRoot, false);
		assertEquals(1, written.size());

		Path test = testRoot.resolve("com/humanfactor/emf/emodel/manager/test/migrator/"
				+ "LibraryMigratorV2_3_0Test.java");
		assertTrue(Files.isRegularFile(test), "test written at the migrator's package path");

		String src = read(test);
		assertTrue(src.contains("package com.humanfactor.emf.emodel.manager.test.migrator;"), "in the migrator package");
		assertTrue(src.contains("import org.junit.Test;"), "JUnit 4 test");
		assertTrue(src.contains("public class LibraryMigratorV2_3_0Test"), "named <Migrator>Test");
		assertTrue(src.contains("new LibraryMigratorV2_3_0()"), "instantiates the migrator under test");
		assertTrue(src.contains("\"http://www.humanfactor.com/Library/2.3.0\", migrator.getSourceEModelPackageURI()"),
				"asserts the source nsURI");
		assertTrue(src.contains("\"http://www.humanfactor.com/Library/2.4.0\", migrator.getTargetEModelPackageURI()"),
				"asserts the target nsURI");
		assertTrue(src.contains("TODO data round-trip"), "points at the fuller data round-trip");
	}

	@Test
	void doesNotClobberAHandExtendedTestUnlessOverwrite(@TempDir Path testRoot) throws Exception {
		MigratorSpec spec = librarySpec("1.0.0", "1.1.0");
		MigratorTestScaffold.generate(spec, testRoot, false);

		Path test = testRoot.resolve("com/humanfactor/emf/emodel/manager/test/migrator/"
				+ "LibraryMigratorV1_0_0Test.java");
		Files.write(test, "// hand-extended".getBytes(StandardCharsets.UTF_8));

		List<Path> second = MigratorTestScaffold.generate(spec, testRoot, false);
		assertFalse(second.contains(test.toAbsolutePath()), "existing test is not rewritten without overwrite");
		assertEquals("// hand-extended", read(test));

		MigratorTestScaffold.generate(spec, testRoot, true);
		assertTrue(read(test).contains("class LibraryMigratorV1_0_0Test"), "overwrite regenerates");
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
