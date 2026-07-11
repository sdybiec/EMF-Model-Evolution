package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RuntimeAdapterScaffoldTest {

	private static final String NS_URI = "http://acme.com/foo/1.0.0";
	private static final String BUILDER_FQN = "com.acme.model.builder.FooEvolutionBuilder";

	@Test
	void rendersAFacadeThatWiresTheEvolutionFromTheGeneratedBuilder() {
		String src = RuntimeAdapterScaffold.renderFacade("Foo", "com.acme.model", NS_URI, "foo", BUILDER_FQN);

		assertTrue(src.contains("package com.acme.model.runtime;"), "in the <basePackage>.runtime package");
		assertTrue(src.contains("public final class FooUpgrade {"), "the facade class");
		assertTrue(src.contains("public static final String NS_URI = \"" + NS_URI + "\";"), "the nsURI constant");
		assertTrue(src.contains("public static final String FILE_EXTENSION = \"foo\";"), "the file-extension constant");

		// The evolution is built from the generated builder — no test-only RegistryEvolutionBuilder.
		assertTrue(src.contains("import com.acme.model.builder.FooEvolutionBuilder;"), "imports the app builder");
		assertTrue(src.contains("new EModelEvolutionBuilderFactory(new FooEvolutionBuilder())"),
				"builds the evolution from the app builder");
		assertFalse(src.contains("RegistryEvolutionBuilder"), "no reference to the test-only registry builder");
		assertFalse(src.contains("EMFPlugin"), "no EMFPlugin env branch");
		assertFalse(src.contains("IEvolutionBuilder"), "no IEvolutionBuilder symbol");

		// The re-emit step: writeEvolutionResource(path) dumps a portable <model>.evolution.
		assertTrue(src.contains("import com.humanfactor.emf.emodel.util.EModelEvolutionUtil;"),
				"imports the evolution util");
		assertTrue(src.contains("public static void writeEvolutionResource(String outputFile) throws Exception {"),
				"the portable re-emit step");
		assertTrue(src.contains("EModelEvolutionUtil.savePortableEModelEvolution(evolution(), outputFile);"),
				"re-emits via the portable serializer");

		// Optional read-mode: -D<basePackage>.evolution.resource=… reads the lineage instead of scanning.
		assertTrue(src.contains("public static final String EVOLUTION_RESOURCE_PROPERTY = \"com.acme.model.evolution.resource\";"),
				"the opt-in system property");
		assertTrue(src.contains("import com.humanfactor.emf.emodel.util.ResourceEvolutionSource;"),
				"imports the resource evolution source");
		assertTrue(src.contains("ResourceEvolutionSource.loadFromClasspath(resource, FooUpgrade.class.getClassLoader())"),
				"evolution() reads the resource when the property is set");
		assertTrue(src.contains("if (System.getProperty(EVOLUTION_RESOURCE_PROPERTY) != null) {"),
				"install() branches on the property");
		assertTrue(src.contains("EModelRegistrySetup.initialize(resourceSet);"),
				"install() still scans in the default (scan) mode");
		assertTrue(src.contains("for (IMigrator migrator : ClasspathMigratorScanner.scan(MIGRATOR_PACKAGE)) {"),
				"resource-mode fallback wires migrators from the migrator package");
		// Stage 2: a current .evolution records migrator class names, so the narrow scan is only a
		// fallback for a pre-stage-2 file — gated on needsMigratorScan.
		assertTrue(src.contains("if (ResourceEvolutionSource.needsMigratorScan(evolution)) {"),
				"resource mode only scans migrators when the file records no class names");

		// The seam it defaults: UpgradingURIConverter over an EModelEvolutionModelUpgrader.
		assertTrue(src.contains("UpgradingURIConverter converter = new UpgradingURIConverter((IModelUpgrader) upgrader);"),
				"the converter seam");
		assertTrue(src.contains("upgrader.setResourceSet(resourceSet);"), "binds the resource set");
		assertTrue(src.contains("upgrader.setValidationPolicy(policy);"), "binds the validation policy");

		// Version detection: nsURI -> version map fed to the evolution-backed extractor (Strategy A).
		assertTrue(src.contains("byNsUri.put(model.getRootEPackage().getNsURI(), model.getVersionId());"),
				"builds the nsURI->version map");
		assertTrue(src.contains("new EvolutionVersionExtractorContentHandler("), "adds the evolution version extractor");

		// The convenience surface the tutorials lean on.
		assertTrue(src.contains("public static ResourceSet upgradingResourceSet()"), "one-call resource set");
		assertTrue(src.contains("public static void install(ResourceSet resourceSet)"), "install over an existing set");
		assertTrue(src.contains("public static String targetContentType()"), "terminal content type");
	}

	@Test
	void rendersAConfigurerThatDelegatesToTheFacade() {
		String src = RuntimeAdapterScaffold.renderConfigurer("Foo", "com.acme.model", "foo");

		assertTrue(src.contains("package com.acme.model.runtime;"), "same runtime package");
		assertTrue(src.contains("public class FooBatchUpgradeConfigurer implements BatchUpgradeConfigurer"),
				"the configurer class");
		assertTrue(src.contains("FooUpgrade.converter(resourceSet, evolution, policy)"), "reuses the facade converter");
		assertTrue(src.contains("return FooUpgrade.targetContentType();"), "reuses the facade content type");
		assertTrue(src.contains("return \"foo\";"), "the file extension");
	}

	@Test
	void writesBothFilesIdempotently(@TempDir Path root) throws Exception {
		Path out = root.resolve("java");
		List<Path> written = RuntimeAdapterScaffold.generate("Foo", "com.acme.model", NS_URI, "foo", BUILDER_FQN, out,
				false);
		assertEquals(2, written.size(), "facade + configurer written");
		Path facade = out.resolve("com/acme/model/runtime/FooUpgrade.java");
		Path configurer = out.resolve("com/acme/model/runtime/FooBatchUpgradeConfigurer.java");
		assertTrue(Files.isRegularFile(facade) && Files.isRegularFile(configurer), "both at the conventional path");

		// Non-destructive: a second run without overwrite writes nothing.
		String before = new String(Files.readAllBytes(facade), StandardCharsets.UTF_8);
		List<Path> second = RuntimeAdapterScaffold.generate("Foo", "com.acme.model", NS_URI, "foo", BUILDER_FQN, out,
				false);
		assertTrue(second.isEmpty(), "existing files are skipped");
		assertEquals(before, new String(Files.readAllBytes(facade), StandardCharsets.UTF_8));
	}

	@Test
	void greenFieldFacadeHasNoLegacyBridge() {
		String src = RuntimeAdapterScaffold.renderFacade("Foo", "com.acme.model", NS_URI, "foo", BUILDER_FQN);
		assertFalse(src.contains("LEGACY_NS_URIS"), "no legacy bridge when no aliases are given");
		assertFalse(src.contains("modelForVersion"), "no legacy helper either");
	}

	@Test
	void reversionFacadeBridgesTheLegacyNsUri() {
		java.util.Map<String, String> legacy = new java.util.LinkedHashMap<String, String>();
		legacy.put("http://acme.com/foo", "1.0.0");
		String src = RuntimeAdapterScaffold.renderFacade("Foo", "com.acme.model", "http://acme.com/foo/1.0.0", "foo",
				BUILDER_FQN, legacy);

		// The legacy nsURI is declared once, as a constant the app can also read.
		assertTrue(src.contains("public static final Map<String, String> LEGACY_NS_URIS;"), "the legacy constant");
		assertTrue(src.contains("legacy.put(\"http://acme.com/foo\", \"1.0.0\");"), "the alias entry");

		// It feeds version detection (so old instances are recognized)...
		assertTrue(src.contains("byNsUri.put(alias.getKey(), model.getVersionId());"), "adds to the version map");
		// ...and package aliasing (so old instances parse into the 1.0.0 package).
		assertTrue(src.contains("resourceSet.getPackageRegistry().put(alias.getKey(), model.getRootEPackage());"),
				"aliases the package registry");
		assertTrue(src.contains("private static EModel modelForVersion("), "resolves the version to its EModel");
	}

	@Test
	void classNamesFollowTheConvention() {
		assertEquals("FooUpgrade", RuntimeAdapterScaffold.facadeClassName("Foo"));
		assertEquals("FooBatchUpgradeConfigurer", RuntimeAdapterScaffold.configurerClassName("Foo"));
		assertNull(null);
	}
}
