package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.model.PluginXmlModel.DynamicPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.GeneratedPackage;
import com.humanfactor.emf.tools.model.PluginXmlModel.Migrator;
import com.humanfactor.emf.tools.model.PluginXmlModel.Terminal;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;
import com.humanfactor.emf.tools.engine.EvolutionWiringEngine;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;

/**
 * The render-don't-patch projection: {@link PluginXmlModel} + {@link PluginXmlRenderer} produce a canonical
 * {@code plugin.xml} as a pure function of a model, and round-trip any model. The shadow tests prove the
 * pair faithfully captures what the imperative {@code EvolutionWiringEngine} emits — the prerequisite for
 * later swapping the engine's in-place edits for a render.
 */
class PluginXmlProjectionTest {

	private static PluginXmlModel model(List<GeneratedPackage> g, List<DynamicPackage> d, List<Migrator> m, Terminal t) {
		return new PluginXmlModel(g, d, m, t);
	}

	// ---- canonical golden output ----------------------------------------------------------------------

	@Test
	void rendersAGeneratedTipWithTerminalAsCanonicalXml() {
		PluginXmlModel m = model(
				List.of(new GeneratedPackage("http://acme.com/Widget/3.0.0", "com.acme.model.widget.WidgetPackage",
						"model/widget.genmodel")),
				List.of(), List.of(),
				new Terminal("widget.evolution", "http://acme.com/Widget/3.0.0"));

		assertEquals("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"http://acme.com/Widget/3.0.0\" class=\"com.acme.model.widget.WidgetPackage\""
				+ " genModel=\"model/widget.genmodel\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"widget.evolution\" uri=\"http://acme.com/Widget/3.0.0\"/>\n"
				+ "   </extension>\n"
				+ "</plugin>\n", PluginXmlRenderer.render(m));
	}

	@Test
	void rendersEachDynamicPackageWithItsPairedContentParser() {
		PluginXmlModel m = model(List.of(),
				List.of(new DynamicPackage("Widget-1.0.0", "model/acme.com/Widget/1.0.0/widget.ecore",
						"http://acme.com/Widget/1.0.0")),
				List.of(), null);
		String out = PluginXmlRenderer.render(m);
		assertTrue(out.contains("point=\"org.eclipse.emf.ecore.dynamic_package\""), "dynamic_package present");
		assertTrue(out.contains("id=\"Widget-1.0.0\""), "extension id emitted");
		assertTrue(out.contains("contentTypeIdentifier=\"http://acme.com/Widget/1.0.0\""),
				"a content_parser is implied and emitted for the dynamic package");
	}

	// ---- render is a pure, stable, blank-line-free function --------------------------------------------

	@Test
	void renderIsDeterministicAndHasNoBlankLines() {
		PluginXmlModel m = fullModel();
		String a = PluginXmlRenderer.render(m);
		String b = PluginXmlRenderer.render(m);
		assertEquals(a, b, "render is a pure function — identical output for identical input");
		assertFalse(a.contains("\n\n"), "no blank lines (the accumulating-line-feed bug class this retires):\n" + a);
		assertFalse(a.contains("\n \n"), "no whitespace-only lines");
	}

	// ---- round-trip: parse is the inverse of render ---------------------------------------------------

	@Test
	void parseIsTheInverseOfRender() throws Exception {
		for (PluginXmlModel m : Arrays.asList(fullModel(),
				model(List.of(), List.of(), List.of(), null),
				model(List.of(new GeneratedPackage("http://acme.com/Widget/2.0.0", "com.acme.Widget", null)),
						List.of(), List.of(), null))) {
			assertEquals(m, PluginXmlModel.parse(PluginXmlRenderer.render(m)), "parse(render(m)) == m for " + m);
		}
	}

	@Test
	void modelEqualityIsOrderIndependent() {
		PluginXmlModel a = model(List.of(),
				List.of(new DynamicPackage("W-1", "l1", "http://acme.com/W/1.0.0"),
						new DynamicPackage("W-2", "l2", "http://acme.com/W/2.0.0")),
				List.of(), null);
		PluginXmlModel b = model(List.of(),
				List.of(new DynamicPackage("W-2", "l2", "http://acme.com/W/2.0.0"),
						new DynamicPackage("W-1", "l1", "http://acme.com/W/1.0.0")),
				List.of(), null);
		assertEquals(a, b, "models declaring the same things in a different order are equal");
	}

