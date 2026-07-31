package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.engine.EvolutionWiringEngine;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;

class FreezeAndBumpEngineTest {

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
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"patrons\" upperBound=\"-1\""
			+ " eType=\"ecore:EClass person.ecore#//Person\" containment=\"true\"/>\n"
			+ "  </eClassifiers>\n"
			+ "</ecore:EPackage>\n";

	private FreezeAndBumpSpec spec(Path root) throws IOException {
		Path living = root.resolve("living/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		return new FreezeAndBumpSpec()
				.setModelName("Library")
				.setNewVersion("2.4.0")
				.setBasePackage("com.acme.model")
				.setLivingEcore(living)
				.setModelDirectory(root.resolve("corpus"))
				.setOutputDirectory(root.resolve("java"));
	}

	/** A version-free (Strategy-A) living Ecore — its nsURI has no {@code major.minor.patch} segment. */
	private static final String VERSION_FREE_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"java\" nsURI=\"http://www.eclipse.org/emf/2002/Java\" nsPrefix=\"java\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"JClass\"/>\n"
			+ "</ecore:EPackage>\n";

	@Test
	void rejectsAVersionFreeBaselineWithActionableGuidance(@TempDir Path root) throws Exception {
		// The EMF Java example: nsURI http://www.eclipse.org/emf/2002/Java has no version segment. Freeze-and-bump
		// must not choke on parsing 'Java' as a version — it must explain the version-free Strategy-A baseline.
		Path living = root.resolve("living/java.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, VERSION_FREE_ECORE.getBytes(StandardCharsets.UTF_8));
		FreezeAndBumpSpec spec = new FreezeAndBumpSpec().setModelName("Java").setNewVersion("2.0.0")
				.setBasePackage("org.eclipse.emf.java").setLivingEcore(living)
				.setModelDirectory(root.resolve("corpus")).setOutputDirectory(root.resolve("java"));

		com.humanfactor.emf.tools.ScaffoldException e = assertThrows(com.humanfactor.emf.tools.ScaffoldException.class,
				() -> FreezeAndBumpEngine.run(spec));
		assertFalse(e.getMessage().contains("malformed version"), "not the cryptic parse error: " + e.getMessage());
		assertTrue(e.getMessage().contains("no version segment") && e.getMessage().contains("Strategy B"),
				"explains the version-free baseline and the re-version remedy: " + e.getMessage());
	}

	@Test
	void optionallyWiresThePluginXml(@TempDir Path root) throws Exception {
		Path pluginXml = root.resolve("plugin.xml");
		FreezeAndBumpSpec spec = spec(root).setPluginXml(pluginXml);

		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

		assertTrue(Files.isRegularFile(pluginXml), "plugin.xml was created");
		assertTrue(result.getPluginXmlWiring() != null && result.getPluginXmlWiring().isChanged(), "wiring reported");
		String out = read(pluginXml);
		// The 2.3.0 -> 2.4.0 migrator is registered and the terminal uri seeded to the new version.
		assertTrue(out.contains("source-package-uri=\"http://www.humanfactor.com/Library/2.3.0\""), "migrator registered");
		assertTrue(out.contains("target-package-uri=\"http://www.humanfactor.com/Library/2.4.0\""));
		assertEquals("http://www.humanfactor.com/Library/2.4.0", EvolutionWiringEngine.readTerminalUri(out),
				"terminal uri is the new version");
	}

	@Test
	void advancesTheLivingGeneratedPackageToTheNewTipVersion(@TempDir Path root) throws Exception {
		// A GENERATED living model: its tip is registered via org.eclipse.emf.ecore.generated_package at the
		// current version. The bump must advance that registration too, else the tip stays pinned to the old
		// version and the runtime scan reports it as a dynamic-only package (no generated descriptor in the
		// .evolution — the reported symptom).
		Path pluginXml = root.resolve("plugin.xml");
		Files.write(pluginXml, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http://www.humanfactor.com/Library/2.3.0\" class=\"com.acme.model.library.LibraryPackage\""
				+ " genModel=\"model/library.genmodel\"/>\n"
				+ "  </extension>\n</plugin>\n").getBytes(StandardCharsets.UTF_8));

		FreezeAndBumpEngine.run(spec(root).setPluginXml(pluginXml)); // 2.3.0 -> 2.4.0

		String out = read(pluginXml);
		assertTrue(out.contains("<package uri=\"http://www.humanfactor.com/Library/2.4.0\" "
				+ "class=\"com.acme.model.library.LibraryPackage\" genModel=\"model/library.genmodel\"/>"),
				"the living generated_package uri advanced to the new tip, class + genModel kept:\n" + out);
		assertFalse(out.contains("<package uri=\"http://www.humanfactor.com/Library/2.3.0\""),
				"the tip no longer registers the old version as generated");
	}

	@Test
	void splitRoutesTheMigratorToTheMigrationPluginXmlAndOnlyTheTerminalToTheLiving(@TempDir Path root)
			throws Exception {
		// A split: the migrator class lives in the migration bundle, so its emodel_migrator extension must be in
		// the migration plugin.xml (an extension loads classes only from its own bundle); the living bundle keeps
		// only the terminal emodel_evolution wiring, bumped to the new version.
		Path livingPluginXml = root.resolve("living/plugin.xml");
		Path migrationPluginXml = root.resolve("migration/plugin.xml");
		FreezeAndBumpSpec spec = spec(root).setPluginXml(livingPluginXml).setMigrationPluginXml(migrationPluginXml);

		FreezeAndBumpEngine.run(spec);

		String migration = read(migrationPluginXml);
		assertTrue(migration.contains("emodel_migrator")
				&& migration.contains("source-package-uri=\"http://www.humanfactor.com/Library/2.3.0\""),
				"the migrator extension is in the migration plugin.xml");
		assertFalse(migration.contains("emodel_evolution"), "no terminal wiring in the migration plugin.xml");

		String living = read(livingPluginXml);
		assertFalse(living.contains("emodel_migrator"), "no migrator declaration in the living plugin.xml");
		assertEquals("http://www.humanfactor.com/Library/2.4.0", EvolutionWiringEngine.readTerminalUri(living),
				"the living terminal uri is bumped to the new version");
	}

	@Test
	void generatedSplitRegistersEveryFrozenVersionInLegacyAndNoDynamicForTheGeneratedTip(@TempDir Path root)
			throws Exception {
		// The reported .evolution defects on a GENERATED split, after freezing 2.3.0 -> 2.4.0:
		//   (1) a spurious dynamic_package was declared for the generated tip (duplicating the version the
		//       generated_package already registers, so the tip resolved to two EModels), and
		//   (2) an OLDER frozen version already sitting in the legacy corpus (frozen by an earlier single-project
		//       bump, before the split existed) was never registered, so it vanished from the .evolution.
		Path livingPluginXml = root.resolve("living/plugin.xml");
		Files.createDirectories(livingPluginXml.getParent());
		Files.write(livingPluginXml, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http://www.humanfactor.com/Library/2.3.0\" class=\"com.acme.model.library.LibraryPackage\""
				+ " genModel=\"model/library.genmodel\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource location=\"library.evolution\" uri=\"http://www.humanfactor.com/Library/2.3.0\"/>\n"
				+ "  </extension>\n</plugin>\n").getBytes(StandardCharsets.UTF_8));

		// An OLDER version already frozen into the legacy corpus (as a prior single-project bump would leave it),
		// travelling with the corpus into the legacy bundle but never yet registered anywhere.
		Path legacyModelDir = root.resolve("legacy/model");
		Path olderFrozen = legacyModelDir.resolve("www.humanfactor.com/Library/1.9.0/library.ecore");
		Files.createDirectories(olderFrozen.getParent());
		Files.write(olderFrozen, LIVING_ECORE.replace("Library/2.3.0", "Library/1.9.0").replace("name=\"library\"",
				"name=\"library190\"").getBytes(StandardCharsets.UTF_8));

		Path legacyPluginXml = root.resolve("legacy/plugin.xml");
		Path migrationPluginXml = root.resolve("migration/plugin.xml");
		FreezeAndBumpEngine.run(spec(root)
				.setPluginXml(livingPluginXml)
				.setModelDirectory(legacyModelDir)
				.setLegacyPluginXml(legacyPluginXml)
				.setMigrationPluginXml(migrationPluginXml)
				.setCopierStyle(CopierStyle.REFLECTIVE)); // 2.3.0 -> 2.4.0

		// Living bundle: the generated tip advanced to 2.4.0 and is registered ONLY as a generated_package — no
		// dynamic_package for it (that was the duplicate-EModel bug).
		String living = read(livingPluginXml);
		assertTrue(living.contains("<package uri=\"http://www.humanfactor.com/Library/2.4.0\""),
				"the generated tip advanced to 2.4.0:\n" + living);
		assertFalse(living.contains("dynamic_package"),
				"the generated tip is NOT also declared as a dynamic_package:\n" + living);

		// Legacy bundle: BOTH the older pre-split frozen version and the just-frozen outgoing version are declared.
		String legacy = read(legacyPluginXml);
		assertTrue(legacy.contains("contentTypeIdentifier=\"http://www.humanfactor.com/Library/1.9.0\""),
				"the older frozen 1.9.0 is registered in the legacy bundle:\n" + legacy);
		assertTrue(legacy.contains("contentTypeIdentifier=\"http://www.humanfactor.com/Library/2.3.0\""),
				"the just-frozen outgoing 2.3.0 is registered in the legacy bundle:\n" + legacy);
		assertTrue(legacy.contains("location=\"model/www.humanfactor.com/Library/1.9.0/library.ecore\""),
				"1.9.0 points at its versioned corpus location:\n" + legacy);
		assertTrue(legacy.contains("location=\"model/www.humanfactor.com/Library/2.3.0/library.ecore\""),
				"2.3.0 points at its versioned corpus location:\n" + legacy);
	}

