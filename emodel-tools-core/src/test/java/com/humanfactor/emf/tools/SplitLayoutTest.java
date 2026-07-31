package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.SplitLayout;

class SplitLayoutTest {

	// ---- generated-code package + FQN derivation: one home, three project shapes ----

	private static EModelSettings nativePdeSplit() {
		// A native-PDE split records MIGRATION_BASE_PACKAGE (packages track each bundle's name) + OUTPUT_DIRECTORY=src.
		return new EModelSettings().set(EModelSettings.MODEL_NAME, "EXTLibrary")
				.set(EModelSettings.BASE_PACKAGE, "org.eclipse.emf.examples.library")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src")
				.set(EModelSettings.MIGRATION_OUTPUT_DIRECTORY, "../org.eclipse.emf.examples.library.migration/src")
				.set(EModelSettings.MIGRATION_BASE_PACKAGE, "org.eclipse.emf.examples.library.migration")
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY, "../org.eclipse.emf.examples.library.legacy/model");
	}

	private static EModelSettings mavenSplit() {
		// Maven/Tycho splits share the base package across modules — no MIGRATION_BASE_PACKAGE.
		return new EModelSettings().set(EModelSettings.MODEL_NAME, "Demo")
				.set(EModelSettings.BASE_PACKAGE, "com.example.demo")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src/main/java")
				.set(EModelSettings.MIGRATION_OUTPUT_DIRECTORY, "../migration/src/main/java")
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY, "../legacy/src/main/resources/model");
	}

	private static EModelSettings single() {
		return new EModelSettings().set(EModelSettings.MODEL_NAME, "Demo")
				.set(EModelSettings.BASE_PACKAGE, "com.example.demo").set(EModelSettings.OUTPUT_DIRECTORY, "src");
	}

	@Test
	void nativePdeIsDetectedFromTheSourceFolderSetting() {
		assertTrue(SplitLayout.isNativePde(nativePdeSplit()), "OUTPUT_DIRECTORY=src -> native PDE");
		assertFalse(SplitLayout.isNativePde(mavenSplit()), "src/main/java -> Maven/Tycho");
	}

	@Test
	void migrationBasePackageAndBuilderFqnFollowTheMigrationBundleOnPde() {
		assertEquals("org.eclipse.emf.examples.library.migration", SplitLayout.migrationBasePackage(nativePdeSplit()));
		assertEquals("org.eclipse.emf.examples.library.migration.builder.EXTLibraryEvolutionBuilder",
				SplitLayout.evolutionBuilderFqn(nativePdeSplit()));
	}

	@Test
	void migrationBasePackageFallsBackToTheSharedBaseWhenNotAPdeSplit() {
		assertEquals("com.example.demo", SplitLayout.migrationBasePackage(mavenSplit()));
		assertEquals("com.example.demo.builder.DemoEvolutionBuilder", SplitLayout.evolutionBuilderFqn(mavenSplit()));
		assertEquals("com.example.demo", SplitLayout.migrationBasePackage(single()));
		assertEquals("com.example.demo.builder.DemoEvolutionBuilder", SplitLayout.evolutionBuilderFqn(single()));
	}

	@Test
	void runtimeFacadeSitsInTheRuntimeBundlesOwnPackageOnlyForANativePdeSplit() {
		// Native-PDE split: the facade lives in the dedicated runtime project (livingProjectName + .runtime).
		String pdeProject = "org.eclipse.emf.examples.library";
		assertEquals("org.eclipse.emf.examples.library.runtime.EXTLibraryUpgrade",
				SplitLayout.runtimeFacadeFqn(nativePdeSplit(), pdeProject));
		assertEquals("org.eclipse.emf.examples.library.runtime.EXTLibraryBatchUpgradeConfigurer",
				SplitLayout.batchUpgradeConfigurerFqn(nativePdeSplit(), pdeProject));
		// Maven/Tycho split + single: facade shares the base package (project name is irrelevant).
		assertEquals("com.example.demo.runtime.DemoUpgrade", SplitLayout.runtimeFacadeFqn(mavenSplit(), "demo-model"));
		assertEquals("com.example.demo.runtime.DemoUpgrade", SplitLayout.runtimeFacadeFqn(single(), "demo"));
	}

	@Test
	void fqnDerivationIsBlankWhenTheBaseIsUnknown() {
		assertEquals("", SplitLayout.runtimeFacadeFqn(new EModelSettings(), "x"));
		assertEquals("", SplitLayout.batchUpgradeConfigurerFqn(new EModelSettings(), "x"));
	}

	@Test
	void corpusDirectoryDetectsOffTheNsUriSegmentNotTheModelName(@TempDir Path root) throws Exception {
		// Brown-field: the nsURI segment (extlibrary) differs from the model name (EXTLibrary), and the corpus
		// lives under the SEGMENT — so keying detection off the model name would miss it.
		Files.createDirectories(root.resolve("model/acme.com/extlibrary"));
		EModelSettings brownfield = new EModelSettings().set(EModelSettings.MODEL_NAME, "EXTLibrary")
				.set(EModelSettings.NS_URI_SEGMENT, "extlibrary").set(EModelSettings.BASE_PACKAGE, "org.acme.lib");
		assertEquals("extlibrary", SplitLayout.corpusSegment(brownfield));
		assertEquals(root.resolve("model"), SplitLayout.corpusDirectory(root, brownfield, "acme.com"),
				"corpus detected under the segment folder, not <model>/acme.com/EXTLibrary");

		// Green-field: no NS_URI_SEGMENT recorded -> the segment IS the model name.
		assertEquals("Widget", SplitLayout.corpusSegment(new EModelSettings().set(EModelSettings.MODEL_NAME, "Widget")));
	}

	@Test
	void copierDirectoryPointsAtTheMigrationModuleOnASplitSoWriteAndOpenAgree(@TempDir Path root) throws Exception {
		// The copier/migrator directory (where freeze-and-bump writes, new-migrator writes, and Open Copier reads)
		// resolves to the migration module on a split — relative to the living project's root.
		Path living = root.resolve("org.eclipse.emf.examples.library");
		EModelSettings split = nativePdeSplit();
		assertEquals(root.resolve("org.eclipse.emf.examples.library.migration/src").normalize(),
				SplitLayout.copierDirectory(living, split, split.get(EModelSettings.BASE_PACKAGE)),
				"split -> the migration module's source root");

		// A copier's Java file is then <copierDir>/<migrationPkg>/... — the one location the three actions share.
		String pkg = new MigratorSpec().setBasePackage(SplitLayout.migrationBasePackage(split)).getCopierPackage();
		assertTrue(pkg.startsWith("org.eclipse.emf.examples.library.migration"),
				"the copier package is under the migration bundle: " + pkg);
	}

	@Test
	void isSplitPresentGatesOnTheModulesEXISTINGNotJustTheSettings(@TempDir Path root) throws Exception {
		// A preserve-original split records the sibling module dirs in the (untouched) living project's
		// settings, relative to its root.
		Path living = root.resolve("library");
		Files.createDirectories(living);
		Files.createDirectories(root.resolve("reactor/legacy/model"));
		Files.createDirectories(root.resolve("reactor/migration/src"));
		EModelSettings settings = new EModelSettings()
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY, "../reactor/legacy/model")
				.set(EModelSettings.MIGRATION_OUTPUT_DIRECTORY, "../reactor/migration/src");

		// The settings-only view always reports a split...
		assertTrue(SplitLayout.isSplit(settings), "settings name the split");
		// ...and while the generated modules exist, so does the existence-aware view.
		assertTrue(SplitLayout.isSplitPresent(living, settings), "the split modules are present on disk");

		// The developer deletes the generated reactor to regenerate it (the reported scenario).
		deleteRecursively(root.resolve("reactor"));

		// The settings are now stale — isSplit still says "split", but isSplitPresent recognizes the modules
		// are gone, so a re-split is no longer blocked.
		assertTrue(SplitLayout.isSplit(settings), "stale settings still name the split");
		assertFalse(SplitLayout.isSplitPresent(living, settings),
				"the split modules were deleted, so the project is no longer a live split (re-split is allowed)");
	}

	@Test
	void isSplitPresentIsFalseForAPlainProject(@TempDir Path root) throws Exception {
		assertFalse(SplitLayout.isSplitPresent(root, new EModelSettings()), "no split settings -> not a split");
	}

	private static void deleteRecursively(Path dir) throws Exception {
		if (!Files.exists(dir)) {
			return;
		}
		try (java.util.stream.Stream<Path> walk = Files.walk(dir)) {
			walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.delete(p);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
		}
	}
}
