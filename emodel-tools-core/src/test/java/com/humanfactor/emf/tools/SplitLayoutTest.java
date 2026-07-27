package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitLayoutTest {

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
