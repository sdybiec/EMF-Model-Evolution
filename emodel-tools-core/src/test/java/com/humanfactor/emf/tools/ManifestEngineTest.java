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
import com.humanfactor.emf.tools.render.ManifestEngine;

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
	void removesStaleExportedPackagesKeepingTheOthers(@TempDir Path root) throws Exception {
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Bundle-SymbolicName: org.eclipse.emf.examples.library;singleton:=true\r\n"
				+ "Export-Package: org.eclipse.emf.examples.extlibrary,\r\n"
				+ " org.eclipse.emf.examples.upgrade,\r\n"
				+ " org.eclipse.emf.examples.builder\r\n"
				+ "Require-Bundle: org.eclipse.emf.ecore\r\n");

		java.util.List<String> removed = ManifestEngine.removeExportedPackages(mf, Arrays.asList(
				"org.eclipse.emf.examples.upgrade", "org.eclipse.emf.examples.builder"));
		String out = read(mf);

		assertTrue(removed.contains("org.eclipse.emf.examples.upgrade")
				&& removed.contains("org.eclipse.emf.examples.builder"), "the two stale exports are reported");
		assertFalse(out.contains("org.eclipse.emf.examples.upgrade"), "the upgrade export is gone");
		assertFalse(out.contains("org.eclipse.emf.examples.builder"), "the builder export is gone");
		assertTrue(out.contains("Export-Package: org.eclipse.emf.examples.extlibrary"),
				"the living model export is kept");
		assertTrue(out.contains("Require-Bundle: org.eclipse.emf.ecore"), "the rest of the manifest is preserved");
	}

	@Test
	void ensureMinimumExecutionEnvironmentRaisesLowerKeepsHigherAddsWhenAbsentAndNoOpsForMaven(@TempDir Path root)
			throws Exception {
		// A lower BREE (the legacy extlibrary example ships J2SE-1.5) is raised to the floor.
		Path low = write(root.resolve("low/META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Bundle-SymbolicName: org.eclipse.emf.examples.library\r\n"
				+ "Bundle-RequiredExecutionEnvironment: J2SE-1.5\r\n"
				+ "Require-Bundle: org.eclipse.emf.ecore\r\n");
		assertTrue(ManifestEngine.ensureMinimumExecutionEnvironment(low, "JavaSE-17"), "a lower BREE is raised");
		String rawLow = read(low);
		assertTrue(rawLow.contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"), "raised to the floor:\n" + rawLow);
		assertFalse(rawLow.contains("J2SE-1.5"), "the old lower EE is gone");
		assertTrue(rawLow.contains("Require-Bundle: org.eclipse.emf.ecore"), "the rest of the manifest is preserved");

		// An already-sufficient BREE (JavaSE-21) is left untouched.
		Path high = write(root.resolve("high/META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\nBundle-RequiredExecutionEnvironment: JavaSE-21\r\n");
		assertFalse(ManifestEngine.ensureMinimumExecutionEnvironment(high, "JavaSE-17"), "a higher BREE is not lowered");
		assertTrue(read(high).contains("JavaSE-21"), "JavaSE-21 stays");

		// Absent header -> added.
		Path none = write(root.resolve("none/META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\nBundle-SymbolicName: acme\r\n");
		assertTrue(ManifestEngine.ensureMinimumExecutionEnvironment(none, "JavaSE-17"), "an absent BREE is added");
		assertTrue(read(none).contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"), "BREE header added");

		// No manifest (a Maven project) -> no-op.
		assertFalse(ManifestEngine.ensureMinimumExecutionEnvironment(root.resolve("nope/MANIFEST.MF"), "JavaSE-17"),
				"absent manifest is left alone");
	}

	@Test
	void removeExportedPackagesAlsoStripsSubpackagesButNotSiblingPrefixes(@TempDir Path root) throws Exception {
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Export-Package: org.eclipse.emf.examples.extlibrary,\r\n"
				+ " org.eclipse.emf.examples.extlibrary100,\r\n"
				+ " org.eclipse.emf.examples.extlibrary100.impl,\r\n"
				+ " org.eclipse.emf.examples.extlibrary100.util\r\n");

		java.util.List<String> removed = ManifestEngine.removeExportedPackages(mf,
				Collections.singletonList("org.eclipse.emf.examples.extlibrary100"));
		String out = read(mf);

		assertTrue(removed.contains("org.eclipse.emf.examples.extlibrary100")
				&& removed.contains("org.eclipse.emf.examples.extlibrary100.impl")
				&& removed.contains("org.eclipse.emf.examples.extlibrary100.util"),
				"the package and its subpackages are all reported removed: " + removed);
		assertFalse(out.contains("extlibrary100"), "the version-stamped package + subpackages are gone");
		assertTrue(out.contains("org.eclipse.emf.examples.extlibrary"),
				"the sibling tip package (a prefix, not a subpackage) is kept:\n" + out);
	}

	@Test
	void ensureExportPackageAddsMissingCreatesHeaderIsIdempotentAndNoOpsWhenAbsent(@TempDir Path root)
			throws Exception {
		// No header yet -> create it with all packages.
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Bundle-SymbolicName: widgets.legacy;singleton:=true\r\n"
				+ "Require-Bundle: org.eclipse.emf.ecore\r\n");
		ManifestEngine.Result created = ManifestEngine.ensureExportPackage(mf,
				Arrays.asList("com.acme.widget.widget100", "com.acme.widget.widget100.impl"));
		String out = read(mf);
		assertTrue(created.isChanged(), "the two packages were added");
		assertTrue(out.contains("Export-Package: com.acme.widget.widget100")
				&& out.contains("com.acme.widget.widget100.impl"), "both packages exported:\n" + out);
		assertTrue(out.contains("Require-Bundle: org.eclipse.emf.ecore"), "the rest of the manifest is preserved");

		// Re-invoking with an overlapping set adds only the missing one (idempotent).
		ManifestEngine.Result again = ManifestEngine.ensureExportPackage(mf,
				Arrays.asList("com.acme.widget.widget100", "com.acme.widget.widget100.util"));
		assertEquals(Collections.singletonList("com.acme.widget.widget100.util"), again.getAdded(),
				"only the genuinely new package is added");

		// No MANIFEST.MF (a Maven module) -> present=false, no write.
		assertFalse(ManifestEngine.ensureExportPackage(root.resolve("nope/MANIFEST.MF"),
				Collections.singletonList("x")).isPresent(), "absent manifest reports not-present");
	}

	@Test
	void removeExportedPackagesDropsTheHeaderWhenEmptyAndNoOpsWhenAbsent(@TempDir Path root) throws Exception {
		Path mf = write(root.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\r\n"
				+ "Bundle-SymbolicName: com.acme.widget\r\n"
				+ "Export-Package: com.acme.widget.upgrade\r\n");
		ManifestEngine.removeExportedPackages(mf, Collections.singletonList("com.acme.widget.upgrade"));
		assertFalse(read(mf).contains("Export-Package"), "an emptied Export-Package header is dropped");

		// No MANIFEST.MF (a Maven project) -> no-op, empty result.
		assertTrue(ManifestEngine.removeExportedPackages(root.resolve("nope/MANIFEST.MF"),
				Collections.singletonList("x")).isEmpty(), "absent manifest is left alone");
	}
}
