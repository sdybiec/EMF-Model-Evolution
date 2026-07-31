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

import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.model.Lineage.Status;
import com.humanfactor.emf.tools.model.Lineage.Topology;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.PluginXmlRenderer;
import com.humanfactor.emf.tools.render.BundleLayout;
import com.humanfactor.emf.tools.render.ProjectReconcile;

/**
 * The combined full-project reconcile (§14): one plan over a bundle's three framework-owned artifacts —
 * {@code plugin.xml}, {@code MANIFEST.MF}, {@code build.properties} — driven by the single spec-plus-lineage
 * pair. It aggregates the three sub-plans: a drift in any artifact makes the project non-clean, {@link
 * ProjectReconcile#changed()} names every file across all three, {@link ProjectReconcile#apply()} writes them
 * all, and a re-plan of the reconciled project is clean (and the reconcile is idempotent).
 */
class ProjectReconcileTest {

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

	private static EModelProjectSpec spec() {
		return new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("3.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo").setGenerated(true).setSplit(true)
				.setPackaging(PackagingStyle.PDE);
	}

	/** A minimal, developer-owned manifest missing the framework Require-Bundle/Export-Package (so it drifts). */
	private static String minimalManifest(String bsn) {
		return "Manifest-Version: 1.0\nBundle-ManifestVersion: 2\nBundle-SymbolicName: " + bsn
				+ "\nBundle-Version: 3.0.0.qualifier\n";
	}

	/** A minimal PDE build.properties missing the managed bin.includes (so it drifts). */
	private static final String MINIMAL_BUILD_PROPERTIES = "source.. = src/\noutput.. = bin/\n";

	/** The legacy plugin.xml with the right declarations but non-canonical formatting (a reconcile rewrites it). */
	private static final String MESSY_LEGACY_PLUGIN_XML =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n\n<plugin>\n"
			+ "  <extension id=\"EXTLibrary-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
			+ "    <resource uri=\"" + NS + "1.0.0\" location=\"model/library/extlibrary.ecore/1.0.0/extlibrary.ecore\"/>\n"
			+ "  </extension>\n  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
			+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "1.0.0\"/>\n"
			+ "  </extension>\n  <extension id=\"EXTLibrary-2.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
			+ "    <resource uri=\"" + NS + "2.0.0\" location=\"model/library/extlibrary.ecore/2.0.0/extlibrary.ecore\"/>\n"
			+ "  </extension>\n  <extension point=\"org.eclipse.emf.ecore.content_parser\">\n"
			+ "    <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" contentTypeIdentifier=\"" + NS + "2.0.0\"/>\n"
			+ "  </extension>\n</plugin>\n";

	private static void seedModule(Path moduleRoot, String bsn, String pluginXml) throws Exception {
		// Native PDE: plugin.xml at the bundle root, MANIFEST + build.properties beside it.
		write(moduleRoot.resolve("plugin.xml"), pluginXml);
		write(moduleRoot.resolve("META-INF/MANIFEST.MF"), minimalManifest(bsn));
		write(moduleRoot.resolve("build.properties"), MINIMAL_BUILD_PROPERTIES);
	}

