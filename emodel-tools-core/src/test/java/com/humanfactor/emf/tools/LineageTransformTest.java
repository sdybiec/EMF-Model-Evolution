package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.ModelVersion;
import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.Migrator;
import com.humanfactor.emf.tools.model.PluginXmlModel.Terminal;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineageImporter;
import com.humanfactor.emf.tools.model.PluginXmlDiff;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;

/**
 * The operations as pure model transforms. {@code bump} is grounded transitively: it produces the exact
 * version set whose projection {@link LineageTest} already proved equals the real pipeline's bundles, so
 * {@code bump ∘ pluginXmlModel = reality}. A drift test then shows a bump <em>drives</em> the per-bundle
 * {@code plugin.xml} change (via {@link PluginXmlDiff}) — the freeze's effect computed from the model.
 */
class LineageTransformTest {

	private static final String P = "http:///org/eclipse/emf/examples/library";
	private static final String NS = P + "/extlibrary.ecore/";

	/** The extlibrary split BEFORE a freeze(2.0.0 -> 3.0.0): living generated 2.0.0, one frozen dynamic 1.0.0. */
	private static Lineage beforeFreeze() throws Exception {
		return Lineage.builder()
				.base(P).segment("extlibrary.ecore").modelName("EXTLibrary")
				.basePackage("org.eclipse.emf.examples")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration")
				.rootPackageName("extlibrary").genPackagePrefix("Extlibrary").fileBaseName("extlibrary")
				.topology(Topology.SPLIT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();
	}

	// ---- bump: the version set + steps ----------------------------------------------------------------

	@Test
	void bumpFreezesTheTipAddsANewLivingVersionAndRecordsAStep() throws Exception {
		Lineage after = beforeFreeze().bump("3.0.0", Kind.DYNAMIC);

		assertEquals(3, after.versions().size());
		assertEquals(new ModelVersion(Version.parse("2.0.0"), Kind.DYNAMIC, Status.FROZEN),
				find(after, "2.0.0"), "the outgoing tip is frozen as dynamic (dynamic-frozen choice)");
		assertEquals(new ModelVersion(Version.parse("3.0.0"), Kind.GENERATED, Status.LIVING),
				after.livingVersion(), "the new tip is the living version, keeping the model's generated kind");
		assertEquals(2, after.steps().size());
		assertEquals(Version.parse("3.0.0"), after.steps().get(1).target(), "a step to the new tip was recorded");
	}

	@Test
	void generatedFrozenBumpFreezesTheOutgoingTipAsGenerated() throws Exception {
		Lineage after = beforeFreeze().bump("3.0.0", Kind.GENERATED);
		assertEquals(Kind.GENERATED, find(after, "2.0.0").kind(), "the outgoing tip is frozen as generated");
		// LEGACY then declares the outgoing version as a generated_package (its version-stamped class).
		assertTrue(after.pluginXmlModel(Role.LEGACY).generatedPackages().stream()
				.anyMatch(g -> g.nsUri().equals(NS + "2.0.0")
						&& g.className().equals("org.eclipse.emf.examples.extlibrary200.ExtlibraryPackage")),
				"legacy carries generated_package@2.0.0 with the version-stamped class");
	}

	// ---- bump ∘ project = reality (the projections match LineageTest's validated split bundles) --------

	@Test
	void bumpingProjectsTheSameBundlesTheRealPipelineEmits() throws Exception {
		Lineage after = beforeFreeze().bump("3.0.0", Kind.DYNAMIC);

		assertEquals(new PluginXmlModel(
				List.of(new GeneratedPackage(NS + "3.0.0",
						"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage", "model/extlibrary.genmodel")),
				List.of(), List.of(),
				new Terminal("extlibrary.evolution", NS + "3.0.0")),
				after.pluginXmlModel(Role.LIVING));

		assertEquals(new PluginXmlModel(List.of(),
				List.of(new DynamicPackage("EXTLibrary-1.0.0", "model/library/extlibrary.ecore/1.0.0/extlibrary.ecore", NS + "1.0.0"),
						new DynamicPackage("EXTLibrary-2.0.0", "model/library/extlibrary.ecore/2.0.0/extlibrary.ecore", NS + "2.0.0")),
				List.of(), null),
				after.pluginXmlModel(Role.LEGACY));

		assertEquals(new PluginXmlModel(List.of(), List.of(),
				List.of(new Migrator("org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0", NS + "1.0.0", NS + "2.0.0"),
						new Migrator("org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV2_0_0", NS + "2.0.0", NS + "3.0.0")),
				null),
				after.pluginXmlModel(Role.MIGRATION));
	}

	// ---- a bump DRIVES the per-bundle plugin.xml change -----------------------------------------------

	@Test
	void aBumpDrivesTheThreeBundlePluginXmlChanges() throws Exception {
		Lineage before = beforeFreeze();
		Lineage after = before.bump("3.0.0", Kind.DYNAMIC);

		// LEGACY: the newly-frozen outgoing version is added as a dynamic_package.
		PluginXmlDiff legacy = PluginXmlDiff.between(before.pluginXmlModel(Role.LEGACY), after.pluginXmlModel(Role.LEGACY));
		assertEquals(1, legacy.addedDynamic().size());
		assertEquals(NS + "2.0.0", legacy.addedDynamic().get(0).nsUri());

		// LIVING: the generated tip and the terminal both advance to the new version.
		PluginXmlDiff living = PluginXmlDiff.between(before.pluginXmlModel(Role.LIVING), after.pluginXmlModel(Role.LIVING));
		assertTrue(living.terminalChanged(), "the terminal advances");
		assertEquals(NS + "3.0.0", living.addedGenerated().get(0).nsUri());
		assertEquals(NS + "2.0.0", living.removedGenerated().get(0).nsUri());

		// MIGRATION: the new step's migrator is added.
		PluginXmlDiff migration = PluginXmlDiff.between(before.pluginXmlModel(Role.MIGRATION), after.pluginXmlModel(Role.MIGRATION));
		assertEquals(1, migration.addedMigrators().size());
		assertEquals(NS + "3.0.0", migration.addedMigrators().get(0).targetPackageUri());
	}

	// ---- toSplit: a topology transform that redistributes registrations -------------------------------

	@Test
	void toSplitFlipsTheTopologyAndRedistributesRegistrationsAcrossBundles() throws Exception {
		Lineage single = Lineage.builder()
				.base("http://acme.com").segment("Widget").modelName("Widget").basePackage("com.acme.model")
				.rootPackageName("widget").genPackagePrefix("Widget").fileBaseName("widget")
				.topology(Topology.SINGLE_PROJECT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();

		Lineage split = single.toSplit("com.acme.model.migration");
		assertEquals(Topology.SPLIT, split.topology());
		// The tip goes to LIVING, the frozen version to LEGACY, the migrator to MIGRATION (re-homed).
		assertEquals(1, split.pluginXmlModel(Role.LIVING).generatedPackages().size());
		assertTrue(split.pluginXmlModel(Role.LIVING).dynamicPackages().isEmpty());
		assertEquals(1, split.pluginXmlModel(Role.LEGACY).dynamicPackages().size());
		assertEquals("com.acme.model.migration.migrator.WidgetMigratorV1_0_0",
				split.pluginXmlModel(Role.MIGRATION).migrators().get(0).migratorClass(),
				"the migrator is re-homed under the migration package");
	}

	// ---- the definitive grounding: bump == what the REAL FreezeAndBumpEngine does ---------------------

	@Test
	void bumpMatchesWhatTheRealFreezeAndBumpEngineProduces(@TempDir Path root) throws Exception {
		// Lay down the exact pre-freeze split on disk (matching beforeFreeze()): living generated tip 2.0.0,
		// legacy frozen dynamic 1.0.0, migration migrator 1.0.0 -> 2.0.0.
		Path living = root.resolve("living");
		Path legacy = root.resolve("legacy");
		Path migration = root.resolve("migration");
		w(living.resolve("model/extlibrary.ecore"), ecore("extlibrary", "2.0.0"));
		w(living.resolve("model/extlibrary.genmodel"), "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\"/>\n");
		w(living.resolve("plugin.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"" + NS + "2.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"extlibrary.evolution\" uri=\"" + NS + "2.0.0\"/>\n   </extension>\n</plugin>\n");
		w(legacy.resolve("model/library/extlibrary.ecore/1.0.0/extlibrary.ecore"), ecore("extlibrary100", "1.0.0"));
		w(legacy.resolve("plugin.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "      <resource location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\" uri=\"" + NS + "1.0.0\"/>\n"
				+ "   </extension>\n   <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
				+ "      <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "1.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n");
		w(migration.resolve("plugin.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "      <migrator migrator=\"org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0\""
				+ " source-package-uri=\"" + NS + "1.0.0\" target-package-uri=\"" + NS + "2.0.0\"/>\n   </extension>\n</plugin>\n");

		// Sanity: the on-disk pre-state imports to the same model beforeFreeze() describes.
		Lineage importedBefore = LineageImporter.fromSplit(read(living.resolve("plugin.xml")),
				read(legacy.resolve("plugin.xml")), read(migration.resolve("plugin.xml")));
		for (Role r : new Role[] { Role.LIVING, Role.LEGACY, Role.MIGRATION }) {
			assertEquals(beforeFreeze().pluginXmlModel(r), importedBefore.pluginXmlModel(r), "pre-state " + r);
		}

		// Run the REAL engine: freeze 2.0.0 -> 3.0.0, dynamic-frozen (no genmodel frozen), split.
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec().setModelName("EXTLibrary").setNewVersion("3.0.0")
				.setBasePackage("org.eclipse.emf.examples")
				.setMigrationBasePackage("org.eclipse.emf.examples.library.migration")
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living.resolve("model/extlibrary.ecore"))
				.setModelDirectory(legacy.resolve("model")).setOutputDirectory(migration.resolve("src"))
				.setPluginXml(living.resolve("plugin.xml"))
				.setLegacyPluginXml(legacy.resolve("plugin.xml"))
				.setMigrationPluginXml(migration.resolve("plugin.xml")));

		// Import the engine's actual output and assert it equals the pure bump transform, bundle for bundle.
		Lineage importedAfter = LineageImporter.fromSplit(read(living.resolve("plugin.xml")),
				read(legacy.resolve("plugin.xml")), read(migration.resolve("plugin.xml")));
		Lineage bumped = beforeFreeze().bump("3.0.0", Kind.DYNAMIC);
		for (Role r : new Role[] { Role.LIVING, Role.LEGACY, Role.MIGRATION }) {
			assertEquals(bumped.pluginXmlModel(r), importedAfter.pluginXmlModel(r),
					"the bump transform matches the real engine's " + r + " bundle");
		}
	}

	private static String ecore(String name, String v) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<ecore:EPackage xmi:version=\"2.0\" "
				+ "xmlns:xmi=\"http://www.omg.org/XMI\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
				+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"" + name + "\" nsURI=\"" + NS + v
				+ "\" nsPrefix=\"" + name + "\">\n  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\"/>\n</ecore:EPackage>\n";
	}

	private static void w(Path f, String c) throws Exception {
		Files.createDirectories(f.getParent());
		Files.write(f, c.getBytes(StandardCharsets.UTF_8));
	}

	private static String read(Path f) throws Exception {
		return new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
	}

	// ---- validation ----------------------------------------------------------------------------------

	@Test
	void bumpRejectsANonIncreasingVersion() throws Exception {
		assertThrows(ScaffoldException.class, () -> beforeFreeze().bump("2.0.0", Kind.DYNAMIC));
		assertThrows(ScaffoldException.class, () -> beforeFreeze().bump("1.5.0", Kind.DYNAMIC));
	}

	@Test
	void bumpRejectsWhenThereIsNoLivingVersion() throws Exception {
		Lineage frozenOnly = Lineage.builder()
				.base("http://acme.com").segment("Widget").modelName("Widget").basePackage("com.acme.model")
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN).build();
		assertThrows(ScaffoldException.class, () -> frozenOnly.bump("2.0.0", Kind.DYNAMIC));
	}

	private static ModelVersion find(Lineage l, String version) {
		for (ModelVersion v : l.versions()) {
			if (v.number().toString().equals(version)) {
				return v;
			}
		}
		throw new AssertionError("no version " + version);
	}
}
