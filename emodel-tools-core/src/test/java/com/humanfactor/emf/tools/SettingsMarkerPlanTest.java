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

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.EModelSettings.Role;
import com.humanfactor.emf.tools.render.SettingsMarkerPlan;

class SettingsMarkerPlanTest {

	private static void write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
	}

	private static EModelSettings settingsAt(Path moduleRoot) throws Exception {
		return EModelSettings.parse(new String(
				Files.readAllBytes(moduleRoot.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8));
	}

	@Test
	void repairsMissingSiblingMarkersBackPointingToTheLivingProject(@TempDir Path root) throws Exception {
		// A split generated before role markers existed: the living project has its settings (with projectName),
		// the siblings have none. The plan should create both siblings' markers.
		Path living = root.resolve("model");
		Path legacy = root.resolve("legacy");
		Path migration = root.resolve("migration");
		write(living.resolve(EModelSettings.SETTINGS_PATH), new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widget")
				.set(EModelSettings.PROJECT_NAME, "widgets-model").render());

		SettingsMarkerPlan plan = SettingsMarkerPlan.forSplit(living, legacy, migration);
		assertFalse(plan.isClean(), "both sibling markers are missing");
		assertEquals(2, plan.changed().size());

		List<Path> written = plan.apply();
		assertEquals(2, written.size(), "creates the two sibling markers");

		assertEquals(Role.LEGACY, settingsAt(legacy).role());
		assertEquals("widgets-model", settingsAt(legacy).get(EModelSettings.LIVING_PROJECT_NAME),
				"back-pointer read from the living project's own projectName (right for preserve-original too)");
		assertEquals(Role.MIGRATION, settingsAt(migration).role());

		// Re-running is clean and idempotent — nothing more to write.
		SettingsMarkerPlan again = SettingsMarkerPlan.forSplit(living, legacy, migration);
		assertTrue(again.isClean(), "markers now present");
		assertTrue(again.apply().isEmpty());
	}

	@Test
	void preservesExistingSiblingSettingsWhileSettingTheMarker(@TempDir Path root) throws Exception {
		Path living = root.resolve("model");
		Path legacy = root.resolve("legacy");
		write(living.resolve(EModelSettings.SETTINGS_PATH),
				new EModelSettings().set(EModelSettings.PROJECT_NAME, "widgets-model").render());
		// The legacy project already carries an unrelated setting but no role marker.
		write(legacy.resolve(EModelSettings.SETTINGS_PATH),
				new EModelSettings().set(EModelSettings.OUTPUT_DIRECTORY, "src").render());

		SettingsMarkerPlan.forSplit(living, legacy, null).apply();

		EModelSettings legacySettings = settingsAt(legacy);
		assertEquals(Role.LEGACY, legacySettings.role(), "the marker is set");
		assertEquals("src", legacySettings.get(EModelSettings.OUTPUT_DIRECTORY), "the pre-existing setting is preserved");
	}
}
