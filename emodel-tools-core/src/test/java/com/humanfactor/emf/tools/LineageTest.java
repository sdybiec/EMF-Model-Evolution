package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.Migrator;
import com.humanfactor.emf.tools.model.PluginXmlModel.Terminal;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;

/**
 * The canonical lineage model and its projections. The split cases are grounded in the exact brown-field
 * extlibrary scenario the real classpath scan validates in {@code BrownfieldSplitScanDiscoveryTest}, so the
 * derivations here are checked against known-good reality: the per-bundle {@code plugin.xml} the model
 * projects equals what the imperative engines actually emit for that lineage.
 */
class LineageTest {

	private static final String P = "http:///org/eclipse/emf/examples/library";
	private static final String NS = P + "/extlibrary.ecore/"; // + version

	/** The extlibrary brown-field lineage (segment 'extlibrary.ecore' != model 'EXTLibrary'), split. */
	private static Lineage.Builder extlibrarySplit() throws Exception {
		return Lineage.builder()
				.base(P).segment("extlibrary.ecore").modelName("EXTLibrary")
				.basePackage("org.eclipse.emf.examples")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration")
				.rootPackageName("extlibrary").genPackagePrefix("Extlibrary").fileBaseName("extlibrary")
				.topology(Topology.SPLIT)
				.step("1.0.0", "2.0.0").step("2.0.0", "3.0.0");
	}

	// ---- derivations ----------------------------------------------------------------------------------

	@Test
	void derivesIdentityFactsFromTheBrownfieldNsUri() throws Exception {
		Lineage l = extlibrarySplit()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING).build();