	@Test
	void splitDryRunPlansEveryDriftedArtifactAndApplyFixesThemAll(@TempDir Path root) throws Exception {
		Lineage l = extlibrarySplit();
		EModelProjectSpec spec = spec();
		Path living = root.resolve("living");
		Path legacy = root.resolve("legacy");
		Path migration = root.resolve("migration");
		// living + migration plugin.xml canonical; legacy plugin.xml drifted (formatting only).
		seedModule(living, "demo-model", PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING)));
		seedModule(legacy, "demo-legacy", MESSY_LEGACY_PLUGIN_XML);
		seedModule(migration, "demo-migration", PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION)));
		String legacyPluginBefore = read(legacy.resolve("plugin.xml"));

		ProjectReconcile plan = ProjectReconcile.forSplit(spec, living, legacy, migration);

		// Every artifact that drifted is flagged: the one legacy plugin.xml + all three manifests + all three
		// build.properties + the two sibling role markers (legacy/migration .settings, absent in a bare seed) = 9.
		assertFalse(plan.isClean());
		List<Path> changed = plan.changed();
		assertEquals(9, changed.size(),
				"one plugin.xml + 3 manifests + 3 build.properties + 2 sibling markers:\n" + plan.render());
		assertTrue(changed.contains(legacy.resolve("plugin.xml")));
		assertTrue(changed.contains(living.resolve("META-INF/MANIFEST.MF")));
		assertTrue(changed.contains(migration.resolve("build.properties")));
		assertTrue(changed.contains(legacy.resolve(EModelSettings.SETTINGS_PATH)), "the legacy role marker");
		assertTrue(changed.contains(migration.resolve(EModelSettings.SETTINGS_PATH)), "the migration role marker");
		assertFalse(changed.contains(living.resolve("plugin.xml")), "the canonical living plugin.xml is clean");

		// The combined report groups the drift by artifact.
		String report = plan.render();
		assertTrue(report.contains("plugin.xml:"), report);
		assertTrue(report.contains("MANIFEST.MF:"), report);
		assertTrue(report.contains("build.properties:"), report);
		assertTrue(report.contains(".settings (role markers):"), report);

		// Dry run: computing the plan writes nothing.
		assertEquals(legacyPluginBefore, read(legacy.resolve("plugin.xml")), "a plan writes nothing");

		// Apply writes all nine, and a re-plan of the reconciled project is clean.
		List<Path> written = plan.apply();
		assertEquals(9, written.size());
		ProjectReconcile after = ProjectReconcile.forSplit(spec, living, legacy, migration);
		assertTrue(after.isClean(), "the reconciled project plans clean:\n" + after.render());
		assertEquals("clean — every managed artifact is canonical and consistent with the model", after.render());
		// Idempotent: a second apply is a no-op.
		assertTrue(ProjectReconcile.forSplit(spec, living, legacy, migration).apply().isEmpty());
	}

	@Test
	void appliedArtifactsCarryTheManagedContentFromTheSpec(@TempDir Path root) throws Exception {
		Lineage l = extlibrarySplit();
		EModelProjectSpec spec = spec();
		Path living = root.resolve("living");
		Path legacy = root.resolve("legacy");
		Path migration = root.resolve("migration");
		seedModule(living, "demo-model", PluginXmlRenderer.render(l.pluginXmlModel(Role.LIVING)));
		seedModule(legacy, "demo-legacy", PluginXmlRenderer.render(l.pluginXmlModel(Role.LEGACY)));
		seedModule(migration, "demo-migration", PluginXmlRenderer.render(l.pluginXmlModel(Role.MIGRATION)));

		ProjectReconcile.forSplit(spec, living, legacy, migration).apply();

		// The living manifest gained the framework + EMF Require-Bundle and exports its generated tip package.
		String livingManifest = read(living.resolve("META-INF/MANIFEST.MF"));
		assertTrue(livingManifest.contains("com.humanfactor.emf.emodel"), livingManifest);
		assertTrue(livingManifest.contains("com.example.demo.demo"), "generated tip exported: " + livingManifest);
		// Native PDE ships its Ecores via a model/ bin.includes entry.
		assertTrue(read(living.resolve("build.properties")).contains("model/"));
		// The developer-owned identity header survived the reconcile.
		assertTrue(livingManifest.contains("Bundle-SymbolicName: demo-model"));
	}

	private static Lineage extlibrarySingle() throws Exception {
		return Lineage.builder()
				.base(P).segment("extlibrary.ecore").modelName("EXTLibrary")
				.basePackage("org.eclipse.emf.examples")
				.migrationBasePackage("org.eclipse.emf.examples.library.migration")
				.rootPackageName("extlibrary").genPackagePrefix("Extlibrary").fileBaseName("extlibrary")
				.topology(Topology.SINGLE_PROJECT)
				.version("1.0.0", Kind.DYNAMIC, Status.FROZEN)
				.version("2.0.0", Kind.GENERATED, Status.LIVING)
				.step("1.0.0", "2.0.0").build();
	}

	@Test
	void singleProjectComposesTheThreePlans(@TempDir Path root) throws Exception {
		EModelProjectSpec spec = spec();
		// A single-project bundle: canonical plugin.xml, but a drifted (minimal) manifest + build.properties.
		write(BundleLayout.of(spec).pluginXml(root),
				PluginXmlRenderer.render(extlibrarySingle().pluginXmlModel(Role.MODEL)));
		write(root.resolve("META-INF/MANIFEST.MF"), minimalManifest("demo"));
		write(root.resolve("build.properties"), MINIMAL_BUILD_PROPERTIES);

		ProjectReconcile plan = ProjectReconcile.forSingleProject(spec, root);
		assertFalse(plan.isClean());
		// The manifest and build.properties both drift and are applied.
		plan.apply();
		assertTrue(read(root.resolve("META-INF/MANIFEST.MF")).contains("com.humanfactor.emf.emodel"));
		assertTrue(read(root.resolve("build.properties")).contains("model/"));
		assertTrue(plan.manifestPlan().spec() == spec);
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
