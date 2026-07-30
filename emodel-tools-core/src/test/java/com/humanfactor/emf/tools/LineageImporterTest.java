package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.tools.Lineage.Kind;
import com.humanfactor.emf.tools.Lineage.Role;
import com.humanfactor.emf.tools.Lineage.Status;
import com.humanfactor.emf.tools.Lineage.Topology;

/**
 * The importer is the inverse of {@link Lineage#pluginXmlModel}. The round-trip tests project a lineage to
 * its bundle {@code plugin.xml}s, render them, import them back, and assert the reconstructed lineage
 * re-projects the same registrations — proving import ∘ project = identity on the registrations. A direct
 * test imports a hand-written brown-field {@code plugin.xml} and checks the recovered identity.
 */
class LineageImporterTest {

	private static final String P = "http:///org/eclipse/emf/examples/library";
	private static final String NS = P + "/extlibrary.ecore/";

	private static Lineage.Builder extlibrarySplit() throws Exception {
		return Lineage.builder()
				.base(P).segment("extlibrary.ecore").modelName("EXTLibrary")
				.basePackage("org.eclipse.emf.examples")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration")
				.rootPackageName("extlibrary").genPackagePrefix("Extlibrary").fileBaseName("extlibrary")
				.topology(Topology.SPLIT)
				.step("1.0.0", "2.0.0").step("2.0.0", "3.0.0");
	}

	/** Asserts import(render(project(role))) re-projects the same registrations as the original for every role. */
	private static void assertSplitRoundTrips(Lineage original) throws Exception {
		String living = PluginXmlRenderer.render(original.pluginXmlModel(Role.LIVING));
		String legacy = PluginXmlRenderer.render(original.pluginXmlModel(Role.LEGACY));
		String migration = PluginXmlRenderer.render(original.pluginXmlModel(Role.MIGRATION));

		Lineage imported = LineageImporter.fromSplit(living, legacy, migration);
		for (Role role : new Role[] { Role.LIVING, Role.LEGACY, Role.MIGRATION }) {
			assertEquals(original.pluginXmlModel(role), imported.pluginXmlModel(role),
					"re-projected " + role + " bundle matches the original");
		}
	}

