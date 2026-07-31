package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;

class AdoptionScaffoldTest {

	@Test
	void rendersABaseCopierMatchingTheScaffoldDefault() {
		// The generated per-step copiers extend Base<Model>VersionCopier by default (MigratorSpec).
		assertEquals("BaseFooVersionCopier", new MigratorSpec().setModelName("Foo").getCopierBaseClass());

		String src = AdoptionScaffold.renderBaseCopier("Foo", "com.acme.model", "http://acme.com/foo");
		assertTrue(src.contains("package com.acme.model.upgrade;"), "in the <basePackage>.upgrade package");
		assertTrue(src.contains("public abstract class BaseFooVersionCopier extends NameMatchingVersionCopier"),
				"the expected base copier class");
		assertTrue(src.contains("public BaseFooVersionCopier(EModel targetEModel)"), "the ctor");
		assertTrue(src.contains("protected MetadataExtractor getMetadataExtractor()"), "the metadata hook");
		// The version/packageId are read by the trailing-segment convention (last / second-to-last),
		// the same one the write side uses — no derived offsets. Matches the generated evolution builder.
		assertTrue(src.contains("new TrailingSegmentMetadataExtractor()"), "the shared trailing-segment extractor");
	}

	@Test
	void baseCopierExtractorIsDepthIndependent() {
		// §11.6: the trailing-segment extractor reads per-URI, so a deeper nsURI renders the SAME extractor —
		// no offsets to shift. This is what lets one extractor handle packages at different nsURI depths.
		String shallow = AdoptionScaffold.renderBaseCopier("Foo", "com.acme.model", "http://acme.com/foo");
		String deep = AdoptionScaffold.renderBaseCopier("Foo", "com.acme.model", "http://acme.com/models/foo");
		assertTrue(shallow.contains("new TrailingSegmentMetadataExtractor()"), "shallow nsURI");
		assertTrue(deep.contains("new TrailingSegmentMetadataExtractor()"), "deeper nsURI renders the same extractor");
	}

	@Test
	void appendsTheVersionForAConventionalNsUri() {
		// Strategy B: a version-free nsURI gains the version as a new last segment.
		assertEquals("http://acme.com/foo/1.0.0", AdoptionScaffold.conventionalNsUri("http://acme.com/foo", "1.0.0"));
		assertEquals("http://acme.com/foo/1.0.0", AdoptionScaffold.conventionalNsUri("http://acme.com/foo/", "1.0.0"));
		// Idempotent: an already-versioned nsURI at the same version is left as-is.
		assertEquals("http://acme.com/foo/1.0.0",
				AdoptionScaffold.conventionalNsUri("http://acme.com/foo/1.0.0", "1.0.0"));
		// Re-versioning an already-versioned nsURI REPLACES the trailing version, never appends a second one.
		assertEquals("http://acme.com/foo/2.0.0",
				AdoptionScaffold.conventionalNsUri("http://acme.com/foo/1.0.0", "2.0.0"));
		assertEquals("http://acme.com/foo/2.0.0",
				AdoptionScaffold.conventionalNsUri("http://acme.com/foo/1.0.0/", "2.0.0"));
	}

	@Test
	void reVersionsTheEcoreNsUriInPlaceIdempotently(@TempDir Path root) throws Exception {
		Path ecore = root.resolve("foo.ecore");
		Files.write(ecore, ("<ecore:EPackage name=\"foo\" nsURI=\"http://acme.com/foo\" nsPrefix=\"foo\"/>")
				.getBytes(StandardCharsets.UTF_8));

		assertTrue(AdoptionScaffold.rewriteEcoreNsUri(ecore, "http://acme.com/foo", "http://acme.com/foo/1.0.0"),
				"the nsURI was rewritten");
		String after = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		assertTrue(after.contains("nsURI=\"http://acme.com/foo/1.0.0\""), "carries the conventional nsURI");

		// Idempotent: re-running finds nothing to change.
		assertFalse(AdoptionScaffold.rewriteEcoreNsUri(ecore, "http://acme.com/foo", "http://acme.com/foo/1.0.0"),
				"second run is a no-op");
	}

