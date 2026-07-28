package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ManifestEngineTest {

	private static final java.util.List<String> FRAMEWORK = Arrays.asList(
			"com.humanfactor.emf.emodel",
			"com.humanfactor.emf.emodel.evolutionbuilder",
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	private static Path write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static String read(Path file) throws Exception {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}

	private static final String PDE_MANIFEST =
			"Manifest-Version: 1.0\r\n"
			+ "Bundle-ManifestVersion: 2\r\n"
			+ "Bundle-SymbolicName: com.acme.widget;singleton:=true\r\n"
			+ "Bundle-Version: 1.0.0.qualifier\r\n"
			+ "Require-Bundle: org.eclipse.emf.ecore;bundle-version=\"[2.0.0,3.0.0)\",\r\n"
			+ " org.eclipse.core.runtime\r\n"
			+ "Bundle-RequiredExecutionEnvironment: JavaSE-17\r\n";

	@Test
	void addsTheFrameworkBundlesKeepingTheExistingRequires(@TempDir Path root) throws Exception {
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"), PDE_MANIFEST);

		ManifestEngine.Result result = ManifestEngine.ensureRequireBundle(mf, FRAMEWORK);

		assertTrue(result.isPresent() && result.isChanged(), "the PDE manifest was updated");
		assertEquals(FRAMEWORK, result.getAdded());
		String out = read(mf);
		// The generated code's three framework bundles are now required.
		for (String bsn : FRAMEWORK) {
			assertTrue(out.contains(bsn), bsn + " is required");
		}
		// The prior requires (including a version range with a comma) and other headers survive.
		assertTrue(out.contains("org.eclipse.emf.ecore;bundle-version=\"[2.0.0,3.0.0)\""),
				"the existing versioned require (with a comma inside the range) is preserved intact");
		assertTrue(out.contains("org.eclipse.core.runtime"), "the other existing require is kept");
		assertTrue(out.contains("Bundle-SymbolicName: com.acme.widget;singleton:=true")
				&& out.contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"), "other headers untouched");
		// Continuation lines start with a single space (valid manifest folding).
		assertTrue(out.contains("\r\n com.humanfactor.emf.emodel"), "entries are folded as continuation lines");
	}

	@Test
	void isIdempotentIgnoringVersionRangesAndDirectives(@TempDir Path root) throws Exception {
		// A manifest that already requires all three (one with a version range) must not be changed.
		String manifest = "Manifest-Version: 1.0\r\n"
				+ "Bundle-SymbolicName: com.acme.widget\r\n"
				+ "Require-Bundle: com.humanfactor.emf.emodel;bundle-version=\"1.6.0\",\r\n"
				+ " com.humanfactor.emf.emodel.evolutionbuilder,\r\n"
				+ " com.humanfactor.emf.emodel.evolutionbuilder.projectmap\r\n";
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"), manifest);

		ManifestEngine.Result result = ManifestEngine.ensureRequireBundle(mf, FRAMEWORK);

		assertFalse(result.isChanged(), "already-required bundles are not re-added (version/directives ignored)");
		assertEquals(manifest, read(mf), "an idempotent call leaves the manifest byte-for-byte unchanged");
	}

	@Test
	void createsRequireBundleWhenAbsent(@TempDir Path root) throws Exception {
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\nBundle-SymbolicName: com.acme.widget\r\n");

		ManifestEngine.Result result = ManifestEngine.ensureRequireBundle(mf, FRAMEWORK);

		assertTrue(result.isChanged(), "a Require-Bundle header is created");
		String out = read(mf);
		assertTrue(out.contains("Require-Bundle: com.humanfactor.emf.emodel,"), "header created with the entries");
		assertTrue(out.contains("Bundle-SymbolicName: com.acme.widget"), "existing headers preserved");
	}

	@Test
	void noOpWhenManifestAbsent(@TempDir Path root) throws Exception {
		ManifestEngine.Result result = ManifestEngine.ensureRequireBundle(
				root.resolve("META-INF/MANIFEST.MF"), Collections.singletonList("com.humanfactor.emf.emodel"));
		assertFalse(result.isPresent(), "a Maven project (no MANIFEST.MF) is left alone");
		assertFalse(result.isChanged());
	}

	@Test
	void addsOnlyTheMissingOne(@TempDir Path root) throws Exception {
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Require-Bundle: com.humanfactor.emf.emodel,\r\n"
				+ " com.humanfactor.emf.emodel.evolutionbuilder\r\n");

		ManifestEngine.Result result = ManifestEngine.ensureRequireBundle(mf, FRAMEWORK);

		assertEquals(Collections.singletonList("com.humanfactor.emf.emodel.evolutionbuilder.projectmap"),
				result.getAdded(), "only the projectmap bundle was missing");
	}

	@Test
	void reconcileBundleIdentityRestoresBsnAndEeAfterCodegenClobber(@TempDir Path root) throws Exception {
		// What EMF's model-code generator writes into a frozen legacy bundle: it stamps the (living-inherited)
		// modelPluginID and an old compliance into the manifest — wrong BSN/module name + a J2SE-1.5 EE — while
		// legitimately adding the generated packages' Export-Package + EMF Require-Bundle.
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Bundle-ManifestVersion: 2\r\n"
				+ "Bundle-Name: org.eclipse.emf.examples.library\r\n"
				+ "Bundle-SymbolicName: org.eclipse.emf.examples.library;singleton:=true\r\n"
				+ "Automatic-Module-Name: org.eclipse.emf.examples.library\r\n"
				+ "Bundle-Version: 1.0.0.qualifier\r\n"
				+ "Bundle-RequiredExecutionEnvironment: J2SE-1.5\r\n"
				+ "Export-Package: org.eclipse.emf.examples.extlibrary100,\r\n"
				+ " org.eclipse.emf.examples.extlibrary100.impl\r\n"
				+ "Require-Bundle: org.eclipse.emf.ecore\r\n");

		ManifestEngine.reconcileBundleIdentity(mf, "org.eclipse.emf.examples.library.legacy", "JavaSE-17");
		String out = read(mf);

		// Identity restored to the legacy bundle...
		assertTrue(out.contains("Bundle-SymbolicName: org.eclipse.emf.examples.library.legacy;singleton:=true"),
				"BSN restored to the legacy bundle");
		assertTrue(out.contains("Automatic-Module-Name: org.eclipse.emf.examples.library.legacy"),
				"Automatic-Module-Name restored");
		assertTrue(out.contains("Bundle-Name: org.eclipse.emf.examples.library.legacy"), "Bundle-Name restored");
		assertTrue(out.contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"), "EE restored to JavaSE-17");
		assertFalse(out.contains("J2SE-1.5"), "the stale 1.5 EE is gone");
		assertFalse(out.contains("Bundle-SymbolicName: org.eclipse.emf.examples.library;"),
				"the living BSN no longer appears");
		// ...while the generator's useful additions are preserved.
		assertTrue(out.contains("Export-Package: org.eclipse.emf.examples.extlibrary100,")
				&& out.contains(" org.eclipse.emf.examples.extlibrary100.impl"), "Export-Package preserved");
		assertTrue(out.contains("Require-Bundle: org.eclipse.emf.ecore"), "Require-Bundle preserved");

		// Idempotent: a second pass changes nothing.
		ManifestEngine.reconcileBundleIdentity(mf, "org.eclipse.emf.examples.library.legacy", "JavaSE-17");
		assertEquals(out, read(mf), "reconcile is idempotent");
	}
}
