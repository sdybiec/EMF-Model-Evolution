package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import com.humanfactor.emf.tools.identity.PackageCoordinate;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.project.ProjectLayout;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;

class PackageCoordinateTest {

	// ---- green-field: authority present, segment == model name ----------------------------------------

	@Test
	void parsesAGreenFieldNsUriIntoItsFourFacts() throws Exception {
		PackageCoordinate c = PackageCoordinate.parse("http://acme.com/Widget/2.3.0");
		assertEquals("http://acme.com", c.base(), "base is everything before the segment");
		assertEquals("acme.com", c.host(), "authority is the corpus host");
		assertEquals("Widget", c.segment());
		assertEquals(Version.parse("2.3.0"), c.version());
		assertEquals("http://acme.com/Widget/2.3.0", c.nsUri());
		assertEquals("http://acme.com/Widget", c.versionPrefix());
	}

	// ---- brown-field: authority-less, segment != model name -------------------------------------------

	@Test
	void parsesABrownFieldAuthorityLessNsUriKeepingTheOriginalSegment() throws Exception {
		PackageCoordinate c = PackageCoordinate.parse(
				"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0");
		assertEquals("http:///org/eclipse/emf/examples/library", c.base());
		// No authority -> the base's last path segment is the corpus host (so frozen dirs don't collide).
		assertEquals("library", c.host());
		// The segment keeps the original packageId, NOT the model name (EXTLibrary) — the fix for the
		// empty-packageEvolutions bug lived exactly here.
		assertEquals("extlibrary.ecore", c.segment());
		assertEquals("1.0.0", c.version().toString());
	}

	// ---- round-tripping (the property that would have caught the segment-offset bug) ------------------

	@Test
	void nsUriRoundTripsThroughParse() throws Exception {
		List<String> uris = Arrays.asList(
				"http://acme.com/Widget/2.3.0",
				"http://www.humanfactor.com/Library/0.5.0",
				"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0",
				"http://example.com/deep/path/Model/10.20.30");
		for (String uri : uris) {
			assertEquals(uri, PackageCoordinate.parse(uri).nsUri(), "round-trips: " + uri);
		}
	}

	@Test
	void ofThenParseYieldsAnEqualCoordinate() throws Exception {
		// of() takes the base WITHOUT the segment (segment is a separate argument).
		PackageCoordinate built = PackageCoordinate.of("http://acme.com", "Widget", Version.parse("2.3.0"));
		assertEquals("http://acme.com/Widget/2.3.0", built.nsUri());
		assertEquals("acme.com", built.host());
		assertEquals(built, PackageCoordinate.parse(built.nsUri()), "of(...) and parse(nsUri) agree");
	}

	@Test
	void aTrailingSlashIsIgnored() throws Exception {
		assertEquals(PackageCoordinate.parse("http://acme.com/Widget/2.3.0"),
				PackageCoordinate.parse("http://acme.com/Widget/2.3.0/"));
	}

	// ---- the freeze-and-bump primitive ----------------------------------------------------------------

	@Test
	void withVersionAdvancesOnlyTheVersion() throws Exception {
		PackageCoordinate tip = PackageCoordinate.parse("http://acme.com/Widget/2.3.0");
		PackageCoordinate bumped = tip.withVersion(Version.parse("3.0.0"));
		assertEquals("http://acme.com/Widget/3.0.0", bumped.nsUri());
		assertEquals(tip.base(), bumped.base());
		assertEquals(tip.host(), bumped.host());
		assertEquals(tip.segment(), bumped.segment());
	}

	// ---- rejection cases ------------------------------------------------------------------------------

	@Test
	void parseRejectsAUriWithoutAVersionOrSegment() {
		assertThrows(ScaffoldException.class, () -> PackageCoordinate.parse("http://acme.com/Widget"));
		assertThrows(ScaffoldException.class, () -> PackageCoordinate.parse("Widget/2.3.0"));
		assertThrows(ScaffoldException.class, () -> PackageCoordinate.parse("http://acme.com/Widget/notAVersion"));
		assertThrows(ScaffoldException.class, () -> PackageCoordinate.parse(null));
	}

	// ---- value semantics ------------------------------------------------------------------------------

	@Test
	void equalsAndHashCodeAreValueBased() throws Exception {
		PackageCoordinate a = PackageCoordinate.parse("http://acme.com/Widget/2.3.0");
		PackageCoordinate b = PackageCoordinate.parse("http://acme.com/Widget/2.3.0");
		PackageCoordinate c = PackageCoordinate.parse("http://acme.com/Widget/2.4.0");
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
		assertNotEquals(a, c);
	}

	// ---- DELEGATION GUARDS: the old helpers now route through PackageCoordinate; these pin that ---------
	// (they proved equivalence before the callers were switched, and now guard against a divergent re-inline)

	@Test
	void hostOfMatchesProjectLayoutCorpusHost() {
		List<String> bases = Arrays.asList(
				"http://acme.com/Widget",
				"http://www.humanfactor.com/Library",
				"http:///org/eclipse/emf/examples/library",
				"http:///org/eclipse/emf/examples/library/extlibrary.ecore",
				"https://sub.domain.example.org/a/b/c",
				"urn:example");
		for (String base : bases) {
			assertEquals(ProjectLayout.corpusHost(base), PackageCoordinate.hostOf(base),
					"hostOf must equal the ProjectLayout.corpusHost it consolidates: " + base);
		}
	}

	@Test
	void versionPrefixOfMatchesAdoptionScaffoldNsUriVersionPrefixOf() {
		List<String> uris = Arrays.asList(
				"http://acme.com/Widget/2.3.0",           // versioned -> stripped
				"http://acme.com/Widget",                 // already version-free -> unchanged
				"http://acme.com/Widget/2.3.0/",          // trailing slash
				"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0",
				"http:///org/eclipse/emf/examples/library/extlibrary.ecore");
		for (String uri : uris) {
			assertEquals(AdoptionScaffold.nsUriVersionPrefixOf(uri), PackageCoordinate.versionPrefixOf(uri),
					"versionPrefixOf must equal the AdoptionScaffold helper it consolidates: " + uri);
		}
	}

	@Test
	void versionPrefixMatchesTheStaticVersionPrefixOfForAParsedCoordinate() throws Exception {
		String uri = "http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0";
		assertEquals(PackageCoordinate.versionPrefixOf(uri), PackageCoordinate.parse(uri).versionPrefix(),
				"the instance versionPrefix() agrees with the string-in/string-out helper");
	}

	@Test
	void isVersionFreeAgreesWithTheParseability() {
		assertTrue(PackageCoordinate.isVersionFree("http://acme.com/Widget"));
		assertFalse(PackageCoordinate.isVersionFree("http://acme.com/Widget/2.3.0"));
		assertFalse(PackageCoordinate.isVersionFree("http://acme.com/Widget/2.3.0/"));
	}
}