	@Test
	void generatedFrozenSplitRegistersLegacyVersionsAsGeneratedPackagesNotDynamic(@TempDir Path root)
			throws Exception {
		// The GENERATED-frozen choice: the frozen version ships generated code in the legacy bundle (a genmodel
		// sits beside its ecore), so it must be registered as a generated_package (class + genModel), not a
		// dynamic_package — otherwise the .evolution would carry a dynamic descriptor for a version that actually
		// resolves to generated classes.
		Path livingPluginXml = root.resolve("living/plugin.xml");
		Files.createDirectories(livingPluginXml.getParent());
		Files.write(livingPluginXml, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http://www.humanfactor.com/Library/2.3.0\" class=\"com.acme.model.library.LibraryPackage\""
				+ " genModel=\"model/library.genmodel\"/>\n"
				+ "  </extension>\n</plugin>\n").getBytes(StandardCharsets.UTF_8));

		// A living genmodel, so the freeze copies a frozen genmodel beside the frozen 2.3.0 ecore (generated-frozen).
		Path livingGenmodel = root.resolve("living/library.genmodel");
		Files.write(livingGenmodel, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<genmodel:GenModel xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" modelDirectory=\"/living/src\" modelName=\"Library\">\n"
				+ "  <genPackages prefix=\"Library\" basePackage=\"com.acme.model\" ecorePackage=\"library.ecore#/\"/>\n"
				+ "</genmodel:GenModel>\n").getBytes(StandardCharsets.UTF_8));

		// An older version already frozen into the legacy corpus WITH its genmodel (a prior generated-frozen bump).
		Path legacyModelDir = root.resolve("legacy/model");
		Path olderDir = legacyModelDir.resolve("www.humanfactor.com/Library/1.9.0");
		Files.createDirectories(olderDir);
		Files.write(olderDir.resolve("library.ecore"), LIVING_ECORE.replace("Library/2.3.0", "Library/1.9.0")
				.replace("name=\"library\"", "name=\"library190\"").getBytes(StandardCharsets.UTF_8));
		Files.write(olderDir.resolve("library.genmodel"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<genmodel:GenModel xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" modelName=\"Library\">\n"
				+ "  <genPackages prefix=\"Library\" basePackage=\"com.acme.model\" ecorePackage=\"library.ecore#/\"/>\n"
				+ "</genmodel:GenModel>\n").getBytes(StandardCharsets.UTF_8));

		Path legacyPluginXml = root.resolve("legacy/plugin.xml");
		Path migrationPluginXml = root.resolve("migration/plugin.xml");
		FreezeAndBumpEngine.run(spec(root)
				.setLivingGenmodel(livingGenmodel)
				.setPluginXml(livingPluginXml)
				.setModelDirectory(legacyModelDir)
				.setLegacyPluginXml(legacyPluginXml)
				.setMigrationPluginXml(migrationPluginXml)
				.setFrozenGenmodelModelDirectory("/legacy/src")
				.setCopierStyle(CopierStyle.REFLECTIVE)); // 2.3.0 -> 2.4.0

		String legacy = read(legacyPluginXml);
		// Both frozen versions register as generated_package with their version-stamped class + genmodel location.
		assertTrue(legacy.contains("<package uri=\"http://www.humanfactor.com/Library/2.3.0\" "
						+ "class=\"com.acme.model.library230.LibraryPackage\" "
						+ "genModel=\"model/www.humanfactor.com/Library/2.3.0/library.genmodel\"/>"),
				"legacy declares generated_package for the outgoing 2.3.0 with its version-stamped class:\n" + legacy);
		assertTrue(legacy.contains("<package uri=\"http://www.humanfactor.com/Library/1.9.0\" "
						+ "class=\"com.acme.model.library190.LibraryPackage\" "
						+ "genModel=\"model/www.humanfactor.com/Library/1.9.0/library.genmodel\"/>"),
				"legacy declares generated_package for the older frozen 1.9.0:\n" + legacy);
		// Generated-frozen versions are NOT also declared as dynamic_package (that would double-register them).
		assertFalse(legacy.contains("dynamic_package"), "no dynamic_package for the generated-frozen versions:\n" + legacy);
	}

	@Test
	void declaredMavenPackagingSuppressesTheBinIncludesEntryTheLayoutHeuristicWouldAdd(@TempDir Path root)
			throws Exception {
		// A build.properties happens to sit beside the plugin.xml — the case the layout heuristic misreads as
		// native PDE (and would add plugin.xml to bin.includes). Declaring Maven packaging tells the engine to
		// leave it alone: Maven/Tycho ship plugin.xml via the resources copy, not via bin.includes.
		Path pluginXml = root.resolve("plugin.xml");
		Path buildProps = write(root.resolve("build.properties"), "bin.includes = META-INF/,\\\n               .\n");

		FreezeAndBumpEngine.run(spec(root).setPluginXml(pluginXml)
				.setPackaging(EModelProjectSpec.PackagingStyle.MAVEN));

		assertFalse(read(buildProps).contains("plugin.xml"),
				"declared Maven packaging suppresses the PDE bin.includes entry:\n" + read(buildProps));
	}

	@Test
	void declaredPdePackagingListsPluginXmlInBinIncludes(@TempDir Path root) throws Exception {
		Path pluginXml = root.resolve("plugin.xml");
		Path buildProps = write(root.resolve("build.properties"), "bin.includes = META-INF/,\\\n               .\n");

		FreezeAndBumpEngine.run(spec(root).setPluginXml(pluginXml)
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		assertTrue(read(buildProps).contains("plugin.xml"),
				"declared PDE packaging lists plugin.xml in bin.includes:\n" + read(buildProps));
	}

	private static Path write(Path file, String content) throws Exception {
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	@Test
	void leavesPluginXmlUntouchedByDefault(@TempDir Path root) throws Exception {
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec(root));
		assertNull(result.getPluginXmlWiring(), "no plugin.xml wiring when none requested");
		assertFalse(Files.exists(root.resolve("plugin.xml")), "no plugin.xml created");
	}

	@Test
	void freezesSnapshotBumpsLivingAndScaffoldsMigrator(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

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
		assertTrue(livingXml.contains("name=\"library\""), "living package name is left version-free");

		// Migrator pair: source = frozen snapshot (library230), target = living package.
		Path copier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		Path migrator = root.resolve("java/com/acme/model/migrator/LibraryMigratorV2_3_0.java");
		assertTrue(Files.isRegularFile(copier), "copier scaffolded");
		assertTrue(Files.isRegularFile(migrator), "migrator scaffolded");
		String copierSrc = read(copier);
		assertTrue(copierSrc.contains("import com.acme.model.library230.Library;"), "source imports the frozen package");
		assertTrue(copierSrc.contains("com.acme.model.library.Library target ="),
				"target casts to the living (version-free) package by fully-qualified name");
		assertTrue(read(migrator).contains(
				"super(\"http://www.humanfactor.com/Library/2.3.0\", \"http://www.humanfactor.com/Library/2.4.0\")"),
				"migrator carries the old->new nsURIs");
	}

	@Test
	void firstBumpHasNoPreviousTerminalCopierToRepoint(@TempDir Path root) throws Exception {
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec(root));
		assertNull(result.getRepointedCopier(), "the first bump has no earlier terminal copier to re-point");
	}

	@Test
	void repointsThePreviousTerminalCopierToTheFrozenSnapshotOnTheNextBump(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root); // 2.3.0 -> 2.4.0
		FreezeAndBumpEngine.run(spec);
		Path prevCopier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		assertTrue(read(prevCopier).contains("com.acme.model.library.Library target ="),
				"after the first bump the previous copier targets the living package");

		// Second bump: living is now 2.4.0; go to 2.5.0. This freezes 2.4.0 as library240, so the
		// 2.3.0 -> 2.4.0 copier's target (the living package, now 2.5.0) must move to library240.
		spec.setNewVersion("2.5.0");
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

		assertEquals(prevCopier.toAbsolutePath(), result.getRepointedCopier(), "the previous copier is reported");
		String prev = read(prevCopier);
		assertTrue(prev.contains("com.acme.model.library240.Library target ="),
				"target re-pointed to the frozen 2.4.0 snapshot package");
		assertFalse(prev.contains("com.acme.model.library.Library"),
				"no reference to the moving living package remains");
		assertTrue(prev.contains("com.acme.model.library230.Library"),
				"its source (frozen 2.3.0) is untouched — only the target moved");

		// The new terminal copier (2.4.0 -> 2.5.0) still targets the living package, as it should.
		String newCopier = read(root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_4_0.java"));
		assertTrue(newCopier.contains("com.acme.model.library.Library target ="),
				"the new terminal copier targets the living package");
	}

	@Test
	void migrationBasePackageLandsTheCopierMigratorUnderItWhileTypesStayOnBasePackage(@TempDir Path root)
			throws Exception {
		// A native-PDE split gives the migration project its own package (= its Bundle-SymbolicName). The
		// copier/migrator CLASSES then live there, while the generated model TYPES they cast to stay on the
		// model's basePackage (they live in the model + legacy bundles, not the migration bundle).
		FreezeAndBumpSpec spec = spec(root).setMigrationBasePackage("com.acme.model.migration"); // 2.3.0 -> 2.4.0
		FreezeAndBumpEngine.run(spec);

		// The copier/migrator classes are under the migration package (not basePackage.upgrade/.migrator).
		Path copier = root.resolve("java/com/acme/model/migration/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		Path migrator = root.resolve("java/com/acme/model/migration/migrator/LibraryMigratorV2_3_0.java");
		assertTrue(Files.isRegularFile(copier), "copier lands under the migration package");
		assertTrue(Files.isRegularFile(migrator), "migrator lands under the migration package");
		assertFalse(Files.exists(root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java")),
				"nothing is written under the model basePackage.upgrade");

		String copierSrc = read(copier);
		assertTrue(copierSrc.contains("package com.acme.model.migration.upgrade;"),
				"the copier's package declaration is the migration package");
		// The generated-type imports/casts still resolve against the model's basePackage.
		assertTrue(copierSrc.contains("import com.acme.model.library230.Library;"),
				"source type still imported from the model basePackage (frozen snapshot package)");
		assertTrue(copierSrc.contains("com.acme.model.library.Library target ="),
				"target type still the living basePackage package");

		// The re-point on the next bump finds the migrator under the migration package and moves only the
		// copier's generated-TYPE target reference (basePackage) — the class stays put in the migration package.
		spec.setNewVersion("2.5.0");
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);
		assertEquals(copier.toAbsolutePath(), result.getRepointedCopier(),
				"the previous copier (in the migration package) is found and re-pointed");
		String prev = read(copier);
		assertTrue(prev.contains("com.acme.model.library240.Library target ="),
				"target re-pointed to the frozen 2.4.0 snapshot type (still basePackage)");
		assertTrue(prev.contains("package com.acme.model.migration.upgrade;"),
				"the copier stays in the migration package");
	}

	@Test
	void freezeOnlyMaterializesTheSnapshotWithoutBumpingOrScaffolding(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root).setFreezeOnly(true); // spec() targets 2.4.0, ignored here
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

		// The current version is frozen as a snapshot.
		Path frozen = root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.ecore");
		assertTrue(Files.isRegularFile(frozen), "current schema frozen as a snapshot");
		assertTrue(read(frozen).contains("name=\"library230\""), "root package version-suffixed");
		assertEquals("2.3.0", result.getOutgoingVersion());

		// No bump: the living model stays at its current version.
		String livingXml = read(spec.getLivingEcore());
		assertTrue(livingXml.contains("Library/2.3.0"), "living model NOT bumped");
		assertFalse(livingXml.contains("Library/2.4.0"));
		assertFalse(result.isBumpApplied());

		// No migrator/copier pair, no re-point (there is no predecessor).
		assertTrue(result.getMigratorFiles().isEmpty(), "no migrator pair scaffolded");
		assertNull(result.getRepointedCopier());
		assertFalse(Files.exists(root.resolve("java/com/acme/model/migrator/LibraryMigratorV2_3_0.java")));
	}

	@Test
	void reflectiveCopierStyleScaffoldsAReflectiveCopierNeedingNoRepoint(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root).setCopierStyle(CopierStyle.REFLECTIVE);
		FreezeAndBumpEngine.run(spec); // 2.3.0 -> 2.4.0, reflective

		Path copier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		String copierSrc = read(copier);
		assertFalse(copierSrc.contains("com.acme.model.library230"), "reflective copier imports no generated source");
		assertFalse(copierSrc.contains("com.acme.model.library.Library"),
				"reflective copier is not pinned to the living package either");

		// Because it never references the living package, the next bump's re-point is a no-op on it.
		spec.setNewVersion("2.5.0");
		FreezeAndBumpEngine.Result second = FreezeAndBumpEngine.run(spec);
		assertNull(second.getRepointedCopier(), "a reflective previous copier has nothing to re-point");
	}

	/**
	 * A brown-field adopt (the EMF sample EXTLibrary): the nsURI keeps its original last segment
	 * {@code extlibrary.ecore} with the baseline version appended, so the segment (the framework's
	 * packageId) is deliberately NOT the model name {@code EXTLibrary}.
	 */
	private static final String BROWNFIELD_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"extlibrary\""
			+ " nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\""
			+ " nsPrefix=\"extlib\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>\n"
			+ "</ecore:EPackage>\n";

	@Test
	void freezesAndBumpsABrownfieldModelWhoseNsUriSegmentIsNotTheModelName(@TempDir Path root) throws Exception {
		// Regression: the segment 'extlibrary.ecore' must not be required to equal the model name
		// 'EXTLibrary', and the bump + migrator must key off the actual nsURI segment.
		Path living = root.resolve("living/extlibrary.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, BROWNFIELD_ECORE.getBytes(StandardCharsets.UTF_8));
		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("EXTLibrary")
				.setNewVersion("1.0.1")
				.setBasePackage("org.eclipse.emf.examples.extlibrary")
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living)
				.setModelDirectory(root.resolve("corpus"))
				.setOutputDirectory(root.resolve("java"));

		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

		assertEquals("1.0.0", result.getOutgoingVersion());
		assertTrue(result.isBumpApplied());

		// Frozen snapshot lands under <corpusHost>/<segment>/<version>/, keeping the outgoing nsURI. Because
		// the nsURI has no authority (http:///...), the corpus groups under the base's last path segment
		// ('library'), so the segment dir 'extlibrary.ecore' does not collide with a living extlibrary.ecore
		// file directly under the model dir.
		Path frozen = root.resolve("corpus/library/extlibrary.ecore/1.0.0/extlibrary.ecore");
		assertTrue(Files.isRegularFile(frozen), "frozen ecore written under the corpus host + segment dir");
		String frozenXml = read(frozen);
		assertTrue(frozenXml.contains(
				"nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\""),
				"frozen snapshot keeps the outgoing nsURI (segment unchanged)");
		// The version-suffixed root package name is a valid identifier off the package name 'extlibrary',
		// NOT the dotted nsURI segment 'extlibrary.ecore' (which would give an invalid 'extlibrary.ecore100').
		assertTrue(frozenXml.contains("name=\"extlibrary100\""),
				"frozen root package renamed to a valid version-suffixed identifier");
		assertFalse(frozenXml.contains("extlibrary.ecore100"), "the dotted nsURI segment is not used as a package name");

		// Living model bumped in place: the segment stays 'extlibrary.ecore', only the version moves.
		String livingXml = read(living);
		assertTrue(livingXml.contains(
				"nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.1\""),
				"living nsURI bumped, segment preserved");
		assertFalse(livingXml.contains("/EXTLibrary/"), "the bump never substitutes the model name for the segment");

		// Migrator nsURIs use the actual segment, so they match the frozen + bumped models.
		Path migrator = root.resolve(
				"java/org/eclipse/emf/examples/extlibrary/migrator/EXTLibraryMigratorV1_0_0.java");
		assertTrue(Files.isRegularFile(migrator), "migrator scaffolded");
		assertTrue(read(migrator).contains(
				"super(\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\", "
						+ "\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.1\")"),
				"migrator carries the segment-based old->new nsURIs, not model-name-based ones");
	}

	@Test
	void typeSafeCopierCastsToARealClassWhenTheModelNameIsNotAClass(@TempDir Path root) throws Exception {
		// The EMF sample's model is named 'EXTLibrary' but has no class of that name (its classes are Book,
		// Library, …). A default (type-safe) freeze must cast to a real class, not the model name, or the
		// generated copier fails to compile with "EXTLibrary cannot be resolved to a type".
		Path living = root.resolve("living/extlibrary.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, BROWNFIELD_ECORE.getBytes(StandardCharsets.UTF_8)); // one concrete class: Book
		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("EXTLibrary")
				.setNewVersion("1.0.1")
				.setBasePackage("org.eclipse.emf.examples")
				.setLivingEcore(living)
				.setModelDirectory(root.resolve("corpus"))
				.setOutputDirectory(root.resolve("java")); // CopierStyle defaults to TYPESAFE

		FreezeAndBumpEngine.run(spec);

		Path copier = root.resolve(
				"java/org/eclipse/emf/examples/upgrade/EXTLibraryUpgradeNameMatchingCopierV1_0_0.java");
		assertTrue(Files.isRegularFile(copier), "type-safe copier scaffolded");
		String src = read(copier);
		assertTrue(src.contains("import org.eclipse.emf.examples.extlibrary100.Book;"),
				"imports a real class from the frozen generated package");
		assertTrue(src.contains("org.eclipse.emf.examples.extlibrary.Book"),
				"casts the target to a real class in the living generated package");
		assertFalse(src.contains("EXTLibrary source") || src.contains(".EXTLibrary;")
				|| src.contains("extlibrary.EXTLibrary") || src.contains("extlibrary100.EXTLibrary"),
				"never references the model name as if it were a class");
	}

	@Test
	void freezesWhenTheLivingEcoreSharesTheModelDirWithItsOwnSegmentName(@TempDir Path root) throws Exception {
		// Reproduces the PDE layout that failed with a directory-creation collision: the living
		// extlibrary.ecore sits directly in the model dir, and the nsURI's segment is also 'extlibrary.ecore'.
		// Without the corpus-host fallback, freeze tried to createDirectories(model/extlibrary.ecore/1.0.0) —
		// which fails because model/extlibrary.ecore already exists as the living FILE.
		Path modelDir = root.resolve("model");
		Path living = modelDir.resolve("extlibrary.ecore");
		Files.createDirectories(modelDir);
		Files.write(living, BROWNFIELD_ECORE.getBytes(StandardCharsets.UTF_8));
		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("EXTLibrary")
				.setNewVersion("1.0.1")
				.setBasePackage("org.eclipse.emf.examples.extlibrary")
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living)
				.setModelDirectory(modelDir)
				.setOutputDirectory(root.resolve("java"));

		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

		// The frozen snapshot groups under 'library/', a sibling of the living file — no collision.
		assertTrue(Files.isRegularFile(modelDir.resolve("library/extlibrary.ecore/1.0.0/extlibrary.ecore")),
				"frozen snapshot written beside, not on top of, the living file");
		assertTrue(Files.isRegularFile(living), "the living extlibrary.ecore file survives");
		assertTrue(read(living).contains("extlibrary.ecore/1.0.1"), "living bumped to the new version");
		assertEquals("1.0.0", result.getOutgoingVersion());
	}

	@Test
	void repointCanBeDisabled(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		FreezeAndBumpEngine.run(spec); // 2.3.0 -> 2.4.0

		spec.setNewVersion("2.5.0").setRepointPrevious(false);
		FreezeAndBumpEngine.Result disabled = FreezeAndBumpEngine.run(spec);
		assertNull(disabled.getRepointedCopier(), "re-point skipped when disabled");
		Path prevCopier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		assertTrue(read(prevCopier).contains("com.acme.model.library.Library target ="),
				"with re-point disabled the previous copier is left targeting the living package");
	}

	@Test
	void repointLeavesAHandDemotedReflectivePreviousCopierAlone(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		FreezeAndBumpEngine.run(spec); // 2.3.0 -> 2.4.0, creates the V2_3_0 copier

		// The developer chose to keep this earlier step reflective — no living-package reference.
		Path prevCopier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		String reflective = "package com.acme.model.upgrade;\n"
				+ "// reflective copier: reads/writes via ReflectiveEMFUtils, no generated imports\n"
				+ "class LibraryUpgradeNameMatchingCopierV2_3_0 {}\n";
		Files.write(prevCopier, reflective.getBytes(StandardCharsets.UTF_8));

		spec.setNewVersion("2.5.0");
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);
		assertNull(result.getRepointedCopier(), "a reflective previous copier has nothing to re-point");
		assertEquals(reflective, read(prevCopier), "the hand-demoted reflective copier is left untouched");
	}

	@Test
	void freezeCapturesPreBumpSchemaEvenThoughItReadsTheLivingFile(@TempDir Path root) throws Exception {
		// The whole point: the snapshot is taken from the living file's content read before the
		// bump, so it can never carry the new version's nsURI.
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec(root));
		String frozenXml = read(result.getFrozenFiles().get(0));
		assertFalse(frozenXml.contains("Library/2.4.0"), "frozen snapshot must not carry the new version");
	}

	/**
	 * A living tip Ecore laid out the way ProjectScaffold generates it: in its own version directory
	 * under the model root ({@code <modelDir>/<host>/<Segment>/<version>/}), so its freeze target is the
	 * file itself.
	 */
	private FreezeAndBumpSpec versionedCorpusSpec(Path root) throws IOException {
		Path modelDir = root.resolve("corpus");
		Path living = modelDir.resolve("www.humanfactor.com/Library/2.3.0/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		return new FreezeAndBumpSpec()
				.setModelName("Library")
				.setNewVersion("2.4.0")
				.setBasePackage("com.acme.model")
				.setLivingEcore(living)
				.setModelDirectory(modelDir)
				.setOutputDirectory(root.resolve("java"));
	}

	@Test
	void versionedCorpusCutsANewVersionDirAndLeavesTheTipUntouched(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = versionedCorpusSpec(root); // living 2.3.0 already in its version dir -> 2.4.0
		Path tip = spec.getLivingEcore();
		String tipBefore = read(tip);

		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);

		// The tip version is already frozen where it lives: it must NOT be rewritten in place (the reported
		// corruption — a 2.0.0 nsURI landing in the 1.1.0 dir, orphaning the earlier migrator).
		assertEquals(tipBefore, read(tip), "the tip version's Ecore is left byte-for-byte untouched");

		// The new version is cut as a fresh dir: a copy of the tip with the bumped nsURI.
		Path newEcore = root.resolve("corpus/www.humanfactor.com/Library/2.4.0/library.ecore");
		assertTrue(Files.isRegularFile(newEcore), "the new version Ecore is created in its own dir");
		String newXml = read(newEcore);
		assertTrue(newXml.contains("nsURI=\"http://www.humanfactor.com/Library/2.4.0\""), "new version carries new nsURI");
		assertFalse(newXml.contains("Library/2.3.0"), "no stale old nsURI in the new version");
		assertTrue(newXml.contains("name=\"library\""), "root package name unchanged (dynamic corpus)");
		assertTrue(newXml.contains("name=\"Book\""), "the new version starts as a copy of the tip schema");
		assertEquals(newEcore.toAbsolutePath(), result.getBumpedEcore().toAbsolutePath(), "new tip reported as bumped");
		assertTrue(result.isBumpApplied());
		assertTrue(result.getFrozenFiles().isEmpty(), "nothing frozen anew — the old version was already frozen");
		assertEquals("2.3.0", result.getOutgoingVersion());
	}

	@Test
	void versionedCorpusScaffoldsAReflectiveMigratorNotAGeneratedOne(@TempDir Path root) throws Exception {
		FreezeAndBumpEngine.run(versionedCorpusSpec(root)); // 2.3.0 -> 2.4.0

		// Reflective copier: no generated imports — the fix for "a copier with compiler errors because it
		// expects a generated model" when the version-free path's type-safe copier was used on the example.
		Path copier = root.resolve("java/com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java");
		Path migrator = root.resolve("java/com/acme/model/migrator/LibraryMigratorV2_3_0.java");
		assertTrue(Files.isRegularFile(copier) && Files.isRegularFile(migrator), "reflective migrator pair scaffolded");
		String copierSrc = read(copier);
		assertFalse(copierSrc.contains("com.acme.model.library230"), "no import of a generated source package");
		assertFalse(copierSrc.contains("com.acme.model.library.Library"), "no cast to a generated target package");
		assertTrue(read(migrator).contains(
				"super(\"http://www.humanfactor.com/Library/2.3.0\", \"http://www.humanfactor.com/Library/2.4.0\")"),
				"migrator carries the old->new nsURIs");
	}

	@Test
	void versionedCorpusOptionallyWiresThePluginXml(@TempDir Path root) throws Exception {
		Path pluginXml = root.resolve("plugin.xml");
		FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(versionedCorpusSpec(root).setPluginXml(pluginXml));
		assertTrue(result.getPluginXmlWiring() != null && result.getPluginXmlWiring().isChanged(), "wiring reported");
		String out = read(pluginXml);
		assertTrue(out.contains("source-package-uri=\"http://www.humanfactor.com/Library/2.3.0\""), "migrator registered");
		assertTrue(out.contains("target-package-uri=\"http://www.humanfactor.com/Library/2.4.0\""));
		// A dynamic versioned corpus is scan-assembled (no .evolution), so no emodel_evolution terminal is
		// declared — declaring one would point at a .evolution file that does not exist.
		assertNull(EvolutionWiringEngine.readTerminalUri(out), "no emodel_evolution terminal for a scan-assembled corpus");

		// The new version's package is declared for the runtime scan: dynamic_package + content_parser.
		assertTrue(result.getPluginXmlWiring().isDynamicPackageDeclared(), "dynamic_package declared");
		assertTrue(out.contains("point=\"org.eclipse.emf.ecore.dynamic_package\""), "dynamic_package extension present");
		assertTrue(out.contains("<resource location=\"corpus/www.humanfactor.com/Library/2.4.0/library.ecore\" "
				+ "uri=\"http://www.humanfactor.com/Library/2.4.0\"/>"), "dynamic_package points at the new version");
		assertTrue(out.contains("contentTypeIdentifier=\"http://www.humanfactor.com/Library/2.4.0\""),
				"content_parser registered for the new version");
	}

	@Test
	void versionedCorpusPluginXmlWiringIsIdempotent(@TempDir Path root) throws Exception {
		Path pluginXml = root.resolve("plugin.xml");
		FreezeAndBumpEngine.run(versionedCorpusSpec(root).setPluginXml(pluginXml).setOverwrite(true));
		String afterFirst = read(pluginXml);

		// Re-running the same cut must not duplicate the migrator or the dynamic_package/content_parser.
		FreezeAndBumpEngine.Result second = FreezeAndBumpEngine.run(
				versionedCorpusSpec(root).setPluginXml(pluginXml).setOverwrite(true));
		String afterSecond = read(pluginXml);
		assertEquals(afterFirst, afterSecond, "a second identical cut leaves plugin.xml byte-for-byte unchanged");
		assertFalse(second.getPluginXmlWiring().isDynamicPackageDeclared(), "dynamic_package not re-declared");
		assertEquals(1, countOccurrences(afterSecond, "contentTypeIdentifier=\"http://www.humanfactor.com/Library/2.4.0\""),
				"exactly one content_parser for the new version");
	}

	private static int countOccurrences(String haystack, String needle) {
		int count = 0;
		for (int i = haystack.indexOf(needle); i >= 0; i = haystack.indexOf(needle, i + needle.length())) {
			count++;
		}
		return count;
	}

	@Test
	void versionedCorpusWithAGenmodelIsRefusedWithGuidance(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = versionedCorpusSpec(root);
		Path genmodel = spec.getLivingEcore().resolveSibling("library.genmodel");
		Files.write(genmodel, "<genmodel:GenModel/>".getBytes(StandardCharsets.UTF_8));
		spec.setLivingGenmodel(genmodel);

		ScaffoldException e = assertThrows(ScaffoldException.class, () -> FreezeAndBumpEngine.run(spec));
		assertTrue(e.getMessage().contains("generated"), "the message steers the generated case to add-version + codegen");
		// The tip is not touched and no new version is written on the refused path.
		assertFalse(Files.exists(root.resolve("corpus/www.humanfactor.com/Library/2.4.0/library.ecore")),
				"nothing written when refused");
	}

	private static final String PERSON_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
			+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
			+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\""
			+ " name=\"person\" nsURI=\"http://www.humanfactor.com/Person/1.1.1\" nsPrefix=\"person\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Person\"/>\n"
			+ "</ecore:EPackage>\n";

	/** A shared genmodel with a Library genPackage and a Person genPackage (refs by filename). */
	private static final String SHARED_GENMODEL =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\">\n"
			+ "  <genPackages prefix=\"Library\" basePackage=\"com.acme.model\" ecorePackage=\"library.ecore#/\">\n"
			+ "    <genClasses ecoreClass=\"library.ecore#//Book\"/>\n"
			+ "  </genPackages>\n"
			+ "  <genPackages prefix=\"Person\" basePackage=\"com.acme.model\" ecorePackage=\"person.ecore#/\">\n"
			+ "    <genClasses ecoreClass=\"person.ecore#//Person\"/>\n"
			+ "  </genPackages>\n"
			+ "</genmodel:GenModel>\n";

	@Test
	void freezesEachPackageOfAMultiPackageModelAndRetargetsTheGenmodel(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		Path person = spec.getLivingEcore().getParent().resolve("person.ecore");
		Path genmodel = spec.getLivingEcore().getParent().resolve("library.genmodel");
		Files.write(person, PERSON_ECORE.getBytes(StandardCharsets.UTF_8));
		Files.write(genmodel, SHARED_GENMODEL.getBytes(StandardCharsets.UTF_8));
		spec.setLivingGenmodel(genmodel).addAdditionalEcore(person);

		FreezeAndBumpEngine.run(spec);

		// Dependent package frozen at ITS current version, into its own segment dir, not bumped.
		Path frozenPerson = root.resolve("corpus/www.humanfactor.com/Person/1.1.1/person.ecore");
		assertTrue(Files.isRegularFile(frozenPerson), "dependent Person frozen into Person/1.1.1/");
		String personXml = read(frozenPerson);
		assertTrue(personXml.contains("name=\"person111\""), "dependent root package renamed with its own version");
		assertTrue(personXml.contains("nsURI=\"http://www.humanfactor.com/Person/1.1.1\""), "dependent nsURI kept");

		// The primary Ecore's own cross-reference to the dependent (patrons : Person) is retargeted
		// to the dependent's frozen dir — otherwise the frozen snapshot would not resolve/codegen.
		String frozenLibraryXml = read(root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.ecore"));
		assertTrue(frozenLibraryXml.contains("ecore:EClass ../../Person/1.1.1/person.ecore#//Person"),
				"primary Ecore's cross-ref to the dependent is retargeted to its frozen dir");

		// Living Person Ecore is NOT bumped (still 1.1.1).
		assertTrue(read(person).contains("Person/1.1.1"), "dependent living Ecore is left untouched");

		// Shared genmodel frozen beside the primary, with the Person ref retargeted relative.
		String frozenGenmodel = read(root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.genmodel"));
		assertTrue(frozenGenmodel.contains("../../Person/1.1.1/person.ecore#/"),
				"Person Ecore ref retargeted to its frozen dir");
		assertTrue(frozenGenmodel.contains("../../Person/1.1.1/person.ecore#//Person"), "class refs retargeted too");
		assertTrue(frozenGenmodel.contains("library.ecore#/"), "primary Ecore ref stays (co-located)");
		assertFalse(frozenGenmodel.contains("\"person.ecore#"), "no un-retargeted Person refs remain");
	}

	@Test
	void copiesGenmodelIntoTheSnapshotWhenSupplied(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		Path genmodel = spec.getLivingEcore().getParent().resolve("library.genmodel");
		Files.write(genmodel, "<genmodel/>".getBytes(StandardCharsets.UTF_8));
		spec.setLivingGenmodel(genmodel);

		FreezeAndBumpEngine.run(spec);
		assertTrue(Files.isRegularFile(root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.genmodel")),
				"living genmodel copied alongside the frozen ecore");
	}

	@Test
	void repointsGenmodelPackageQualifiedRefsToTheRenamedFrozenPackage(@TempDir Path root) throws Exception {
		// A genmodel names an intra-model GenFeature by a fragment that paths through the gen-package name
		// (which mirrors the Ecore package name) — e.g. labelFeature="#//library/Book/title". After the frozen
		// Ecore's root package is renamed (library -> library230), these must be re-pointed or they dangle,
		// while a <file>.ecore#//Class ref (a class-name fragment) must be left alone.
		FreezeAndBumpSpec spec = spec(root);
		Path genmodel = spec.getLivingEcore().getParent().resolve("library.genmodel");
		String genmodelXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" modelName=\"Library\">\n"
				+ "  <genPackages prefix=\"Library\" ecorePackage=\"library.ecore#/\">\n"
				+ "    <genClasses ecoreClass=\"library.ecore#//Book\" labelFeature=\"#//library/Book/title\">\n"
				+ "      <genFeatures ecoreFeature=\"ecore:EAttribute library.ecore#//Book/title\"/>\n"
				+ "    </genClasses>\n"
				+ "  </genPackages>\n</genmodel:GenModel>\n";
		Files.write(genmodel, genmodelXml.getBytes(StandardCharsets.UTF_8));
		spec.setLivingGenmodel(genmodel);

		FreezeAndBumpEngine.run(spec);

		String frozen = read(root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.genmodel"));
		assertTrue(frozen.contains("labelFeature=\"#//library230/Book/title\""),
				"the package-qualified labelFeature is re-pointed to the renamed frozen package");
		assertFalse(frozen.contains("\"#//library/"), "no stale reference to the pre-rename package name remains");
		assertTrue(frozen.contains("ecoreClass=\"library.ecore#//Book\""),
				"a class-name Ecore fragment is left untouched (it is package-name-independent)");
	}

	@Test
	void bumpIsIdempotentWhenAlreadyAtTheNewVersion(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		FreezeAndBumpEngine.run(spec); // living now at 2.4.0

		// Re-running with the living already at 2.4.0 but asking to go to 2.5.0 still works;
		// asking to "bump" to the current version is rejected as non-increasing.
		spec.setNewVersion("2.4.0").setOverwrite(true);
		assertThrows(ScaffoldException.class, () -> FreezeAndBumpEngine.run(spec));
	}

	@Test
	void rejectsNonIncreasingNewVersion(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root).setNewVersion("2.2.0");
		assertThrows(ScaffoldException.class, () -> FreezeAndBumpEngine.run(spec));
	}

	@Test
	void rejectsMissingLivingEcore(@TempDir Path root) {
		FreezeAndBumpSpec spec = new FreezeAndBumpSpec().setModelName("Library").setNewVersion("2.4.0")
				.setBasePackage("com.acme.model").setLivingEcore(root.resolve("nope.ecore"))
				.setModelDirectory(root).setOutputDirectory(root);
		assertThrows(ScaffoldException.class, () -> FreezeAndBumpEngine.run(spec));
	}

	@Test
	void doesNotClobberAnExistingSnapshotWithoutOverwrite(@TempDir Path root) throws Exception {
		FreezeAndBumpSpec spec = spec(root);
		FreezeAndBumpEngine.run(spec);
		Path frozen = root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.ecore");
		Files.write(frozen, "// hand-edited".getBytes(StandardCharsets.UTF_8));

		// Re-run from a fresh living model at 2.3.0 → the existing snapshot is preserved.
		Files.write(spec.getLivingEcore(), LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		FreezeAndBumpEngine.Result second = FreezeAndBumpEngine.run(spec);
		assertFalse(second.getFrozenFiles().contains(frozen.toAbsolutePath()), "existing snapshot not rewritten");
		assertEquals("// hand-edited", read(frozen));
	}

	// --- Option B: living/legacy/migration split routing ---

	/** A living genmodel whose modelDirectory points at the LIVING project's source root. */
	private static final String LIVING_GENMODEL =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\"\n"
			+ "    modelDirectory=\"/widget-model/src/main/java\" modelName=\"Library\">\n"
			+ "  <genPackages prefix=\"Library\" basePackage=\"com.acme.model\" ecorePackage=\"library.ecore#/\"/>\n"
			+ "</genmodel:GenModel>\n";

	@Test
	void splitRoutesSnapshotToLegacyAndMigratorToMigrationLeavingTheLivingTipInPlace(@TempDir Path root)
			throws Exception {
		// Living tip in the living project; snapshot -> legacy project; copier/migrator -> migration project.
		Path living = root.resolve("widget-model/src/main/resources/model/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		Path legacyModelDir = root.resolve("widget-legacy/src/main/resources/model");
		Path migrationOutputDir = root.resolve("widget-migration/src/main/java");

		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("Library").setNewVersion("2.4.0").setBasePackage("com.acme.model")
				.setLivingEcore(living)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(migrationOutputDir);

		FreezeAndBumpEngine.run(spec);

		assertTrue(Files.isRegularFile(legacyModelDir.resolve("www.humanfactor.com/Library/2.3.0/library.ecore")),
				"frozen snapshot lands in the legacy project's corpus");
		assertTrue(Files.isRegularFile(
				migrationOutputDir.resolve("com/acme/model/migrator/LibraryMigratorV2_3_0.java")),
				"migrator lands in the migration project's source root");
		assertTrue(Files.isRegularFile(
				migrationOutputDir.resolve("com/acme/model/upgrade/LibraryUpgradeNameMatchingCopierV2_3_0.java")),
				"copier lands in the migration project's source root");
		assertTrue(read(living).contains("nsURI=\"http://www.humanfactor.com/Library/2.4.0\""),
				"the living tip is bumped in place in the living project");
		assertFalse(Files.exists(root.resolve("widget-model/src/main/resources/model/www.humanfactor.com")),
				"nothing legacy is written into the living project");
	}

	@Test
	void splitRetargetsAFrozenGenmodelSoCodegenLandsFrozenTypesInTheLegacyProject(@TempDir Path root)
			throws Exception {
		Path living = root.resolve("widget-model/src/main/resources/model/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		Path genmodel = living.getParent().resolve("library.genmodel");
		Files.write(genmodel, LIVING_GENMODEL.getBytes(StandardCharsets.UTF_8));
		Path legacyModelDir = root.resolve("widget-legacy/src/main/resources/model");

		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("Library").setNewVersion("2.4.0").setBasePackage("com.acme.model")
				.setLivingEcore(living).setLivingGenmodel(genmodel)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(root.resolve("widget-migration/src/main/java"))
				.setFrozenGenmodelModelDirectory("/widget-legacy/src/main/java"); // keep this frozen version GENERATED

		FreezeAndBumpEngine.run(spec);

		String frozenGenmodel = read(legacyModelDir.resolve("www.humanfactor.com/Library/2.3.0/library.genmodel"));
		assertTrue(frozenGenmodel.contains("modelDirectory=\"/widget-legacy/src/main/java\""),
				"the frozen genmodel's codegen target is retargeted to the legacy project");
		assertFalse(frozenGenmodel.contains("/widget-model/src/main/java"),
				"the living project's source root no longer appears in the frozen genmodel");
		// The frozen genmodel is re-identified as the legacy plug-in (derived from its modelDirectory), so
		// codegen writes the legacy Bundle-SymbolicName rather than the living model's. This fixture has no
		// modelPluginID, so the attribute is inserted.
		assertTrue(frozenGenmodel.contains("modelPluginID=\"widget-legacy\""),
				"the frozen genmodel's plug-in id is the legacy project");
	}

	@Test
	void splitRetargetsTheFrozenGenmodelPluginIdAndComplianceSoCodegenWritesTheLegacyBundleIdentity(
			@TempDir Path root) throws Exception {
		// An EMF-sample-shaped living genmodel: it already carries modelPluginID (the living bundle) and an old
		// complianceLevel (5.0 -> J2SE-1.5). Without retargeting, codegen would stamp those onto the frozen
		// LEGACY bundle — the reported bug (legacy BSN == living, EE == J2SE-1.5).
		String livingGenmodel =
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\"\n"
				+ "    modelDirectory=\"/widget-model/src/main/java\" modelName=\"Library\"\n"
				+ "    modelPluginID=\"com.acme.widget\" complianceLevel=\"5.0\">\n"
				+ "  <genPackages prefix=\"Library\" basePackage=\"com.acme.model\" ecorePackage=\"library.ecore#/\"/>\n"
				+ "</genmodel:GenModel>\n";
		Path living = root.resolve("widget-model/src/main/resources/model/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		Path genmodel = living.getParent().resolve("library.genmodel");
		Files.write(genmodel, livingGenmodel.getBytes(StandardCharsets.UTF_8));
		Path legacyModelDir = root.resolve("widget-legacy/src/main/resources/model");

		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("Library").setNewVersion("2.4.0").setBasePackage("com.acme.model")
				.setLivingEcore(living).setLivingGenmodel(genmodel)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(root.resolve("widget-migration/src/main/java"))
				.setFrozenGenmodelModelDirectory("/widget-legacy/src/main/java")
				.setFrozenGenmodelComplianceLevel("17.0");

		FreezeAndBumpEngine.run(spec);

		String frozen = read(legacyModelDir.resolve("www.humanfactor.com/Library/2.3.0/library.genmodel"));
		// modelPluginID replaced (living -> legacy) so codegen writes the legacy Bundle-SymbolicName...
		assertTrue(frozen.contains("modelPluginID=\"widget-legacy\""), "plug-in id retargeted to the legacy project");
		assertFalse(frozen.contains("modelPluginID=\"com.acme.widget\""), "the living plug-in id is gone");
		// ...and compliance bumped (5.0 -> 17.0) so the generated bundle's EE is JavaSE-17, not J2SE-1.5.
		assertTrue(frozen.contains("complianceLevel=\"17.0\""), "compliance bumped to 17.0");
		assertFalse(frozen.contains("complianceLevel=\"5.0\""), "the stale 5.0 compliance is gone");
		// The living tip keeps its own identity (only the frozen copy is retargeted).
		assertTrue(read(genmodel).contains("modelPluginID=\"com.acme.widget\""), "the living genmodel is untouched");
	}

	@Test
	void splitKeepsAFrozenGenmodelUnretargetedWhenNoLegacyDirectoryIsGiven(@TempDir Path root) throws Exception {
		// The single-project default: without frozenGenmodelModelDirectory the copied genmodel is untouched,
		// so the frozen types generate beside the living ones (the pre-split behaviour).
		Path living = root.resolve("living/library.ecore");
		Files.createDirectories(living.getParent());
		Files.write(living, LIVING_ECORE.getBytes(StandardCharsets.UTF_8));
		Path genmodel = living.getParent().resolve("library.genmodel");
		Files.write(genmodel, LIVING_GENMODEL.getBytes(StandardCharsets.UTF_8));

		FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
				.setModelName("Library").setNewVersion("2.4.0").setBasePackage("com.acme.model")
				.setLivingEcore(living).setLivingGenmodel(genmodel)
				.setModelDirectory(root.resolve("corpus")).setOutputDirectory(root.resolve("java"));

		FreezeAndBumpEngine.run(spec);

		String frozenGenmodel = read(root.resolve("corpus/www.humanfactor.com/Library/2.3.0/library.genmodel"));
		assertTrue(frozenGenmodel.contains("modelDirectory=\"/widget-model/src/main/java\""),
				"with no legacy directory the frozen genmodel's modelDirectory is left as copied");
	}

	private static String read(Path p) throws IOException {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}
}
