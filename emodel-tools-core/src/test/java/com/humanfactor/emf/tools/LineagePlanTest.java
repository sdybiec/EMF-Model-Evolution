package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.model.LineagePlan.BundlePlan;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineagePlan;
import com.humanfactor.emf.tools.model.PluginXmlModel;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;

/**
 * The plan/diff: it joins import (read reality) and project (desired) to surface drift. A canonical,
 * consistent project plans clean; the three real drift kinds — formatting, a mis-routed extension, and a
 * version declared as both dynamic and generated — are each caught, and the plan's {@code desiredContent}
 * is the reconciled fix.
 */
class LineagePlanTest {

	private static final String P = "http:///org/eclipse/emf/examples/library";
	private static final String NS = P + "/extlibrary.ecore/";

	private static Lineage extlibrarySplit() throws Exception {
		return Lineage.builder()
				.base(P).segment("extlibrary.ecore").modelName("EXTLibrary")
				.basePackage("org.eclipse.emf.examples")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration")
				.rootPackageName("extlibrary").genPackagePrefix("Extlibrary").fileBaseName("extlibrary")
				.topology(Topology.SPLIT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("3.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").step("2.0.0", "3.0.0").build();
	}

	private static BundlePlan bundle(LineagePlan plan, Role role) {
		for (BundlePlan b : plan.bundles()) {
			if (b.role() == role) {
				return b;
			}
		}
		throw new AssertionError("no plan for " + role);
	}

	@Test
	void aCanonicalConsistentProjectPlansClean() throws Exception {
		Lineage l = extlibrarySplit();
		String living = PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING));
		String legacy = PluginXmlRenderer.render(l.pluginXmlModel(Role.LEGACY));
		String migration = PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION));

		LineagePlan plan = LineagePlan.forSplit(living, legacy, migration);
		assertTrue(plan.isClean(), "a canonical project has nothing to reconcile:\n" + plan.render());
		assertEquals("clean — every bundle is canonical and consistent with the model", plan.render());
	}

	@Test
	void flagsFormattingDriftWithoutDeclarationDrift() throws Exception {
		Lineage l = extlibrarySplit();
		// The legacy bundle with the right declarations but non-canonical formatting (blank line, attr order).
		String legacyMessy = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n\n<plugin>\n"
				+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource uri=\"" + NS + "1.0.0\" location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
				+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "1.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension id=\"EXTLibrary-2.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource uri=\"" + NS + "2.0.0\" location=\"model/library/extlibrary.ecore/2.0.0/extlibrary.ecore\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
				+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "2.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n";
		String living = PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING));
		String migration = PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION));

		LineagePlan plan = LineagePlan.forSplit(living, legacyMessy, migration);
		BundlePlan legacy = bundle(plan, Role.LEGACY);
		assertTrue(legacy.diff().isEmpty(), "the declarations are correct — no declaration drift");
		assertTrue(legacy.bytesWouldChange(), "but the file is not canonical — a reconcile would rewrite it");
		assertFalse(plan.isClean());
		// The reconciled content re-canonicalizes the managed extensions (resource attributes in canonical
		// order) and still declares the same model. (Foreign whitespace outside extensions is preserved.)
		assertTrue(legacy.desiredContent().contains(
				"<resource location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\" uri=\"" + NS + "1.0.0\"/>"),
				"managed extensions are re-rendered canonically:\n" + legacy.desiredContent());
		assertEquals(l.pluginXmlModel(Role.LEGACY), PluginXmlModel.parse(legacy.desiredContent()),
				"the reconciled content declares the canonical model");
	}

	@Test
	void flagsAMisRoutedMigratorAsDeclarationDrift() throws Exception {
		Lineage l = extlibrarySplit();
		// A migrator wrongly left in the LIVING bundle instead of the migration bundle.
		String livingWithMigrator = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"" + NS + "3.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "      <migrator migrator=\"org.eclipse.emf.examples.library.migration.migrator.EXTLibraryMigratorV1_0_0\""
				+ " source-package-uri=\"" + NS + "1.0.0\" target-package-uri=\"" + NS + "2.0.0\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"extlibrary.evolution\" uri=\"" + NS + "3.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";
		String legacy = PluginXmlRenderer.render(l.pluginXmlModel(Role.LEGACY));
		String migration = PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION));

		LineagePlan plan = LineagePlan.forSplit(livingWithMigrator, legacy, migration);
		// LIVING: the stray migrator must be removed (it belongs to the migration bundle).
		BundlePlan living = bundle(plan, Role.LIVING);
		assertEquals(1, living.diff().removedMigrators().size(), "the mis-routed migrator is flagged for removal:\n"
				+ plan.render());
		assertEquals(NS + "1.0.0", living.diff().removedMigrators().get(0).sourcePackageUri());
		assertFalse(plan.isClean());
	}

	@Test
	void flagsARedundantDynamicPackageForTheGeneratedTip() throws Exception {
		Lineage l = extlibrarySplit();
		// The living bundle with the correct generated tip PLUS a spurious dynamic_package for the same version
		// (the "both dynamic and generated" defect). The plan must flag the dynamic one for removal, keeping
		// the generated one.
		String livingBoth = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"" + NS + "3.0.0\" class=\"org.eclipse.emf.examples.extlibrary.ExtlibraryPackage\""
				+ " genModel=\"model/extlibrary.genmodel\"/>\n"
				+ "   </extension>\n"
				+ "   <extension id=\"EXTLibrary-3.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "      <resource location=\"model/extlibrary.ecore\" uri=\"" + NS + "3.0.0\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
				+ "      <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "3.0.0\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"extlibrary.evolution\" uri=\"" + NS + "3.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";
		String legacy = PluginXmlRenderer.render(l.pluginXmlModel(Role.LEGACY));
		String migration = PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION));

		LineagePlan plan = LineagePlan.forSplit(livingBoth, legacy, migration);
		BundlePlan living = bundle(plan, Role.LIVING);
		assertEquals(1, living.diff().removedDynamic().size(), "the redundant dynamic_package is flagged:\n" + plan.render());
		assertEquals(NS + "3.0.0", living.diff().removedDynamic().get(0).nsUri());
		assertTrue(living.diff().addedGenerated().isEmpty() && living.diff().removedGenerated().isEmpty(),
				"the generated tip is kept (it is the correct survivor)");
		// The reconciled content keeps the generated tip and drops the dynamic one.
		assertTrue(living.desiredContent().contains("point=\"org.eclipse.emf.ecore.generated_package\""));
		assertFalse(living.desiredContent().contains("point=\"org.eclipse.emf.ecore.dynamic_package\""),
				"the reconciled living bundle has no dynamic_package for the tip:\n" + living.desiredContent());
	}

	// ---- plan / apply from files: the --dry-run reconcile ---------------------------------------------

	@Test
	void dryRunPlansTheDriftFromFilesAndWritesNothing(@TempDir Path root) throws Exception {
		Lineage l = extlibrarySplit();
		Path living = write(root.resolve("living/plugin.xml"), PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING)));
		// The legacy bundle drifted: correct declarations, non-canonical formatting (a reconcile would rewrite it).
		Path legacy = write(root.resolve("legacy/plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n\n<plugin>\n"
						+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
						+ "    <resource uri=\"" + NS + "1.0.0\" location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\"/>\n"
						+ "  </extension>\n  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
						+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "1.0.0\"/>\n"
						+ "  </extension>\n  <extension id=\"EXTLibrary-2.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
						+ "    <resource uri=\"" + NS + "2.0.0\" location=\"model/library/extlibrary.ecore/2.0.0/extlibrary.ecore\"/>\n"
						+ "  </extension>\n  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
						+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "2.0.0\"/>\n"
						+ "  </extension>\n</plugin>\n");
		Path migration = write(root.resolve("migration/plugin.xml"),
				PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION)));
		String legacyBefore = read(legacy);

		LineagePlan plan = LineagePlan.forSplit(living, legacy, migration);

		assertFalse(plan.isClean());
		assertEquals(1, plan.changed().size(), "only the legacy bundle would change");
		assertEquals(Role.LEGACY, plan.changed().get(0).role());
		assertEquals(legacy, plan.changed().get(0).path(), "the plan retains the file path for apply");
		assertTrue(plan.render().contains("LEGACY (" + legacy + "):"), "the report names the drifted file:\n" + plan.render());
		// Dry-run: computing the plan must not touch disk.
		assertEquals(legacyBefore, read(legacy), "a plan writes nothing");
	}

	@Test
	void applyWritesTheReconciledContentAndThenThePlanIsClean(@TempDir Path root) throws Exception {
		Lineage l = extlibrarySplit();
		Path living = write(root.resolve("living/plugin.xml"), PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING)));
		Path legacy = write(root.resolve("legacy/plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n\n<plugin>\n"
						+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
						+ "    <resource uri=\"" + NS + "1.0.0\" location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\"/>\n"
						+ "  </extension>\n  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
						+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "1.0.0\"/>\n"
						+ "  </extension>\n  <extension id=\"EXTLibrary-2.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
						+ "    <resource uri=\"" + NS + "2.0.0\" location=\"model/library/extlibrary.ecore/2.0.0/extlibrary.ecore\"/>\n"
						+ "  </extension>\n  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
						+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "2.0.0\"/>\n"
						+ "  </extension>\n</plugin>\n");
		Path migration = write(root.resolve("migration/plugin.xml"),
				PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION)));

		List<Path> written = LineagePlan.forSplit(living, legacy, migration).apply();
		assertEquals(List.of(legacy), written, "only the drifted legacy bundle is written");

		// Re-planning the now-reconciled project is clean, and the reconcile is idempotent.
		LineagePlan after = LineagePlan.forSplit(living, legacy, migration);
		assertTrue(after.isClean(), "the reconciled project plans clean:\n" + after.render());
		assertEquals(l.pluginXmlModel(Role.LEGACY), PluginXmlModel.parse(read(legacy)),
				"the applied legacy bundle declares the canonical model");
		assertTrue(LineagePlan.forSplit(living, legacy, migration).apply().isEmpty(), "a second apply is a no-op");
	}

	private static Path write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static String read(Path file) throws Exception {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}
}
