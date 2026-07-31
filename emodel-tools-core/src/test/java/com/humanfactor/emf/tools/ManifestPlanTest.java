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

import com.humanfactor.emf.tools.model.Lineage.Role;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.render.ManifestPlan;

/**
 * The content-half reconcile tail (§5/§8): {@link ManifestPlan} projects each split/single bundle's managed
 * {@code Require-Bundle} / {@code Export-Package} from {@link BundleDependencies} and folds it into the existing
 * {@code META-INF/MANIFEST.MF} additively — the manifest counterpart to {@link LineagePlan}. A canonical bundle
 * plans clean; a bundle missing a framework dependency is flagged, and {@link ManifestPlan#apply()} adds it while
 * preserving developer-owned headers.
 */
class ManifestPlanTest {

	private static EModelProjectSpec spec() {
		return new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo").setGenerated(true).setSplit(true);
	}

	private static String manifest(String... managedHeaders) {
		StringBuilder sb = new StringBuilder();
		sb.append("Manifest-Version: 1.0\n");
		sb.append("Bundle-ManifestVersion: 2\n");
		sb.append("Bundle-SymbolicName: com.example.demo\n");
		sb.append("Bundle-Version: 1.0.0.qualifier\n");
		for (String h : managedHeaders) {
			sb.append(h).append('\n');
		}
		return sb.toString();
	}

	@Test
	void aBundleAlreadyCarryingItsManagedContentPlansClean() {
		String living = manifest(
				"Require-Bundle: com.humanfactor.emf.emodel,",
				" com.humanfactor.emf.emodel.evolutionbuilder,",
				" com.humanfactor.emf.emodel.evolutionbuilder.projectmap,",
				" org.eclipse.emf.ecore,",
				" org.eclipse.emf.ecore.xmi",
				"Export-Package: com.example.demo.demo");
		ManifestPlan plan = ManifestPlan.forSingleProject(spec(), living);
		assertTrue(plan.isClean(), plan.render());
		assertTrue(plan.changed().isEmpty());
	}

	@Test
	void aBundleMissingAFrameworkRequireBundleIsFlaggedAndTheReconcileAddsIt() {
		// Missing the projectmap framework bundle and the tip Export-Package.
		String living = manifest(
				"Require-Bundle: com.humanfactor.emf.emodel,",
				" com.humanfactor.emf.emodel.evolutionbuilder,",
				" org.eclipse.emf.ecore,",
				" org.eclipse.emf.ecore.xmi");
		ManifestPlan plan = ManifestPlan.forSingleProject(spec(), living);

		assertFalse(plan.isClean());
		ManifestPlan.BundlePlan model = plan.bundles().get(0);
		assertTrue(model.reconciliation().addedRequireBundle()
				.contains("com.humanfactor.emf.emodel.evolutionbuilder.projectmap"));
		assertTrue(model.reconciliation().addedExportPackage().contains("com.example.demo.demo"),
				"a generated tip must export its package");
		// The reconcile preserves developer-owned identity headers.
		assertTrue(model.desiredContent().contains("Bundle-SymbolicName: com.example.demo"));
	}

	@Test
	void applyWritesTheReconciledManifestBackAndPreservesForeignHeaders() throws Exception {
		Path root = Files.createTempDirectory("manifest-plan");
		Path manifest = root.resolve("META-INF/MANIFEST.MF");
		Files.createDirectories(manifest.getParent());
		String original = manifest(
				"Require-Bundle: com.humanfactor.emf.emodel",
				"Import-Package: org.osgi.framework");
		Files.write(manifest, original.getBytes(StandardCharsets.UTF_8));

		ManifestPlan plan = ManifestPlan.forSingleProject(spec(), root);
		assertFalse(plan.isClean());
		List<Path> written = plan.apply();
		assertEquals(List.of(manifest), written);

		String after = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
		assertTrue(after.contains("org.eclipse.emf.ecore.xmi"), "framework/EMF deps unioned in");
		assertTrue(after.contains("com.example.demo.demo"), "generated tip package exported");
		assertTrue(after.contains("Import-Package: org.osgi.framework"), "developer-owned header preserved");

		// Idempotent: a second plan over the reconciled file is clean.
		assertTrue(ManifestPlan.forSingleProject(spec(), root).isClean());
	}

	@Test
	void theSplitPlansAllThreeBundlesWithRoleSpecificContent() {
		ManifestPlan plan = ManifestPlan.forSplit(spec(), "", "", "");
		assertEquals(List.of(Role.LIVING, Role.LEGACY, Role.MIGRATION),
				plan.bundles().stream().map(ManifestPlan.BundlePlan::role).toList());

		ManifestPlan.BundlePlan migration = plan.bundles().get(2);
		// The migration bundle requires the living + legacy siblings and exports its builder.
		assertTrue(migration.reconciliation().addedRequireBundle().contains("demo-model"));
		assertTrue(migration.reconciliation().addedRequireBundle().contains("demo-legacy"));
		assertTrue(migration.reconciliation().addedExportPackage().contains("com.example.demo.builder"));

		// The legacy bundle takes only the core framework bundle + EMF and exports nothing.
		ManifestPlan.BundlePlan legacy = plan.bundles().get(1);
		assertTrue(legacy.reconciliation().addedRequireBundle().contains("com.humanfactor.emf.emodel"));
		assertFalse(legacy.reconciliation().addedRequireBundle()
				.contains("com.humanfactor.emf.emodel.evolutionbuilder"));
		assertTrue(legacy.reconciliation().addedExportPackage().isEmpty());
	}
}