	// ---- SHADOW: the model+renderer faithfully capture real EvolutionWiringEngine output ---------------

	@Test
	void capturesWhatEvolutionWiringEngineEmits(@TempDir Path root) throws Exception {
		// Build a plugin.xml the imperative way: seed a generated tip, then wire a migrator + terminal bump and a
		// legacy-style dynamic package — the same edits freeze-and-bump performs.
		Path pluginXml = root.resolve("plugin.xml");
		Files.write(pluginXml, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http://acme.com/Widget/1.0.0\" class=\"com.acme.model.widget.WidgetPackage\""
				+ " genModel=\"model/widget.genmodel\"/>\n"
				+ "  </extension>\n</plugin>\n").getBytes(StandardCharsets.UTF_8));

		MigratorSpec migratorSpec = new MigratorSpec().setModelName("Widget").setSourceVersion("1.0.0")
				.setTargetVersion("2.0.0").setBasePackage("com.acme.model").setNsUriBase("http://acme.com")
				.setNsUriSegment("Widget");
		EvolutionWiringEngine.wire(pluginXml, EvolutionWiringEngine.wiringSpecFor(migratorSpec));
		EvolutionWiringEngine.declareDynamicPackage(pluginXml, "Widget-1.0.0",
				"model/acme.com/Widget/1.0.0/widget.ecore", "http://acme.com/Widget/1.0.0");

