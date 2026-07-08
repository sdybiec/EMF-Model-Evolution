package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigratorScaffoldTest {

	private MigratorSpec librarySpec(String from, String to) {
		return new MigratorSpec()
				.setModelName("Library")
				.setSourceVersion(from)
				.setTargetVersion(to)
				.setBasePackage("com.humanfactor.emf.emodel.manager.test");
	}

	@Test
	void generatesCopierAndMigratorWithConventionDefaults(@TempDir Path root) throws Exception {
		List<Path> written = MigratorScaffold.generate(librarySpec("2.3.0", "2.4.0"), root, false);
		assertEquals(2, written.size());

		Path copier = root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV2_3_0.java");
		Path migrator = root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/"
				+ "LibraryMigratorV2_3_0.java");
		assertTrue(Files.isRegularFile(copier), "copier written at conventional path");
		assertTrue(Files.isRegularFile(migrator), "migrator written at conventional path");

		String copierSrc = read(copier);
		assertTrue(copierSrc.contains("class LibraryUpgradeNameMatchingCopierV2_3_0 extends BaseLibraryVersionCopier"));
		assertTrue(copierSrc.contains("public void finalize(EObject sourceEObject, EObject copiedEObject)"));

		String migratorSrc = read(migrator);
		assertTrue(migratorSrc.contains("class LibraryMigratorV2_3_0 extends CopierMigrator"));
		assertTrue(migratorSrc.contains(
				"super(\"http://www.humanfactor.com/Library/2.3.0\", \"http://www.humanfactor.com/Library/2.4.0\")"));
		assertTrue(migratorSrc.contains("return new LibraryUpgradeNameMatchingCopierV2_3_0(targetEModel);"));
		assertTrue(migratorSrc.contains("import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;"));
	}

	@Test
	void doesNotClobberExistingFilesUnlessOverwrite(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.0.0", "1.1.0");
		MigratorScaffold.generate(spec, root, false);

		Path copier = root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_0_0.java");
		Files.write(copier, "// hand-edited".getBytes(StandardCharsets.UTF_8));

		List<Path> second = MigratorScaffold.generate(spec, root, false);
		assertFalse(second.contains(copier.toAbsolutePath()), "existing copier is not rewritten without overwrite");
		assertEquals("// hand-edited", read(copier));

		MigratorScaffold.generate(spec, root, true);
		assertTrue(read(copier).contains("class LibraryUpgradeNameMatchingCopierV1_0_0"), "overwrite regenerates");
	}

	@Test
	void rejectsNonIncreasingTargetVersion(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.1.0", "2.1.0"), root, false));
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.1.5", "2.1.0"), root, false));
	}

	@Test
	void rejectsMalformedVersion(@TempDir Path root) {
		assertThrows(ScaffoldException.class,
				() -> MigratorScaffold.generate(librarySpec("2.1", "2.2.0"), root, false));
	}

	@Test
	void honoursOverrides(@TempDir Path root) throws IOException, ScaffoldException {
		MigratorSpec spec = librarySpec("2.0.0", "2.1.0")
				.setNsUriBase("http://example.org/models")
				.setCopierPackage("org.acme.copiers")
				.setCopierBaseClass("org.acme.base.AcmeBaseCopier");
		MigratorScaffold.generate(spec, root, false);

		Path copier = root.resolve("org/acme/copiers/LibraryUpgradeNameMatchingCopierV2_0_0.java");
		assertTrue(Files.isRegularFile(copier));
		String src = read(copier);
		assertTrue(src.contains("extends AcmeBaseCopier"));
		assertTrue(src.contains("import org.acme.base.AcmeBaseCopier;"));

		Path migrator = root.resolve("com/humanfactor/emf/emodel/manager/test/migrator/LibraryMigratorV2_0_0.java");
		assertTrue(read(migrator).contains("http://example.org/models/Library/2.0.0"));
	}

	@Test
	void generatesTypeSafeCopierForGeneratedToGeneratedStep(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0")
				.setGeneratedSource(true)
				.setGeneratedTarget(true)
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model");
		MigratorScaffold.generate(spec, root, false);

		Path copier = root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_1_0.java");
		String src = read(copier);
		// Source root imported (versioned generated package), target referenced by FQN.
		assertTrue(src.contains("import com.humanfactor.emf.emodel.manager.test.model.library110.Library;"),
				"source generated package imported");
		assertTrue(src.contains("Library source = (Library) sourceEObject;"), "typed source cast");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library200.Library target = "
						+ "(com.humanfactor.emf.emodel.manager.test.model.library200.Library) copiedEObject;"),
				"typed target cast by fully-qualified name");
		assertTrue(src.contains("Type-safe copier"), "documents the type-safe rationale");
	}

	@Test
	void generatesTypeSafeCopierForDynamicToGeneratedStep(@TempDir Path root) throws Exception {
		MigratorSpec spec = librarySpec("1.0.0", "1.1.0")
				.setGeneratedTarget(true) // source stays dynamic/reflective
				.setGeneratedBasePackage("com.humanfactor.emf.emodel.manager.test.model");
		MigratorScaffold.generate(spec, root, false);

		String src = read(root.resolve("com/humanfactor/emf/emodel/manager/test/upgrade/"
				+ "LibraryUpgradeNameMatchingCopierV1_0_0.java"));
		assertFalse(src.contains("Library source ="), "no typed source cast when source is dynamic");
		assertTrue(src.contains(
				"com.humanfactor.emf.emodel.manager.test.model.library110.Library target ="),
				"typed target cast for the generated target");
	}

	@Test
	void typeSafeRequiresGeneratedBasePackage(@TempDir Path root) {
		MigratorSpec spec = librarySpec("1.1.0", "2.0.0").setGeneratedTarget(true); // no generatedBasePackage
		assertThrows(ScaffoldException.class, () -> MigratorScaffold.generate(spec, root, false));
	}

	/**
	 * The package a type-safe copier imports must equal what codegen produces: add-version
	 * names the Ecore package {@code <model><digits>} (VersionScaffold), and codegen puts it
	 * under {@code <basePackage>.<that name>}. new-migrator must derive the same. This locks
	 * the two goals' conventions together without running codegen.
	 */
	@Test
	void generatedPackageMatchesVersionScaffoldConvention() throws Exception {
		String generatedBasePackage = "com.acme.model";
		String ecorePackageName = new VersionSpec().setModelName("Library").setVersion("2.4.0").getPackageName();
		String importedPackage = new MigratorSpec().setModelName("Library").setSourceVersion("2.3.0")
				.setTargetVersion("2.4.0").setGeneratedTarget(true).setGeneratedBasePackage(generatedBasePackage)
				.getTargetGeneratedPackage();
		assertEquals(generatedBasePackage + "." + ecorePackageName, importedPackage);
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
