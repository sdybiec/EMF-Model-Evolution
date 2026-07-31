package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Badge;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Overview;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine.Step;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.scaffold.MigratorScaffold;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine;

class LineageOverviewEngineTest {

	private void ecore(Path dir, String nsUri) throws Exception {
		Files.createDirectories(dir);
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
				+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\" nsURI=\"" + nsUri
				+ "\" nsPrefix=\"widget\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\"/>\n"
				+ "</ecore:EPackage>\n";
		Files.write(dir.resolve("widget.ecore"), xml.getBytes(StandardCharsets.UTF_8));
	}

	private EModelSettings settings() {
		return new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets")
				.set(EModelSettings.HOST, "acme.com")
				.set(EModelSettings.MODEL_FILE_BASE_NAME, "widget")
				.set(EModelSettings.MODEL_DIRECTORY, "model")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src");
	}

	@Test
	void buildsVersionsAndBadgesTheSteps(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");

		Overview overview = LineageOverviewEngine.build(root, settings());
		assertEquals("Widget", overview.getModelName());
		assertEquals(java.util.List.of("1.0.0", "2.0.0"), overview.getVersions());
		assertEquals(1, overview.getSteps().size(), "one step 1.0.0 -> 2.0.0");
		Step step = overview.getSteps().get(0);
		assertEquals("1.0.0", step.getFrom());
		assertEquals("2.0.0", step.getTo());
		// No copier/migrator scaffolded -> the step is MISSING.
		assertEquals(Badge.MISSING, step.getBadge());
		assertEquals("http://acme.com/Widget/2.0.0", step.getNsUri(), "target version nsURI");
		assertFalse(step.isTestExists(), "no migration test scaffolded");
		assertEquals(2, overview.getOrderedEcores().size(), "ecores exposed for Mermaid/navigation");
	}

	@Test
	void splitReportsTheFrozenLineageFromLegacyAndResolvesCopiersFromMigration(@TempDir Path reactor)
			throws Exception {
		// A living/legacy/migration reactor: run the Lineage on the living module; the frozen versions live
		// in ../legacy and the copiers/migrators in ../migration.
		Path living = reactor.resolve("model");
		Path legacyCorpus = reactor.resolve("legacy/src/main/resources/model/acme.com/Widget");
		ecore(legacyCorpus.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(legacyCorpus.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		// The step's copier + migrator, scaffolded into the migration module's source root.
		MigratorScaffold.generate(new MigratorSpec().setModelName("Widget").setSourceVersion("1.0.0")
				.setTargetVersion("2.0.0").setBasePackage("com.acme.widgets").setNsUriBase("http://acme.com"),
				reactor.resolve("migration/src/main/java"), false);

		EModelSettings split = new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets")
				.set(EModelSettings.HOST, "acme.com")
				.set(EModelSettings.MODEL_FILE_BASE_NAME, "widget")
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY, "../legacy/src/main/resources/model")
				.set(EModelSettings.MIGRATION_OUTPUT_DIRECTORY, "../migration/src/main/java");
		Files.createDirectories(living);

		Overview overview = LineageOverviewEngine.build(living, split);
		assertEquals(java.util.List.of("1.0.0", "2.0.0"), overview.getVersions(),
				"the frozen lineage is read from the legacy project");
		assertEquals(1, overview.getSteps().size(), "one step 1.0.0 -> 2.0.0");
		assertFalse(overview.getSteps().get(0).getBadge() == Badge.MISSING,
				"the copier + migrator are resolved from the migration project (not MISSING)");
	}

	@Test
	void nullForANonEModelProject(@TempDir Path root) throws Exception {
		assertNull(LineageOverviewEngine.build(root, new EModelSettings()));
	}

	@Test
	void tipVersionIsTheLatestOfTheCorpus(@TempDir Path root) throws Exception {
		// The label decorator's [Cambium · v<tip>] suffix source: the highest version, by version order.
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		ecore(base.resolve("1.1.0"), "http://acme.com/Widget/1.1.0");
		assertEquals("2.0.0", LineageOverviewEngine.tipVersion(root, settings()), "the latest version wins");
	}

	@Test
	void tipVersionIsNullWhenNoModelOrNoCorpus(@TempDir Path root) throws Exception {
		assertNull(LineageOverviewEngine.tipVersion(root, new EModelSettings()), "not an EModel project");
		assertNull(LineageOverviewEngine.tipVersion(root, settings()), "named model but no versioned corpus yet");
	}

	@Test
	void tipVersionIsTheLivingTipEcoresNsUriVersionNotTheStaleCorpusMax(@TempDir Path root) throws Exception {
		// The living tip Ecore's own nsURI is the authoritative current version. After freeze-and-bump the tip
		// advanced to 3.0.0 while the corpus still holds the frozen 1.0.0/2.0.0 — the decorator must show 3.0.0.
		ecore(root.resolve("model"), "http://acme.com/Widget/3.0.0"); // the version-free tip file, nsURI at 3.0.0
		ecore(root.resolve("model/acme.com/Widget/1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(root.resolve("model/acme.com/Widget/2.0.0"), "http://acme.com/Widget/2.0.0");
		assertEquals("3.0.0", LineageOverviewEngine.tipVersion(root, settings()),
				"the living tip nsURI version wins over the frozen corpus max");
	}

	@Test
	void tipVersionFallsBackToTheBaselineForAVersionFreeTip(@TempDir Path root) throws Exception {
		// A freshly-adopted brown-field tip whose nsURI carries no version segment: show the declared baseline.
		ecore(root.resolve("model"), "http://acme.com/Widget"); // version-free nsURI (no trailing version)
		EModelSettings s = settings().set(EModelSettings.BASELINE_VERSION, "1.0.0");
		assertEquals("1.0.0", LineageOverviewEngine.tipVersion(root, s),
				"a version-free tip shows the baseline version");
	}

	@Test
	void singleVersionHasNoSteps(@TempDir Path root) throws Exception {
		ecore(root.resolve("model/acme.com/Widget/1.0.0"), "http://acme.com/Widget/1.0.0");
		Overview overview = LineageOverviewEngine.build(root, settings());
		assertEquals(1, overview.getVersions().size());
		assertTrue(overview.getSteps().isEmpty(), "no steps with a single version");
		assertFalse(overview.getOrderedEcores().isEmpty());
	}
}
