package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.EModelSettings.Role;

class EModelSettingsTest {

	@Test
	void rendersEclipsePrefsAndRoundTrips() {
		String rendered = new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.NS_URI_BASE, "http://acme.com")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets")
				.render();

		assertTrue(rendered.startsWith("eclipse.preferences.version=1\n"), "the Eclipse prefs header");
		// Deterministic: keys are sorted, so the output is stable across runs.
		assertTrue(rendered.indexOf("basePackage=") < rendered.indexOf("modelName="), "keys sorted");
		assertTrue(rendered.contains("nsUriBase=http://acme.com\n"), "value written verbatim");

		EModelSettings parsed = EModelSettings.parse(rendered);
		assertEquals("Widget", parsed.get(EModelSettings.MODEL_NAME));
		assertEquals("http://acme.com", parsed.get(EModelSettings.NS_URI_BASE));
		assertEquals("com.acme.widgets", parsed.get(EModelSettings.BASE_PACKAGE));
	}

	@Test
	void parseIgnoresCommentsBlanksAndTheVersionKey() {
		EModelSettings parsed = EModelSettings.parse(
				"eclipse.preferences.version=1\n# a comment\n\nmodelName=Widget\n! bang comment\n");
		assertEquals("Widget", parsed.get(EModelSettings.MODEL_NAME));
		assertNull(parsed.get("eclipse.preferences.version"), "the version key is not a setting");
	}

	@Test
	void namesAModelIsTheSharedIsEModelProjectPredicate() {
		// The exact contract the menu-gating property tester and the label decorator both answer through:
		// both a modelName and a basePackage must be present and non-blank.
		assertTrue(new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets").namesAModel(), "both present");

		assertFalse(new EModelSettings().namesAModel(), "empty settings do not name a model");
		assertFalse(new EModelSettings().set(EModelSettings.MODEL_NAME, "Widget").namesAModel(),
				"modelName alone is not enough");
		assertFalse(new EModelSettings().set(EModelSettings.BASE_PACKAGE, "com.acme.widgets").namesAModel(),
				"basePackage alone is not enough");
		assertFalse(new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "  ")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets").namesAModel(), "blank does not count");
	}

	@Test
	void roleWireFormRoundTrips() {
		assertEquals("living", Role.LIVING.wire());
		assertEquals("legacy", Role.LEGACY.wire());
		assertEquals("migration", Role.MIGRATION.wire());
		assertEquals(Role.LEGACY, Role.fromWire("legacy"));
		assertEquals(Role.MIGRATION, Role.fromWire("  MIGRATION "), "tolerant of case and whitespace");
		assertNull(Role.fromWire(null), "null token");
		assertNull(Role.fromWire("runtime"), "unknown token");
	}

	@Test
	void roleInfersLivingFromModelNamingWhenNoExplicitRole() {
		// A plain single project, or a split generated before role markers existed, has no cambiumRole but
		// names a model — it is the living project, and it is managed.
		EModelSettings living = new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets");
		assertEquals(Role.LIVING, living.role(), "model-naming settings infer the living role");
		assertTrue(living.isManaged());

		assertNull(new EModelSettings().role(), "settings that manage nothing have no role");
		assertFalse(new EModelSettings().isManaged());
	}

	@Test
	void explicitRoleMarksAManagedSiblingThatDoesNotOwnTheModel() {
		// A legacy/migration sibling is self-describing as managed via cambiumRole, without naming the model.
		EModelSettings legacy = new EModelSettings()
				.set(EModelSettings.ROLE, Role.LEGACY.wire())
				.set(EModelSettings.LIVING_PROJECT_NAME, "widgets-model");
		assertEquals(Role.LEGACY, legacy.role());
		assertTrue(legacy.isManaged(), "a sibling is managed");
		assertFalse(legacy.namesAModel(), "but it does not own the living model");
		assertEquals("widgets-model", legacy.get(EModelSettings.LIVING_PROJECT_NAME));

		// An explicit role wins even if model-naming settings are somehow also present.
		EModelSettings both = new EModelSettings()
				.set(EModelSettings.ROLE, Role.MIGRATION.wire())
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets");
		assertEquals(Role.MIGRATION, both.role(), "explicit role overrides the inferred living role");
	}
}
