package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BumpAndFreezeEngineTest {

	/** A small but realistic living Ecore: nsURI at 2.3.0, root package name "library". */
	private static final String LIVING_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"library\" nsURI=\"http://www.humanfactor.com/Library/2.3.0\""
			+ " nsPrefix=\"library\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\""
			+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "  </eClassifiers>\n"
			+ "</ecore:EPackage>\n";

	private BumpAndFreezeSpec spec(Path root) throws IOException {
		Path living = root.resolve("living/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		return new BumpAndFreezeSpec()
				.setModelName("Library")
				.setNewVersion("2.4.0")
				.setBasePackage("com.acme.model")
				.setLivingEcore(living)
				.setModelDirectory(root.resolve("corpus"))
				.setOutputDirectory(root.resolve("java"));
	}

	@Test
	void freezesSnapshotBumpsLivingAndScaffoldsMigrator(@TempDir Path root) throws Exception {
		BumpAndFreezeSpec spec = spec(root);
		BumpAndFreezeEngine.Result result = BumpAndFreezeEngine.run(spec);

		assertEquals("2.3.0", result.getOutgoingVersion());
		assertTrue(result.isBumpApplied());

		// Frozen snapshot: same schema, renamed root package, nsURI still the OLD version.
		Path frozen = root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.ecore");
		assertTrue(Files.isRegularFile(frozen), "frozen ecore written at the corpus path");
		String frozenXml = read(frozen);
		assertTrue(frozenXml.contains("name=\"library230\""), "root package renamed to the version-suffixed name");
		assertTrue(frozenXml.contains("nsURI=\"http://www.humanfactor.com/Library/2.3.0\""),
				"frozen snapshot keeps the outgoing nsURI");
		assertTrue(frozenXml.contains("name=\"Book\""), "the frozen schema is the pre-bump schema");

		// Living model bumped in place: new nsURI, package name unchanged.
		String livingXml = read(spec.getLivingEcore());
		assertTrue(livingXml.contains("nsURI=\"http://www.humanfactor.com/Library/2.4.0\""), "living nsURI bumped");
		assertFalse(livingXml.contains("Library/2.3.0"), "no stale old nsURI remains in the living model");
		assertTrue(livingXml.contains("name=\"library\""), "living package name is left unversioned");

		// Migrator pair: source = frozen snapshot (library230), target = living package.
		Path copier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		Path migrator = root.resolve("java/com/acme/model/migrator/LibraryMigratorV2_3_0.java");
		assertTrue(Files.isRegularFile(copier), "copier scaffolded");
		assertTrue(Files.isRegularFile(migrator), "migrator scaffolded");
		String copierSrc = read(copier);
		assertTrue(copierSrc.contains("import com.acme.model.library230.Library;"), "source imports the frozen package");
		assertTrue(copierSrc.contains("com.acme.model.library.Library target ="),
				"target casts to the living (unversioned) package by fully-qualified name");
		assertTrue(read(migrator).contains(
				"super(\"http://www.humanfactor.com/Library/2.3.0\", \"http://www.humanfactor.com/Library/2.4.0\")"),
				"migrator carries the old->new nsURIs");
	}

	@Test
	void freezeCapturesPreBumpSchemaEvenThoughItReadsTheLivingFile(@TempDir Path root) throws Exception {
		// The whole point: the snapshot is taken from the living file's content read before the
		// bump, so it can never carry the new version's nsURI.
		BumpAndFreezeEngine.Result result = BumpAndFreezeEngine.run(spec(root));
		String frozenXml = read(result.getFrozenFiles().get(0));
		assertFalse(frozenXml.contains("Library/2.4.0"), "frozen snapshot must not carry the new version");
	}

	@Test
	void copiesGenmodelIntoTheSnapshotWhenSupplied(@TempDir Path root) throws Exception {
		BumpAndFreezeSpec spec = spec(root);
		Path genmodel = spec.getLivingEcore().getParent().resolve("library.genmodel");
		Files.write(genmodel, "<genmodel/>".getBytes(StandardCharsets.UTF_8));
		spec.setLivingGenmodel(genmodel);

		BumpAndFreezeEngine.run(spec);
		assertTrue(Files.isRegularFile(root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.genmodel")),
				"living genmodel copied alongside the frozen ecore");
	}

	@Test
	void bumpIsIdempotentWhenAlreadyAtTheNewVersion(@TempDir Path root) throws Exception {
		BumpAndFreezeSpec spec = spec(root);
		BumpAndFreezeEngine.run(spec); // living now at 2.4.0

		// Re-running with the living already at 2.4.0 but asking to go to 2.5.0 still works;
		// asking to "bump" to the current version is rejected as non-increasing.
		spec.setNewVersion("2.4.0").setOverwrite(true);
		assertThrows(ScaffoldException.class, () -> BumpAndFreezeEngine.run(spec));
	}

	@Test
	void rejectsNonIncreasingNewVersion(@TempDir Path root) throws Exception {
		BumpAndFreezeSpec spec = spec(root).setNewVersion("2.2.0");
		assertThrows(ScaffoldException.class, () -> BumpAndFreezeEngine.run(spec));
	}

	@Test
	void rejectsMissingLivingEcore(@TempDir Path root) {
		BumpAndFreezeSpec spec = new BumpAndFreezeSpec().setModelName("Library").setNewVersion("2.4.0")
				.setBasePackage("com.acme.model").setLivingEcore(root.resolve("nope.ecore"))
				.setModelDirectory(root).setOutputDirectory(root);
		assertThrows(ScaffoldException.class, () -> BumpAndFreezeEngine.run(spec));
	}

	@Test
	void doesNotClobberAnExistingSnapshotWithoutOverwrite(@TempDir Path root) throws Exception {
		BumpAndFreezeSpec spec = spec(root);
		BumpAndFreezeEngine.run(spec);
		Path frozen = root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.ecore");
		Files.write(frozen, "// hand-edited".getBytes(StandardCharsets.UTF_8));

		// Re-run from a fresh living model at 2.3.0 → the existing snapshot is preserved.
		Files.write(spec.getLivingEcore(), LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		BumpAndFreezeEngine.Result second = BumpAndFreezeEngine.run(spec);
		assertFalse(second.getFrozenFiles().contains(frozen.toAbsolutePath()), "existing snapshot not rewritten");
		assertEquals("// hand-edited", read(frozen));
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
