package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;

/**
 * The living/legacy/migration split ships {@code plugin.xml} so its built bundles are discoverable by the
 * framework's standalone classpath scan (not only the Eclipse platform registry): the scaffold declares the
 * living tip's {@code dynamic_package}, and freeze-and-bump advances it while registering the frozen version
 * in the legacy bundle and the migrator in the migration bundle.
 */
public class SplitPluginXmlWiringTest {

	private static EModelProjectSpec splitSpec() {
		return new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo")
				.setGenerated(false).setSplit(true)
				.setPackaging(EModelProjectSpec.PackagingStyle.TYCHO).setFrameworkP2Repo("file:/tmp/fake-p2");
	}

	private static String read(Path p) throws Exception {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	@Test
	void scaffoldShipsLivingTipPluginXmlAndEmptyLegacyMigration(@TempDir Path root) throws Exception {
		Path reactor = root.resolve("reactor");
		ProjectScaffold.generate(splitSpec(), reactor);

		String living = read(reactor.resolve("model/src/main/resources/plugin.xml"));
		// The living bundle declares the tip's dynamic_package at the flat ecore location.
		assertTrue(living.contains("point=\"org.eclipse.emf.ecore.dynamic_package\""), "living has a dynamic_package");
		assertTrue(living.contains("location=\"model/demo.ecore\""), "living declares the flat tip ecore location");
		assertTrue(living.contains("uri=\"http://example.com/Demo/1.0.0\""), "living declares the tip nsURI");
		assertTrue(living.contains("contentTypeIdentifier=\"http://example.com/Demo/1.0.0\""),
				"living registers a content_parser for the tip");

		// Legacy + migration ship an (empty) plugin.xml for freeze-and-bump to fill in.
		assertTrue(read(reactor.resolve("legacy/src/main/resources/plugin.xml")).contains("<plugin>"),
				"legacy ships an (empty) plugin.xml");
		assertTrue(read(reactor.resolve("migration/src/main/resources/plugin.xml")).contains("<plugin>"),
				"migration ships an (empty) plugin.xml");
	}

	@Test
	void freezeAndBumpAdvancesLivingAndRegistersFrozenVersionAndMigrator(@TempDir Path root) throws Exception {
		Path reactor = root.resolve("reactor");
		ProjectScaffold.generate(splitSpec(), reactor);

		Path modelModule = reactor.resolve("model");
		Path livingEcore = modelModule.resolve("src/main/resources/model/demo.ecore");
		Path legacyModelDir = reactor.resolve("legacy/src/main/resources/model");
		Path migrationOutDir = reactor.resolve("migration/src/main/java");
		Path livingPluginXml = modelModule.resolve("src/main/resources/plugin.xml");
		Path legacyPluginXml = reactor.resolve("legacy/src/main/resources/plugin.xml");
		Path migrationPluginXml = reactor.resolve("migration/src/main/resources/plugin.xml");

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Demo").setNewVersion("1.1.0").setBasePackage("com.example.demo")
				.setLivingEcore(livingEcore)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(migrationOutDir)
				.setPluginXml(livingPluginXml)
				.setLegacyPluginXml(legacyPluginXml)
				.setMigrationPluginXml(migrationPluginXml)
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// Living bundle: the tip declaration moved from 1.0.0 to 1.1.0 (flat location unchanged, one package only).
		String living = read(livingPluginXml);
		assertTrue(living.contains("uri=\"http://example.com/Demo/1.1.0\""), "living tip advanced to 1.1.0:\n" + living);
		assertTrue(living.contains("contentTypeIdentifier=\"http://example.com/Demo/1.1.0\""),
				"living content_parser advanced to 1.1.0");
		assertFalse(living.contains("http://example.com/Demo/1.0.0"),
				"the outgoing version no longer lives in the living bundle:\n" + living);
		assertTrue(living.contains("location=\"model/demo.ecore\""), "living still ships its tip flat");

		// Legacy bundle: the frozen 1.0.0 package is registered at its versioned corpus location.
		String legacy = read(legacyPluginXml);
		assertTrue(legacy.contains("uri=\"http://example.com/Demo/1.0.0\""), "legacy declares the frozen 1.0.0:\n" + legacy);
		assertTrue(legacy.contains("location=\"model/example.com/Demo/1.0.0/demo.ecore\""),
				"legacy points at the frozen ecore's versioned location:\n" + legacy);
		assertTrue(legacy.contains("contentTypeIdentifier=\"http://example.com/Demo/1.0.0\""),
				"legacy registers a content_parser for the frozen version");

		// Migration bundle: the migrator is registered (emodel_migrator), 1.0.0 -> 1.1.0.
		String migration = read(migrationPluginXml);
		assertTrue(migration.contains("com.humanfactor.emf.emodel.emodel_migrator"),
				"migration declares an emodel_migrator extension:\n" + migration);
		assertTrue(migration.contains("source-package-uri=\"http://example.com/Demo/1.0.0\""),
				"the migrator's source is 1.0.0");
		assertTrue(migration.contains("target-package-uri=\"http://example.com/Demo/1.1.0\""),
				"the migrator's target is 1.1.0");
	}

	@Test
	void freezeAndBumpPreservesAHandNamedMigratorAlreadyInTheMigrationBundle(@TempDir Path root) throws Exception {
		Path reactor = root.resolve("reactor");
		ProjectScaffold.generate(splitSpec(), reactor);

		Path modelModule = reactor.resolve("model");
		Path livingEcore = modelModule.resolve("src/main/resources/model/demo.ecore");
		Path legacyModelDir = reactor.resolve("legacy/src/main/resources/model");
		Path migrationOutDir = reactor.resolve("migration/src/main/java");
		Path livingPluginXml = modelModule.resolve("src/main/resources/plugin.xml");
		Path legacyPluginXml = reactor.resolve("legacy/src/main/resources/plugin.xml");
		Path migrationPluginXml = reactor.resolve("migration/src/main/resources/plugin.xml");

		// A migrator declared by hand (not <base>.migrator.DemoMigratorV<src>) — e.g. a legacy 0.9.0 -> 1.0.0 step.
		Files.write(migrationPluginXml, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "      <migrator migrator=\"com.example.demo.legacy.HandRolledUpgrade\""
				+ " source-package-uri=\"http://example.com/Demo/0.9.0\" target-package-uri=\"http://example.com/Demo/1.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n").getBytes(StandardCharsets.UTF_8));

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Demo").setNewVersion("1.1.0").setBasePackage("com.example.demo")
				.setLivingEcore(livingEcore)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(migrationOutDir)
				.setPluginXml(livingPluginXml)
				.setLegacyPluginXml(legacyPluginXml)
				.setMigrationPluginXml(migrationPluginXml)
				.setCopierStyle(CopierStyle.REFLECTIVE));

