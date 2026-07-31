package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.project.EModelSettings;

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
}
