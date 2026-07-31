package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.identity.Identifiers;
import com.humanfactor.emf.tools.identity.LegacyAliases;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.SplitLayout;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;

/**
 * Pins the shared adopt / legacy-alias / base-name derivations that were previously re-implemented (and
 * <b>divergently</b>) across the mojo and the Adopt wizard.
 */
class AdoptionAndAliasUtilTest {

	// ---- AdoptionScaffold.isVersionFree: the authoritative Version.parse rule, not a looser regex ----

	@Test
	void versionedNsUrisAreNotVersionFree() {
		assertFalse(AdoptionScaffold.isVersionFree("http://acme.com/foo/1.0.0"));
		assertFalse(AdoptionScaffold.isVersionFree("http://acme.com/foo/1.0.0/")); // trailing slash tolerated
	}

	@Test
	void versionFreeBaselineHasNoParseableTrailingSegment() {
		assertTrue(AdoptionScaffold.isVersionFree("http://acme.com/foo"));
		assertTrue(AdoptionScaffold.isVersionFree("http:///org/eclipse/emf/examples/library"));
	}

	@Test
	void isVersionFreeMatchesVersionParseWhereTheOldRegexDiverged() {
		// The wizard's old \d+\.\d+\.\d+ regex rejected 2-part / qualifier'd versions, disagreeing with the mojo.
		// Whatever Version.parse accepts is "versioned"; whatever it rejects is "version-free" — one rule now.
		for (String seg : new String[] { "1.0", "1", "1.0.0.qualifier", "2.1.5" }) {
			boolean parses;
			try {
				Version.parse(seg);
				parses = true;
			} catch (ScaffoldException e) {
				parses = false;
			}
			assertEquals(!parses, AdoptionScaffold.isVersionFree("http://acme.com/foo/" + seg),
					"isVersionFree must mirror Version.parse for segment " + seg);
		}
	}

	@Test
	void versionPrefixIsTheFullNsUriWhenVersionFreeElseTheBase() {
		assertEquals("http://acme.com/foo",
				AdoptionScaffold.versionPrefix("http://acme.com/foo/", "http://acme.com")); // version-free
		assertEquals("http://acme.com/foo",
				AdoptionScaffold.versionPrefix("http://acme.com/foo/1.0.0", "http://acme.com/foo")); // versioned -> base
	}

	// ---- LegacyAliases: one strict parser (throws on malformed, supports multiple entries) ----

	@Test
	void legacyAliasesParseMultipleEntriesKeyingOnLastEquals() {
		Map<String, String> a = LegacyAliases.parse("http://acme.com/a=1.0.0, http://acme.com/b=2.0.0");
		assertEquals(2, a.size());
		assertEquals("1.0.0", a.get("http://acme.com/a"));
		assertEquals("2.0.0", a.get("http://acme.com/b"));
	}

	@Test
	void legacyAliasesBlankIsEmptyAndMalformedThrows() {
		assertTrue(LegacyAliases.parse(null).isEmpty());
		assertTrue(LegacyAliases.parse("   ").isEmpty());
		assertThrows(IllegalArgumentException.class, () -> LegacyAliases.parse("http://acme.com/no-version"));
		assertThrows(IllegalArgumentException.class, () -> LegacyAliases.parse("=1.0.0"));
		assertEquals("http://acme.com/foo=1.0.0", LegacyAliases.format("http://acme.com/foo", "1.0.0"));
	}

	// ---- SplitLayout.modelFileBaseName + Identifiers ----

	@Test
	void modelFileBaseNameDefaultsToLowerCasedModel() {
		assertEquals("widget", SplitLayout.modelFileBaseName(new EModelSettings().set(EModelSettings.MODEL_NAME, "Widget")));
		assertEquals("lib", SplitLayout.modelFileBaseName(new EModelSettings().set(EModelSettings.MODEL_NAME, "EXTLibrary")
				.set(EModelSettings.MODEL_FILE_BASE_NAME, "lib")));
	}

	@Test
	void identifierValidatorsRejectBadInput() {
		assertThrows(ScaffoldException.class, () -> Identifiers.requireIdentifier("f", ""));
		assertThrows(ScaffoldException.class, () -> Identifiers.requireIdentifier("f", "1bad"));
		assertThrows(ScaffoldException.class, () -> Identifiers.requirePackage("f", "com..bad"));
		// Valid inputs do not throw.
		try {
			Identifiers.requireIdentifier("f", "Widget");
			Identifiers.requirePackage("f", "com.acme.widget");
		} catch (ScaffoldException e) {
			throw new AssertionError("valid input rejected", e);
		}
	}
}