		String migration = read(migrationPluginXml);
		// The hand-named migrator is preserved verbatim — NOT rewritten to the naming convention (the drift a
		// convention-only reconcile would introduce).
		assertTrue(migration.contains("migrator=\"com.example.demo.legacy.HandRolledUpgrade\""),
				"the hand-named migrator survives the reconcile:\n" + migration);
		assertFalse(migration.contains("DemoMigratorV0_9_0"), "it is not rewritten to the convention:\n" + migration);
		// The new step's migrator is still added, by convention.
		assertTrue(migration.contains("source-package-uri=\"http://example.com/Demo/1.0.0\"")
				&& migration.contains("target-package-uri=\"http://example.com/Demo/1.1.0\""),
				"the new 1.0.0 -> 1.1.0 migrator is added:\n" + migration);
		assertTrue(migration.contains("DemoMigratorV1_0_0"), "the new migrator follows the convention:\n" + migration);
	}

	// ---- native PDE: plugin.xml sits at the bundle root and must be listed in bin.includes to ship --------

	private static EModelProjectSpec pdeSplitSpec() {
		return splitSpec().setPackaging(EModelProjectSpec.PackagingStyle.PDE);
	}

	@Test
	void pdeScaffoldShipsBundleRootPluginXmlListedInBinIncludes(@TempDir Path root) throws Exception {
		EModelProjectSpec spec = pdeSplitSpec();
		Path reactor = root.resolve("reactor");
		ProjectScaffold.generate(spec, reactor);

		Path modelDir = reactor.resolve(ProjectScaffold.moduleDirName(spec, "model"));
		Path legacyDir = reactor.resolve(ProjectScaffold.moduleDirName(spec, "legacy"));
		Path migrationDir = reactor.resolve(ProjectScaffold.moduleDirName(spec, "migration"));

		// plugin.xml sits at the bundle root (not src/main/resources), declaring the tip at its PDE ecore path.
		String living = read(modelDir.resolve("plugin.xml"));
		assertTrue(living.contains("point=\"org.eclipse.emf.ecore.dynamic_package\""), "living has a dynamic_package");
		assertTrue(living.contains("location=\"model/demo.ecore\""), "living declares the flat tip ecore location");
		assertTrue(living.contains("uri=\"http://example.com/Demo/1.0.0\""), "living declares the tip nsURI");

		// Every bundle lists plugin.xml in bin.includes (native PDE has no resources copy, so it ships only if
		// listed) — alongside the model/ corpus already listed by the PDE build.properties template.
		for (Path dir : new Path[] { modelDir, legacyDir, migrationDir }) {
			String buildProps = read(dir.resolve("build.properties"));
			assertTrue(buildProps.contains("plugin.xml"), "bin.includes lists plugin.xml in " + dir + ":\n" + buildProps);
			assertTrue(buildProps.contains("model/"), "bin.includes still lists model/ in " + dir);
		}
	}

	@Test
	void pdeFreezeAndBumpWiresBundleRootSlicesAndKeepsBinIncludes(@TempDir Path root) throws Exception {
		EModelProjectSpec spec = pdeSplitSpec();
		Path reactor = root.resolve("reactor");
		ProjectScaffold.generate(spec, reactor);

		Path modelDir = reactor.resolve(ProjectScaffold.moduleDirName(spec, "model"));
		Path legacyDir = reactor.resolve(ProjectScaffold.moduleDirName(spec, "legacy"));
		Path migrationDir = reactor.resolve(ProjectScaffold.moduleDirName(spec, "migration"));
		Path livingPluginXml = modelDir.resolve("plugin.xml");
		Path legacyPluginXml = legacyDir.resolve("plugin.xml");
		Path migrationPluginXml = migrationDir.resolve("plugin.xml");

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Demo").setNewVersion("1.1.0").setBasePackage("com.example.demo")
				.setMigrationBasePackage(ProjectScaffold.migrationBasePackage(spec))
				.setLivingEcore(modelDir.resolve("model/demo.ecore"))
				.setModelDirectory(legacyDir.resolve("model"))
				.setOutputDirectory(migrationDir.resolve("src"))
				.setPluginXml(livingPluginXml)
				.setLegacyPluginXml(legacyPluginXml)
				.setMigrationPluginXml(migrationPluginXml)
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// Same wiring as Maven/Tycho, but at the bundle root: living -> 1.1.0, legacy declares frozen 1.0.0,
		// migration declares the migrator.
		String living = read(livingPluginXml);
		assertTrue(living.contains("uri=\"http://example.com/Demo/1.1.0\""), "living tip advanced to 1.1.0:\n" + living);
		assertFalse(living.contains("http://example.com/Demo/1.0.0"), "outgoing version left the living bundle");

		String legacy = read(legacyPluginXml);
		assertTrue(legacy.contains("location=\"model/example.com/Demo/1.0.0/demo.ecore\""),
				"legacy points at the frozen ecore's versioned location:\n" + legacy);

		assertTrue(read(migrationPluginXml).contains("com.humanfactor.emf.emodel.emodel_migrator"),
				"migration declares the migrator");

		// bin.includes still lists plugin.xml on every bundle after the wiring (idempotent).
		for (Path dir : new Path[] { modelDir, legacyDir, migrationDir }) {
			assertTrue(read(dir.resolve("build.properties")).contains("plugin.xml"),
					"bin.includes keeps plugin.xml in " + dir);
		}
	}
}