	@Test
	void rendersAScanDerivedEvolutionBuilder() {
		String src = AdoptionScaffold.renderEvolutionBuilder("Foo", "com.acme.model", "http://acme.com/foo", "foo",
				"1.0.0", "com.acme.foo");
		assertTrue(src.contains("package com.acme.model.builder;"), "in the <basePackage>.builder package");
		assertTrue(src.contains("public class FooEvolutionBuilder extends BaseEvolutionBuilder"), "the builder class");
		// packageId is the nsURI segment (the framework reads http://host/packageId/version).
		assertTrue(src.contains("private static final String PACKAGE_ID = \"foo\";"), "packageId = the nsURI segment");
		assertTrue(src.contains("private static final String NS_URI_VERSION_PREFIX = \"http://acme.com/foo\";"),
				"the version prefix");
		assertTrue(src.contains("private static final String MIGRATOR_PACKAGE = \"com.acme.model.migrator\";"),
				"scans the migrator package");
		// The version/packageId come from the nsURI's trailing segments (last / second-to-last) — no offsets.
		assertTrue(src.contains("new TrailingSegmentMetadataExtractor()"), "the shared trailing-segment extractor");
		assertTrue(src.contains("return NS_URI_VERSION_PREFIX + \"/\\\\d+\\\\.\\\\d+\\\\.\\\\d+$\";"),
				"the version regex");
		assertTrue(src.contains("buildEModelsFromScan(PACKAGE_ID, MIGRATOR_PACKAGE);"), "scan-derived buildEModels");
		assertTrue(src.contains("projectNames.add(\"com.acme.foo\");"), "the runtime project to scan");
		// The builder consumes the authored overlay for options + extra content handlers.
		assertTrue(src.contains("private final FooEvolutionOverlay overlay = new FooEvolutionOverlay();"),
				"holds the authored overlay");
		assertTrue(src.contains("protected EvolutionOptionOverlay getOptionOverlay() {")
				&& src.contains("return overlay;"), "options come from the overlay");
		assertTrue(src.contains("protected List<ContentHandlerDefinition> getContentHandlerDefinitions() {")
				&& src.contains("super.getContentHandlerDefinitions()") && src.contains("overlay.contentHandlers()"),
				"the overlay's content handlers are appended to the derived default");
	}

	@Test
	void rendersAnEvolutionOverlaySeededWithTheFrameworkDefaults() {
		String src = AdoptionScaffold.renderEvolutionOverlay("Foo", "com.acme.model");
		assertTrue(src.contains("package com.acme.model.builder;"), "in the <basePackage>.builder package");
		assertTrue(src.contains("public class FooEvolutionOverlay implements EvolutionOverlay"), "the overlay class");
		// Option keys seed from the framework defaults, so the vocabulary is unchanged until the owner edits.
		assertTrue(src.contains("DefaultEvolutionOptionOverlay.INSTANCE.loadOptionKeys()"), "seeds load key defaults");
		assertTrue(src.contains("DefaultEvolutionOptionOverlay.INSTANCE.saveOptionKeys()"), "seeds save key defaults");
		// Option VALUES seed the common migration defaults as editable data — the load/save SerializationOptions
		// the builder projects onto each version's ResourceDescriptor.
		assertTrue(src.contains("public List<SerializationOptionDefinition> loadOptions() {"), "load option-values method");
		assertTrue(src.contains(
				"LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, OptionDataType.BOOLEAN, \"true\""),
				"seeds record-unknown-feature load value");
		assertTrue(src.contains(
				"LoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION, OptionDataType.BOOLEAN, \"true\""),
				"seeds defer-idref load value");
		assertTrue(src.contains("public List<SerializationOptionDefinition> saveOptions() {"), "save option-values method");
		assertTrue(src.contains("SaveOptionKeyType.OPTION_ENCODING, OptionDataType.STRING, \"UTF-8\""),
				"seeds UTF-8 save value");
		// Extra content handlers default to none (the builder still derives the primary one).
		assertTrue(src.contains("public List<ContentHandlerDefinition> contentHandlers() {")
				&& src.contains("return Collections.emptyList();"), "no extra content handlers by default");
	}

	@Test
	void defersSaveOptionsToAGeneratedResourceWhenTheGenmodelGeneratesOne() {
		// A brown-field model whose genmodel generates a FooResourceImpl: the overlay must NOT hardcode the
		// save encoding (that would silently override the developer's getDefaultSaveOptions during migration).
		String src = AdoptionScaffold.renderEvolutionOverlay("Foo", "com.acme.model", true);
		assertTrue(src.contains("public List<SerializationOptionDefinition> saveOptions() {"), "save option method");
		assertFalse(src.contains("SaveOptionKeyType.OPTION_ENCODING"),
				"the overlay defers the save encoding to the generated FooResourceImpl");
		assertTrue(src.contains("FooResourceImpl"), "the deferral comment names the generated Resource");
		// The migration-specific LOAD options stay — the generated Resource would not set them.
		assertTrue(src.contains("LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, OptionDataType.BOOLEAN, \"true\""),
				"migration load tolerance is still seeded even with a generated Resource");
		// The default (no generated Resource) still owns the save encoding.
		assertTrue(AdoptionScaffold.renderEvolutionOverlay("Foo", "com.acme.model", false)
				.contains("SaveOptionKeyType.OPTION_ENCODING, OptionDataType.STRING, \"UTF-8\""),
				"with no generated Resource the overlay owns the save encoding");
	}