		String imperativeOutput = new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);

		// The model captures every declaration in that file...
		PluginXmlModel captured = PluginXmlModel.parse(imperativeOutput);
		assertEquals(1, captured.generatedPackages().size(), "the generated tip is captured");
		assertEquals(1, captured.dynamicPackages().size(), "the dynamic package is captured");
		assertEquals(1, captured.migrators().size(), "the migrator is captured");
		assertEquals("http://acme.com/Widget/2.0.0", captured.terminal().nsUri(), "the terminal uri is captured");

		// ...and re-rendering + re-parsing yields the same model (the canonical form is a faithful projection).
		PluginXmlModel reparsed = PluginXmlModel.parse(PluginXmlRenderer.render(captured));
		assertEquals(captured, reparsed, "render then parse round-trips the captured model");
	}

	@Test
	void capturesAFreezeAndBumpProducedSplitPluginXml(@TempDir Path root) throws Exception {
		// A real freeze-and-bump on a generated model, then confirm the model captures the living plugin.xml it
		// produced and that the render is a faithful projection of it.
		Path living = root.resolve("living");
		Files.createDirectories(living.resolve("model"));
		Files.write(living.resolve("model/widget.ecore"),
				("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<ecore:EPackage xmi:version=\"2.0\" "
				+ "xmlns:xmi=\"http://www.omg.org/XMI\" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
				+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\" "
				+ "nsURI=\"http://acme.com/Widget/1.0.0\" nsPrefix=\"widget\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Gadget\"/>\n</ecore:EPackage>\n")
						.getBytes(StandardCharsets.UTF_8));
		Path pluginXml = living.resolve("plugin.xml");
		Files.write(pluginXml, ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http://acme.com/Widget/1.0.0\" class=\"com.acme.model.widget.WidgetPackage\""
				+ " genModel=\"model/widget.genmodel\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"http://acme.com/Widget/1.0.0\" location=\"widget.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n").getBytes(StandardCharsets.UTF_8));

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec().setModelName("Widget").setNewVersion("2.0.0")
				.setBasePackage("com.acme.model").setCopierStyle(CopierStyle.REFLECTIVE)
				.setLivingEcore(living.resolve("model/widget.ecore"))
				.setModelDirectory(living.resolve("model")).setOutputDirectory(living.resolve("src"))
				.setPluginXml(pluginXml));

		PluginXmlModel m = PluginXmlModel.parse(new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8));
		// The living tip advanced to 2.0.0 (generated), terminal at 2.0.0, and one migrator was registered.
		assertEquals("http://acme.com/Widget/2.0.0", m.generatedPackages().get(0).nsUri());
		assertEquals("http://acme.com/Widget/2.0.0", m.terminal().nsUri());
		assertEquals(1, m.migrators().size());
		assertEquals(m, PluginXmlModel.parse(PluginXmlRenderer.render(m)), "the projection round-trips the real file");
	}

	// ---- reconcile: canonicalize the managed extensions, PRESERVE everything else --------------------

	@Test
	void reconcilePreservesForeignExtensionsAndComments() throws Exception {
		// A brownfield-style plugin.xml: a comment + two foreign extensions the framework does not own, plus a
		// stale framework migrator. Reconciling to a new model must keep the foreign content and the comment
		// verbatim while re-rendering only the managed extensions.
		String existing = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n"
				+ "   <!-- hand-written note the developer wants kept -->\n"
				+ "   <extension point=\"com.humanfactor.emf.edocument.persist.persistenceServiceFactory\">\n"
				+ "      <factory class=\"com.acme.Foo\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"org.eclipse.emf.emfstore.common.discardDanglingHREFs\"/>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "      <migrator migrator=\"com.acme.OldMigrator\" source-package-uri=\"http://acme.com/W/1.0.0\""
				+ " target-package-uri=\"http://acme.com/W/2.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";

		PluginXmlModel desired = model(List.of(), List.of(),
				List.of(new Migrator("com.acme.NewMigrator", "http://acme.com/W/2.0.0", "http://acme.com/W/3.0.0")),
				new Terminal("w.evolution", "http://acme.com/W/3.0.0"));
		String out = PluginXmlRenderer.reconcile(existing, desired);

		// Foreign content survives verbatim.
		assertTrue(out.contains("<!-- hand-written note the developer wants kept -->"), "comment preserved:\n" + out);
		assertTrue(out.contains("point=\"com.humanfactor.emf.edocument.persist.persistenceServiceFactory\""),
				"foreign persistence extension preserved:\n" + out);
		assertTrue(out.contains("<factory class=\"com.acme.Foo\"/>"), "its foreign child preserved");
		assertTrue(out.contains("point=\"org.eclipse.emf.emfstore.common.discardDanglingHREFs\""),
				"the self-closed foreign extension preserved");
		// The managed extensions are re-rendered to the desired model (old migrator gone, new one + terminal in).
		assertFalse(out.contains("com.acme.OldMigrator"), "the stale managed migrator was replaced:\n" + out);
		assertTrue(out.contains("com.acme.NewMigrator"), "the desired migrator is present");
		assertTrue(out.contains("uri=\"http://acme.com/W/3.0.0\""), "the terminal is present");
		// Idempotent: reconciling the result with the same model reproduces it.
		assertEquals(out, PluginXmlRenderer.reconcile(out, desired), "reconcile is idempotent");
		// The managed part is captured exactly by the model (round-trips), independent of the foreign content.
		assertEquals(desired, PluginXmlModel.parse(out), "the managed declarations equal the desired model");
	}

	@Test
	void reconcileOnAFreshFileProducesACleanCanonicalPlugin() {
		String out = PluginXmlRenderer.reconcile(null,
				model(List.of(), List.of(new DynamicPackage("W-1.0.0", "model/w.ecore", "http://acme.com/W/1.0.0")),
						List.of(), null));
		assertFalse(out.contains("\n\n"), "no blank lines on a fresh reconcile:\n" + out);
		assertTrue(out.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n"));
	}

	@Test
	void emptyModelRendersAnEmptyPlugin() throws Exception {
		String out = PluginXmlRenderer.render(model(List.of(), List.of(), List.of(), null));
		assertEquals("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n</plugin>\n", out);
		assertNull(PluginXmlModel.parse(out).terminal());
		assertTrue(PluginXmlModel.parse(out).isEmpty());
	}

	private static PluginXmlModel fullModel() {
		return model(
				List.of(new GeneratedPackage("http://acme.com/Widget/3.0.0", "com.acme.model.widget.WidgetPackage",
						"model/widget.genmodel")),
				List.of(new DynamicPackage("Widget-1.0.0", "model/acme.com/Widget/1.0.0/widget.ecore",
								"http://acme.com/Widget/1.0.0"),
						new DynamicPackage("Widget-2.0.0", "model/acme.com/Widget/2.0.0/widget.ecore",
								"http://acme.com/Widget/2.0.0")),
				Collections.singletonList(new Migrator("com.acme.model.migrator.WidgetMigratorV1_0_0",
						"http://acme.com/Widget/1.0.0", "http://acme.com/Widget/2.0.0")),
				new Terminal("widget.evolution", "http://acme.com/Widget/3.0.0"));
	}
}
