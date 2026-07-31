package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.ModelVersion;
import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineageIdentity;
import com.humanfactor.emf.tools.model.LineageImporter;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;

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
	void preservesAHandNamedMigratorClassInsteadOfRewritingItToTheConvention() throws Exception {
		// A migration bundle whose migrator was named by hand (not <MigBase>.migrator.<Model>MigratorV<src>).
		// A convention-only model would rewrite it on the next reconcile; the importer must round-trip it verbatim.
		String migration = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "    <migrator migrator=\"org.legacy.handwritten.UpgradeOneToTwo\""
				+ " source-package-uri=\"" + NS + "1.0.0\" target-package-uri=\"" + NS + "2.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + NS + "2.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "2.0.0\" location=\"extlibrary.evolution\"/>\n  </extension>\n</plugin>\n";

		Lineage l = LineageImporter.fromSplit(LineageIdentity.builder().modelName("EXTLibrary").build(),
				living, "", migration);

		// The step carries the hand-written class verbatim, and the MIGRATION projection re-declares it unchanged.
		assertEquals("org.legacy.handwritten.UpgradeOneToTwo", l.migratorClassFqn(l.steps().get(0)),
				"a hand-named migrator class is preserved, not rewritten to the convention");
		assertEquals("org.legacy.handwritten.UpgradeOneToTwo",
				l.pluginXmlModel(Role.MIGRATION).migrators().get(0).migratorClass());
		// import ∘ project is the identity on the migrators.
		assertEquals(PluginXmlModel.parse(migration).migrators(), l.pluginXmlModel(Role.MIGRATION).migrators());
	}

	@Test
	void keepsAConventionNamedMigratorDerivationDrivenSoItStillReHomes() throws Exception {
		// A convention-named migrator is NOT pinned (no override), so a later toSplit re-homes it.
		String migration = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "    <migrator migrator=\"org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0\""
				+ " source-package-uri=\"" + NS + "1.0.0\" target-package-uri=\"" + NS + "2.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + NS + "2.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "2.0.0\" location=\"extlibrary.evolution\"/>\n  </extension>\n</plugin>\n";

		Lineage l = LineageImporter.fromSplit(LineageIdentity.builder().modelName("EXTLibrary")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration").build(), living, "", migration);
		assertNull(l.steps().get(0).migratorClass(), "a convention-named migrator carries no explicit override");
		// Re-homing under a new migration package re-derives the class (the override would have pinned it).
		Lineage rehomed = l.toSplit("com.acme.migration");
		assertEquals("com.acme.migration.migrator.EXTLibraryMigratorV1_0_0",
				rehomed.pluginXmlModel(Role.MIGRATION).migrators().get(0).migratorClass(),
				"a convention migrator re-homes to the new migration package");
	}

	// ---- corpus-aware construction: the filesystem is the authority for frozen versions --------------

	/**
	 * The "no v1.0.0 descriptor" gap. A version frozen while the model was still a single project leaves a
	 * corpus directory but NO {@code dynamic_package}; after a later split it travels with the corpus while
	 * remaining absent from every {@code plugin.xml}. A plugin.xml-only import misses it; the corpus-aware
	 * {@code fromSplit} merges it back as a frozen version and the LEGACY projection then declares it.
	 */
	@Test
	void corpusMergesAFrozenVersionThatNoPluginXmlDeclares(@TempDir Path root) throws Exception {
		Path corpus = root.resolve("model");
		// The legacy corpus holds the pre-split frozen 1.0.0 snapshot (dynamic — no sibling genmodel).
		w(corpus.resolve("library/extlibrary.ecore/1.0.0/extlibrary.ecore"), ecore("extlibrary100", "1.0.0"));
		// The living bundle only knows the generated tip @3.0.0 + terminal; the migration bundle the migrator.
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + NS + "3.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "3.0.0\" location=\"extlibrary.evolution\"/>\n  </extension>\n</plugin>\n";
		String migration = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "    <migrator migrator=\"org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0\""
				+ " source-package-uri=\"" + NS + "1.0.0\" target-package-uri=\"" + NS + "3.0.0\"/>\n  </extension>\n</plugin>\n";

		// Plugin.xml-only import (legacy bundle empty) misses 1.0.0 entirely — only the tip survives.
		Lineage withoutCorpus = LineageImporter.fromSplit(living, "", migration);
		assertFalse(withoutCorpus.versions().stream().anyMatch(v -> v.number().toString().equals("1.0.0")),
				"a plugin.xml-only import cannot see the undeclared corpus snapshot");

		// Corpus-aware import recovers 1.0.0 as a frozen dynamic version at its on-disk location.
		Lineage withCorpus = LineageImporter.fromSplit(LineageIdentity.NONE, living, "", migration, corpus);
		ModelVersion frozen = find(withCorpus, "1.0.0");
		assertEquals(Kind.DYNAMIC, frozen.kind());
		assertEquals(Status.FROZEN, frozen.status());
		// LEGACY now declares it — at exactly the corpus disk location the projection derives.
		DynamicPackage declared = withCorpus.pluginXmlModel(Role.LEGACY).dynamicPackages().stream()
				.filter(d -> d.nsUri().equals(NS + "1.0.0")).findFirst().orElseThrow();
		assertEquals("model/library/extlibrary.ecore/1.0.0/extlibrary.ecore", declared.location(),
				"the projected location matches where the snapshot ships in the corpus");
		assertEquals("EXTLibrary-1.0.0", declared.extensionId());
	}

	/** A corpus snapshot with a sibling {@code .genmodel} is generated-frozen — merged as a generated_package. */
	@Test
	void corpusRecognisesAGeneratedFrozenSnapshotByItsSiblingGenmodel(@TempDir Path root) throws Exception {
		Path corpus = root.resolve("model");
		w(corpus.resolve("library/extlibrary.ecore/1.0.0/extlibrary.ecore"), ecore("extlibrary100", "1.0.0"));
		w(corpus.resolve("library/extlibrary.ecore/1.0.0/extlibrary.genmodel"),
				"<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\"/>\n");
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + NS + "3.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "3.0.0\" location=\"extlibrary.evolution\"/>\n  </extension>\n</plugin>\n";

		Lineage l = LineageImporter.fromSplit(LineageIdentity.NONE, living, "", "", corpus);
		ModelVersion frozen = find(l, "1.0.0");
		assertEquals(Kind.GENERATED, frozen.kind(), "a sibling genmodel marks the snapshot generated-frozen");
		// LEGACY declares it as a generated_package with the version-stamped class the projection derives.
		assertTrue(l.pluginXmlModel(Role.LEGACY).generatedPackages().stream()
				.anyMatch(g -> g.nsUri().equals(NS + "1.0.0")
						&& g.className().equals("org.eclipse.emf.examples.extlibrary100.ExtlibraryPackage")),
				"legacy carries generated_package@1.0.0 with the version-stamped class");
	}

	/** A declaration in the plugin.xml is authoritative over the corpus for a version present in both. */
	@Test
	void aDeclaredVersionIsNotDuplicatedByTheCorpusMerge(@TempDir Path root) throws Exception {
		Path corpus = root.resolve("model");
		w(corpus.resolve("library/extlibrary.ecore/1.0.0/extlibrary.ecore"), ecore("extlibrary100", "1.0.0"));
		String legacy = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\" uri=\"" + NS + "1.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		String living = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"" + NS + "3.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"" + NS + "3.0.0\" location=\"extlibrary.evolution\"/>\n  </extension>\n</plugin>\n";

		Lineage l = LineageImporter.fromSplit(LineageIdentity.NONE, living, legacy, "", corpus);
		assertEquals(1, l.versions().stream().filter(v -> v.number().toString().equals("1.0.0")).count(),
				"the version declared in plugin.xml is not added a second time by the corpus");
		assertEquals(2, l.versions().size(), "just the frozen 1.0.0 and the living tip 3.0.0");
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

	private static ModelVersion find(Lineage l, String version) {
		for (ModelVersion v : l.versions()) {
			if (v.number().toString().equals(version)) {
				return v;
			}
		}
		throw new AssertionError("no version " + version);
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