	@Test
	void writesTheEvolutionOverlayIdempotently(@TempDir Path root) throws Exception {
		Path out = root.resolve("java");
		Path written = AdoptionScaffold.generateEvolutionOverlay("Foo", "com.acme.model", out, false);
		assertTrue(written != null && Files.isRegularFile(written), "overlay written");
		assertTrue(written.endsWith(Paths.get("com", "acme", "model", "builder", "FooEvolutionOverlay.java")),
				"conventional path");
		assertNull(AdoptionScaffold.generateEvolutionOverlay("Foo", "com.acme.model", out, false),
				"existing file is skipped");
	}

	@Test
	void rendersAVersionFreeBaselineBuilderThatDeclaresTheTipVersion() {
		// Strategy A: the tip keeps its version-free nsURI but is declared at the baseline version.
		String src = AdoptionScaffold.renderEvolutionBuilder("Foo", "com.acme.model", "http://acme.com/foo", "foo",
				"1.0.0", java.util.Collections.singletonList("com.acme.foo"), true);
		assertTrue(src.contains("import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor."
				+ "BaselineMetadataExtractor;"), "imports the baseline extractor");
		assertTrue(src.contains("private static final String BASELINE_VERSION = \"1.0.0\";"), "declares the baseline");
		assertTrue(src.contains("new BaselineMetadataExtractor(segments, NS_URI_VERSION_PREFIX, BASELINE_VERSION)"),
				"wraps the segment extractor so the version-free tip is scanned as the baseline");
		// The content-handler pattern admits the bare tip nsURI as well as any versioned corpus entry.
		assertTrue(src.contains("java.util.regex.Pattern.quote(NS_URI_VERSION_PREFIX)")
				&& src.contains("(?:/\\\\d+\\\\.\\\\d+\\\\.\\\\d+)?)$"), "widened nsURI pattern");
	}

	@Test
	void versionedBuilderOmitsTheBaselineDeclaration() {
		// The default (versioned) rendering is unchanged: no baseline wiring leaks in.
		String src = AdoptionScaffold.renderEvolutionBuilder("Foo", "com.acme.model", "http://acme.com/foo", "foo",
				"1.0.0", "com.acme.foo");
		assertFalse(src.contains("BaselineMetadataExtractor"), "no baseline extractor");
		assertFalse(src.contains("BASELINE_VERSION"), "no baseline constant");
	}

	@Test
	void readsThePackageIdAsTheLastNsUriSegment() {
		// The packageId is the last segment of the version-free prefix — the second-to-last of a versioned
		// nsURI. (The read-side extractor no longer needs derived offsets; see baseCopierExtractorIsDepthIndependent.)
		assertEquals("foo", AdoptionScaffold.lastSegment("http://acme.com/models/foo"));
		assertEquals("foo", AdoptionScaffold.lastSegment("http://acme.com/foo"));
	}

	@Test
	void writesTheEvolutionBuilderIdempotently(@TempDir Path root) throws Exception {
		Path out = root.resolve("java");
		Path written = AdoptionScaffold.generateEvolutionBuilder("Foo", "com.acme.model", "http://acme.com/foo", "foo",
				"1.0.0", "com.acme.foo", out, false);
		assertTrue(written != null && Files.isRegularFile(written), "builder written");
		// Compare path elements, not the string form, so the separator (\ on Windows) does not matter.
		assertTrue(written.endsWith(Paths.get("com", "acme", "model", "builder", "FooEvolutionBuilder.java")),
				"conventional path");
		assertNull(AdoptionScaffold.generateEvolutionBuilder("Foo", "com.acme.model", "http://acme.com/foo", "foo",
				"1.0.0", "com.acme.foo", out, false), "existing file is skipped");
	}

	@Test
	void writesTheBaseCopierIdempotently(@TempDir Path root) throws Exception {
		Path out = root.resolve("java");
		Path written = AdoptionScaffold.generateBaseCopier("Foo", "com.acme.model", "http://acme.com/foo", out, false);
		assertTrue(written != null && Files.isRegularFile(written), "base copier written");
		assertTrue(written.endsWith(Paths.get("com", "acme", "model", "upgrade", "BaseFooVersionCopier.java")),
				"at the conventional path");

		// Non-destructive: a second run does not clobber it.
		String before = new String(Files.readAllBytes(written), StandardCharsets.UTF_8);
		assertNull(AdoptionScaffold.generateBaseCopier("Foo", "com.acme.model", "http://acme.com/foo", out, false),
				"existing file is skipped");
		assertEquals(before, new String(Files.readAllBytes(written), StandardCharsets.UTF_8));
	}
}
