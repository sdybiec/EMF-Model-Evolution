package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.tools.render.BundleDependencies.Requirements;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.render.BundleDependencies;

/**
 * The bundle-dependency content model (§8): the Require-Bundle a split bundle needs and the Export-Package it
 * provides, per role. This is the counterpart to {@link BundleLayout} (which owns file locations) — it owns
 * what a bundle depends on and exposes.
 */
class BundleDependenciesTest {

	private static EModelProjectSpec spec(boolean generated) {
		return new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo").setGenerated(generated).setSplit(true);
	}

	@Test
	void theModelBundleRequiresFrameworkPlusEmfAndExportsItsTipPackageWhenGenerated() {
		Requirements gen = BundleDependencies.model(spec(true));
		assertEquals(List.of("com.humanfactor.emf.emodel", "com.humanfactor.emf.emodel.evolutionbuilder",
				"com.humanfactor.emf.emodel.evolutionbuilder.projectmap", "org.eclipse.emf.ecore",
				"org.eclipse.emf.ecore.xmi"), gen.requireBundle());
		assertEquals(List.of("com.example.demo.demo"), gen.exportPackage(), "a generated tip exports its package");

		assertTrue(BundleDependencies.model(spec(false)).exportPackage().isEmpty(),
				"a dynamic (.ecore-only) tip has no generated package to export");
	}

	@Test
	void theLegacyBundleRequiresOnlyTheCoreFrameworkPlusEmfAndExportsNothing() {
		Requirements r = BundleDependencies.legacy();
		assertEquals(List.of("com.humanfactor.emf.emodel", "org.eclipse.emf.ecore", "org.eclipse.emf.ecore.xmi"),
				r.requireBundle(), "legacy needs the core framework bundle + EMF, not the whole framework");
		assertTrue(r.exportPackage().isEmpty(), "legacy exports its frozen packages only after a split fills it");
	}

	@Test
	void theMigrationBundleAlsoRequiresTheLivingAndLegacyBundlesAndExportsItsBuilder() {
		Requirements r = BundleDependencies.migration(spec(true), "demo", "com.example.demo");
		assertTrue(r.requireBundle().contains("demo") && r.requireBundle().contains("demo-legacy"),
				"migration requires the living and legacy bundles for the cross-version copier edge");
		assertTrue(r.requireBundle().containsAll(BundleDependencies.FRAMEWORK_BUNDLES), "and the framework");
		assertEquals(List.of("com.example.demo.builder"), r.exportPackage());
	}

	@Test
	void theRuntimeBundleRequiresTheMigrationBundleAndExportsItsFacade() {
		Requirements r = BundleDependencies.runtime("demo-migration", "com.example.demo");
		assertTrue(r.requireBundle().contains("demo-migration"));
		assertTrue(r.requireBundle().containsAll(BundleDependencies.EMF_BUNDLES));
		assertEquals(List.of("com.example.demo.runtime"), r.exportPackage());
	}
}