		assertEquals("library", l.host(), "authority-less base -> last path segment is the corpus host");
		assertEquals(NS + "3.0.0", l.nsUri(Version.parse("3.0.0")));
		Lineage.ModelVersion tip = l.livingVersion();
		Lineage.ModelVersion frozen = l.versions().get(0);
		// living tip: plain package name + class; frozen: version-stamped.
		assertEquals("extlibrary", l.ecorePackageName(tip));
		assertEquals("extlibrary100", l.ecorePackageName(frozen));
		assertEquals("org.eclipse.emf.examples.extlibrary.ExtlibraryPackage", l.generatedClassFqn(tip));
		assertEquals("org.eclipse.emf.examples.extlibrary100.ExtlibraryPackage", l.generatedClassFqn(frozen));
		// locations: flat for the tip, versioned corpus path for a snapshot.
		assertEquals("model/extlibrary.ecore", l.ecoreLocation(tip));
		assertEquals("model/library/extlibrary.ecore/1.0.0/extlibrary.ecore", l.ecoreLocation(frozen));
		assertEquals("model/extlibrary.genmodel", l.genmodelLocation(tip));
		assertEquals("extlibrary.evolution", l.evolutionLocation());
		assertEquals("EXTLibrary-1.0.0", l.dynamicExtensionId(frozen));
		assertEquals("org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0",
				l.migratorClassFqn(l.steps().get(0)));
	}

	// ---- SPLIT, dynamic-frozen: matches BrownfieldSplitScanDiscoveryTest's known-good bundles -----------

	@Test
	void projectsTheDynamicFrozenSplitBundlesExactlyAsThePipelineEmitsThem() throws Exception {
		Lineage l = extlibrarySplit()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING).build();

		// LIVING: the generated tip + its terminal; NO dynamic_package for the tip.
		assertEquals(new PluginXmlModel(
				List.of(new GeneratedPackage(NS + "3.0.0",
						"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage", "model/extlibrary.genmodel")),
				List.of(), List.of(),
				new Terminal("extlibrary.evolution", NS + "3.0.0")),
				l.pluginXmlModel(Role.LIVING));

		// LEGACY: both frozen versions as dynamic_package, at their versioned corpus locations.
		assertEquals(new PluginXmlModel(List.of(),
				List.of(new DynamicPackage("EXTLibrary-1.0.0", "model/library/extlibrary.ecore/1.0.0/extlibrary.ecore", NS + "1.0.0"),
						new DynamicPackage("EXTLibrary-2.0.0", "model/library/extlibrary.ecore/2.0.0/extlibrary.ecore", NS + "2.0.0")),
				List.of(), null),
				l.pluginXmlModel(Role.LEGACY));

		// MIGRATION: the two migrator steps.
		assertEquals(new PluginXmlModel(List.of(), List.of(),
				List.of(new Migrator("org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0",
								NS + "1.0.0", NS + "2.0.0"),
						new Migrator("org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV2_0_0",
								NS + "2.0.0", NS + "3.0.0")),
				null),
				l.pluginXmlModel(Role.MIGRATION));
	}

	// ---- SPLIT, generated-frozen: matches the generated-frozen scenario's legacy bundle ----------------

	@Test
	void projectsGeneratedFrozenLegacyVersionsAsGeneratedPackages() throws Exception {
		Lineage l = extlibrarySplit()
				.version("1.0.0", Kind.GENERATED, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING).build();

		assertEquals(new PluginXmlModel(
				List.of(new GeneratedPackage(NS + "1.0.0", "org.eclipse.emf.examples.extlibrary100.ExtlibraryPackage",
								"model/library/extlibrary.ecore/1.0.0/extlibrary.genmodel"),
						new GeneratedPackage(NS + "2.0.0", "org.eclipse.emf.examples.extlibrary200.ExtlibraryPackage",
								"model/library/extlibrary.ecore/2.0.0/extlibrary.genmodel")),
				List.of(), List.of(), null),
				l.pluginXmlModel(Role.LEGACY));
		// The generated-frozen legacy carries no dynamic_package.
		assertTrue(l.pluginXmlModel(Role.LEGACY).dynamicPackages().isEmpty());
	}

	// ---- SINGLE_PROJECT: the MODEL bundle owns everything ---------------------------------------------

	@Test
	void projectsASingleProjectModelBundleWithEveryDeclaration() throws Exception {
		Lineage l = Lineage.builder()
				.base("http://acme.com").segment("Widget").modelName("Widget").basePackage("com.acme.model")
				.rootPackageName("widget").genPackagePrefix("Widget").fileBaseName("widget")
				.topology(Topology.SINGLE_PROJECT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();

		PluginXmlModel m = l.pluginXmlModel(Role.MODEL);
		assertEquals(1, m.generatedPackages().size(), "the generated tip");
		assertEquals("com.acme.model.widget.WidgetPackage", m.generatedPackages().get(0).className());
		assertEquals(1, m.dynamicPackages().size(), "the frozen dynamic version");
		assertEquals("Widget-1.0.0", m.dynamicPackages().get(0).extensionId());
		assertEquals(1, m.migrators().size());
		assertEquals("http://acme.com/Widget/2.0.0", m.terminal().nsUri());
		// A split role owns nothing in a single-project lineage.
		assertTrue(l.pluginXmlModel(Role.LEGACY).isEmpty());
	}

	// ---- render: the projection composes with the canonical renderer ----------------------------------

	@Test
	void theProjectionRendersCanonicalPluginXml() throws Exception {
		Lineage l = extlibrarySplit()
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING).build();
		String living = PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING));
		assertTrue(living.contains("<package uri=\"" + NS + "3.0.0\" "
				+ "class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\" genModel=\"model/extlibrary.genmodel\"/>"),
				"canonical generated tip:\n" + living);
		assertTrue(living.contains("<resource location=\"extlibrary.evolution\" uri=\"" + NS + "3.0.0\"/>"),
				"canonical terminal");
		// The projection round-trips through parse (the managed declarations survive rendering).
		assertEquals(l.pluginXmlModel(Role.LIVING), PluginXmlModel.parse(living));
	}

	// ---- validation ----------------------------------------------------------------------------------

	@Test
	void buildRejectsMoreThanOneLivingVersion() {
		assertThrows(ScaffoldException.class, () -> Lineage.builder()
				.base("http://acme.com").segment("Widget").modelName("Widget").basePackage("com.acme.model")
				.version("1.0.0", Kind.GENERATED, Status.LIVING)
				.version("2.0.0", Kind.GENERATED, Status.LIVING).build());
	}

	@Test
	void buildRejectsAMissingIdentity() {
		assertThrows(ScaffoldException.class, () -> Lineage.builder().modelName("Widget")
				.basePackage("com.acme.model").build());
	}
}
