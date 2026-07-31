package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.render.ManifestModel;
import com.humanfactor.emf.tools.render.ManifestRenderer;

/**
 * The MANIFEST.MF projection: {@link ManifestRenderer#reconcile} folds the managed headers into an existing
 * manifest additively (matched by symbolic name / package name, version ranges + directives ignored), and
 * {@link ManifestRenderer#removeExports} clears stale exports. These are the model-driven substrate the
 * {@code ManifestEngine} adapter now renders from.
 */
class ManifestRendererTest {

	private static final String MANIFEST =
			"Manifest-Version: 1.0\r\n"
			+ "Bundle-SymbolicName: com.acme.model\r\n"
			+ "Require-Bundle: org.eclipse.emf.ecore;bundle-version=\"[2.0.0,3.0.0)\"\r\n"
			+ "Bundle-RequiredExecutionEnvironment: JavaSE-1.8\r\n";

	@Test
	void reconcileUnionsRequireBundleFoldingAsContinuationLinesAndKeepsForeignHeaders() {
		ManifestRenderer.Reconciliation r = ManifestRenderer.reconcile(MANIFEST,
				ManifestModel.ofRequireBundle(Arrays.asList("com.humanfactor.emf.emodel", "org.eclipse.emf.ecore")));

		// org.eclipse.emf.ecore is already present (version range ignored) — only the framework bundle is added.
		assertEquals(List.of("com.humanfactor.emf.emodel"), r.addedRequireBundle());
		assertTrue(r.content().contains("Require-Bundle: org.eclipse.emf.ecore;bundle-version=\"[2.0.0,3.0.0)\",\r\n"
				+ " com.humanfactor.emf.emodel"), "the new entry folds as a continuation line:\n" + r.content());
		assertTrue(r.content().contains("Bundle-SymbolicName: com.acme.model"), "foreign headers are preserved");
	}

	@Test
	void reconcileIsIdempotentAndReturnsContentVerbatimWhenNothingChanges() {
		ManifestRenderer.Reconciliation r = ManifestRenderer.reconcile(MANIFEST,
				ManifestModel.ofRequireBundle(List.of("org.eclipse.emf.ecore")));
		assertFalse(r.isChanged(), "an already-present require (version range ignored) adds nothing");
		assertEquals(MANIFEST, r.content(), "unchanged content is returned byte-for-byte");
	}

	@Test
	void reconcileRaisesALowerExecutionEnvironmentButNotAHigherOne() {
		ManifestRenderer.Reconciliation up = ManifestRenderer.reconcile(MANIFEST,
				ManifestModel.ofMinimumExecutionEnvironment("JavaSE-17"));
		assertTrue(up.executionEnvironmentRaised());
		assertTrue(up.content().contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"));

		ManifestRenderer.Reconciliation down = ManifestRenderer.reconcile(up.content(),
				ManifestModel.ofMinimumExecutionEnvironment("JavaSE-11"));
		assertFalse(down.executionEnvironmentRaised(), "an already-higher EE is left alone");
	}

	@Test
	void reconcileCreatesExportPackageWhenAbsentAndInOnePassWithRequireBundleAndEe() {
		ManifestRenderer.Reconciliation r = ManifestRenderer.reconcile("Manifest-Version: 1.0\r\n",
				new ManifestModel(List.of("org.eclipse.emf.ecore"), List.of("com.acme.model.widget100"), "JavaSE-17"));
		assertEquals(List.of("org.eclipse.emf.ecore"), r.addedRequireBundle());
		assertEquals(List.of("com.acme.model.widget100"), r.addedExportPackage());
		assertTrue(r.executionEnvironmentRaised());
		assertTrue(r.content().contains("Require-Bundle: org.eclipse.emf.ecore")
				&& r.content().contains("Export-Package: com.acme.model.widget100")
				&& r.content().contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"), r.content());
	}

	@Test
	void removeExportsStripsAPackageAndItsSubpackagesButNotSiblingPrefixes() {
		String mf = "Manifest-Version: 1.0\r\n"
				+ "Export-Package: com.acme.lib,\r\n"
				+ " com.acme.lib.impl,\r\n"
				+ " com.acme.library,\r\n" // sibling prefix — must survive
				+ " com.acme.other\r\n";
		ManifestRenderer.Removal r = ManifestRenderer.removeExports(mf, List.of("com.acme.lib"));
		assertTrue(r.removed().contains("com.acme.lib") && r.removed().contains("com.acme.lib.impl"));
		assertTrue(r.content().contains("com.acme.library"), "a sibling prefix is not removed");
		assertTrue(r.content().contains("com.acme.other"), "unrelated exports survive");
		assertFalse(r.content().contains("com.acme.lib,") || r.content().contains("com.acme.lib.impl"),
				"the package and its sub-package are gone:\n" + r.content());
	}

	@Test
	void removeExportsDropsTheHeaderWhenEmptied() {
		ManifestRenderer.Removal r = ManifestRenderer.removeExports(
				"Manifest-Version: 1.0\r\nExport-Package: com.acme.only\r\n", List.of("com.acme.only"));
		assertFalse(r.content().contains("Export-Package"), "an emptied Export-Package header is dropped");
		assertTrue(r.content().contains("Manifest-Version: 1.0"), "the rest of the manifest is kept");
	}
}