	@Test
	void roundTripsADynamicFrozenGeneratedTipSplit() throws Exception {
		assertSplitRoundTrips(extlibrarySplit()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING).build());
	}

	@Test
	void roundTripsAGeneratedFrozenSplit() throws Exception {
		assertSplitRoundTrips(extlibrarySplit()
				.version("1.0.0", Kind.GENERATED, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING).build());
	}

	@Test
	void roundTripsASingleProjectModel() throws Exception {
		Lineage original = Lineage.builder()
				.base("http://acme.com").segment("Widget").modelName("Widget").basePackage("com.acme.model")
				.rootPackageName("widget").genPackagePrefix("Widget").fileBaseName("widget")
				.topology(Topology.SINGLE_PROJECT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();

		String pluginXml = PluginXmlRenderer.render(original.pluginXmlModel(Role.MODEL));
		Lineage imported = LineageImporter.fromSingleProject(pluginXml);
		assertEquals(original.pluginXmlModel(Role.MODEL), imported.pluginXmlModel(Role.MODEL),
				"the single-project bundle re-projects identically");
	}

	// ---- direct import of a hand-written brownfield plugin.xml -----------------------------------------

	@Test
	void recoversIdentityFromAHandWrittenBrownfieldPluginXml() throws Exception {
		// The living bundle from the extlibrary split (generated tip @3.0.0 + terminal), hand-written with
		// attributes in a non-canonical order — the importer reads by name, not position.
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\" uri=\"" + NS + "3.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "3.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n";
		String legacy = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\" uri=\"" + NS + "1.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
				+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "1.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		String migration = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "    <migrator migrator=\"org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0\""
				+ " source-package-uri=\"" + NS + "1.0.0\" target-package-uri=\"" + NS + "3.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";

		Lineage l = LineageImporter.fromSplit(living, legacy, migration);

		assertEquals(Topology.SPLIT, l.topology());
		assertEquals("library", l.host());
		// Identity recovered from the registrations.
		Lineage.ModelVersion tip = l.livingVersion();
		assertEquals("3.0.0", tip.number().toString());
		assertEquals(Kind.GENERATED, tip.kind());
		assertEquals("org.eclipse.emf.examples.extlibrary.ExtlibraryPackage", l.generatedClassFqn(tip));
		assertEquals("extlibrary.evolution", l.evolutionLocation());
		assertEquals("EXTLibrary-1.0.0", l.dynamicExtensionId(l.versions().get(0)));
		assertEquals("org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0",
				l.migratorClassFqn(l.steps().get(0)));
		// The frozen 1.0.0 is dynamic; the step is 1.0.0 -> 3.0.0.
		assertEquals(Kind.DYNAMIC, l.versions().get(0).kind());
		assertEquals(Status.FROZEN, l.versions().get(0).status());
		assertEquals(1, l.steps().size());
	}

	@Test
	void importRejectsAPluginXmlWithNoDeclarationsAtAll() {
		// No packages AND no terminal — nothing to reconstruct from.
		assertThrows(ScaffoldException.class, () -> LineageImporter.fromSingleProject(
				"<?xml version=\"1.0\"?>\n<plugin>\n</plugin>\n"));
	}

	@Test
	void importsATerminalOnlyLivingBundleAsANoneKindTip() throws Exception {
		// A living bundle with ONLY an emodel_evolution terminal — no generated_package/dynamic_package for the
		// tip (its EPackage discovered by the scan). This shape previously threw; it is now modelled as a
		// NONE-kind living version and round-trips to just the terminal.
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "3.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n";
		Lineage l = LineageImporter.fromSingleProject(LineageIdentity.builder().modelName("EXTLibrary").build(), living);

		assertEquals("3.0.0", l.livingVersion().number().toString());
		assertEquals(Kind.NONE, l.livingVersion().kind(), "a terminal-only tip has no package kind");
		PluginXmlModel projected = l.pluginXmlModel(Role.MODEL);
		assertTrue(projected.generatedPackages().isEmpty() && projected.dynamicPackages().isEmpty(),
				"a NONE tip projects no package");
		assertEquals(NS + "3.0.0", projected.terminal().nsUri(), "only the terminal");
		assertEquals(projected, PluginXmlModel.parse(PluginXmlRenderer.render(projected)), "round-trips");
	}

	@Test
	void aTerminalAtTheTipCoexistsWithFrozenPackageVersions() throws Exception {
		// terminal@3.0.0 (no package) + a frozen dynamic 1.0.0: the tip is NONE-living, 1.0.0 is dynamic-frozen.
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\" uri=\"" + NS + "1.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "3.0.0\" location=\"extlibrary.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n";
		Lineage l = LineageImporter.fromSingleProject(LineageIdentity.builder().modelName("EXTLibrary").build(), xml);
		assertEquals(2, l.versions().size());
		assertEquals(Kind.NONE, l.livingVersion().kind());
		assertEquals("3.0.0", l.livingVersion().number().toString());
	}

	// ---- identity-from-spec: supply the facts a bundle cannot yield ----------------------------------

	/** A living bundle with ONLY a generated tip — no dynamic id, no migrator, no terminal — so the model name
	 *  cannot be recovered from it. This is the exact shape that blocked driving the engine from the model. */
	private static final String TIP_ONLY_LIVING = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
			+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
			+ "    <package uri=\"http://acme.com/Widget/2.0.0\" class=\"com.acme.model.widget.WidgetPackage\""
			+ " genModel=\"model/widget.genmodel\"/>\n"
			+ "  </extension>\n</plugin>\n";

	@Test
	void importWithoutIdentityCannotRecoverTheModelNameFromATipOnlyBundle() {
		assertThrows(ScaffoldException.class, () -> LineageImporter.fromSingleProject(TIP_ONLY_LIVING),
				"a generated tip alone yields no case-sensitive model name");
	}

	@Test
	void suppliedIdentityLetsTheModelNamelessBundleImport() throws Exception {
		Lineage l = LineageImporter.fromSingleProject(
				LineageIdentity.builder().modelName("Widget").build(), TIP_ONLY_LIVING);
		assertEquals("2.0.0", l.livingVersion().number().toString());
		assertEquals(Kind.GENERATED, l.livingVersion().kind());
		// modelName came from the caller; basePackage/root/prefix were still recovered from the tip's class.
		assertEquals("com.acme.model.widget.WidgetPackage", l.generatedClassFqn(l.livingVersion()));
		assertEquals("Widget-2.0.0", l.dynamicExtensionId(l.livingVersion()), "the supplied (case-correct) model name is used");
	}

	@Test
	void suppliedIdentityOverridesEvenARecoverableFact() throws Exception {
		// The bundle CAN yield "EXTLibrary" from its dynamic id, but the caller's identity wins.
		String legacy = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\" uri=\"" + NS + "1.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		Lineage l = LineageImporter.fromSingleProject(
				LineageIdentity.builder().modelName("Renamed").build(), legacy);
		assertEquals("Renamed-1.0.0", l.dynamicExtensionId(l.versions().get(0)), "the caller's model name overrides the recovered one");
	}

	@Test
	void importWithIdentityStillRoundTripsAConsistentProject() throws Exception {
		// Supplying the same identity the project already implies must not change the reconstruction.
		Lineage original = Lineage.builder()
				.base("http://acme.com").segment("Widget").modelName("Widget").basePackage("com.acme.model")
				.rootPackageName("widget").genPackagePrefix("Widget").fileBaseName("widget")
				.topology(Topology.SINGLE_PROJECT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();
		String xml = PluginXmlRenderer.render(original.pluginXmlModel(Role.MODEL));
		Lineage imported = LineageImporter.fromSingleProject(
				LineageIdentity.builder().modelName("Widget").basePackage("com.acme.model").build(), xml);
		assertEquals(original.pluginXmlModel(Role.MODEL), imported.pluginXmlModel(Role.MODEL));
	}

	@Test
	void aTerminalLessImportPromotesTheHighestVersionToLiving() throws Exception {
		// Two dynamic versions at versioned corpus locations, no terminal — the highest becomes the tip.
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension id=\"Widget-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource location=\"model/acme.com/Widget/1.0.0/widget.ecore\" uri=\"http://acme.com/Widget/1.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension id=\"Widget-2.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource location=\"model/acme.com/Widget/2.0.0/widget.ecore\" uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		Lineage l = LineageImporter.fromSingleProject(xml);
		assertEquals("2.0.0", l.livingVersion().number().toString(), "the highest version is the tip when no terminal");
		assertTrue(l.versions().size() == 2);
	}
}
