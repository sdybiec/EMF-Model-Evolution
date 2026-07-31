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
import com.humanfactor.emf.tools.project.GenmodelDiscovery;

class GenmodelDiscoveryTest {

	private static void write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void findsTheLivingTipAndSplitLegacyGenmodelsFromSettings(@TempDir Path root) throws Exception {
		// A split living project: the tip genmodel under model/, frozen versions' genmodels in the sibling
		// legacy project (../legacy/model), routed via the living settings.
		Path living = root.resolve("model-project");
		write(living.resolve("model/demo.genmodel"), "<genmodel/>\n");
		write(root.resolve("legacy/model/example.com/Demo/1.0.0/demo.genmodel"), "<genmodel/>\n");
		write(root.resolve("legacy/model/example.com/Demo/2.0.0/demo.genmodel"), "<genmodel/>\n");
		EModelSettings settings = new EModelSettings()
				.set(EModelSettings.MODEL_DIRECTORY, "model")
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY, "../legacy/model");

		List<Path> genmodels = GenmodelDiscovery.findGenmodels(living, settings);

		assertEquals(3, genmodels.size(), "the tip + two frozen genmodels are found");
		assertTrue(genmodels.contains(living.resolve("model/demo.genmodel").normalize()), "tip genmodel");
		assertTrue(genmodels.contains(root.resolve("legacy/model/example.com/Demo/1.0.0/demo.genmodel").normalize()),
				"frozen 1.0.0 genmodel from the sibling legacy project");
	}

	@Test
	void fallsBackToConventionalDirsWhenSettingsAreAbsent(@TempDir Path root) throws Exception {
		write(root.resolve("model/widget.genmodel"), "<genmodel/>\n");
		List<Path> genmodels = GenmodelDiscovery.findGenmodels(root, null);
		assertEquals(1, genmodels.size());
		assertTrue(genmodels.get(0).endsWith("model/widget.genmodel"));
	}

	@Test
	void whollyScansAsALastResortButSkipsBuildOutput(@TempDir Path root) throws Exception {
		// A non-conventional model dir, plus a stale copy under bin/ that must NOT be picked up.
		write(root.resolve("schemas/thing.genmodel"), "<genmodel/>\n");
		write(root.resolve("bin/schemas/thing.genmodel"), "<genmodel/>\n");
		List<Path> genmodels = GenmodelDiscovery.findGenmodels(root, new EModelSettings());
		assertEquals(1, genmodels.size(), "the whole-tree fallback finds the real genmodel only");
		assertTrue(genmodels.get(0).endsWith("schemas/thing.genmodel"), "the source genmodel");
		assertFalse(genmodels.get(0).toString().contains("/bin/"), "the built copy under bin/ is skipped");
	}

	@Test
	void readsTheResourceTypeAndWhetherResourceClassesAreGenerated(@TempDir Path root) throws Exception {
		// A genmodel that generates XMI Resource classes (the EMF sample convention).
		Path xmi = root.resolve("with.genmodel");
		write(xmi, "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\">\n"
				+ "  <genPackages prefix=\"Widget\" resource=\"XMI\" basePackage=\"com.acme\"/>\n"
				+ "</genmodel:GenModel>\n");
		assertEquals("XMI", GenmodelDiscovery.resourceType(xmi));
		assertTrue(GenmodelDiscovery.generatesResourceClasses(xmi), "XMI generates Resource classes");

		// A genmodel with no resource attribute — EMF generates no Resource classes (ResourceType None).
		Path none = root.resolve("without.genmodel");
		write(none, "<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\">\n"
				+ "  <genPackages prefix=\"Widget\" basePackage=\"com.acme\"/>\n"
				+ "</genmodel:GenModel>\n");
		assertEquals("None", GenmodelDiscovery.resourceType(none), "absent resource attribute means None");
		assertFalse(GenmodelDiscovery.generatesResourceClasses(none));

		// A missing/unreadable genmodel is None (no generated Resource to reconcile with).
		assertEquals("None", GenmodelDiscovery.resourceType(root.resolve("missing.genmodel")));
		assertFalse(GenmodelDiscovery.generatesResourceClasses(root.resolve("missing.genmodel")));
	}
}
