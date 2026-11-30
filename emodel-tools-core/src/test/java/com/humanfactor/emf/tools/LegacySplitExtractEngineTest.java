package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.SplitLayout;
import com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine;
import com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap;
import com.humanfactor.emf.tools.engine.LegacySplitExtractEngine;
import com.humanfactor.emf.tools.engine.LineageOverviewEngine;

class LegacySplitExtractEngineTest {

	private EModelProjectSpec spec() {
		return new EModelProjectSpec().setGroupId("com.acme").setArtifactId("widgets")
				.setBasePackage("com.acme.widget").setModelName("Widget").setInitialVersion("1.0.0")
				.setNsUriBase("http://acme.com").setHost("acme.com").setModelFileBaseName("widget");
	}

	private static void write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
	}

	private static String read(Path root, String rel) throws Exception {
		return new String(Files.readAllBytes(root.resolve(rel)), StandardCharsets.UTF_8);
	}

	/** A single-project live-model layout: version-free tip, two frozen versions, generated + logic packages. */
	private Path singleProject(Path root) throws Exception {
		String model = "src/main/resources/model";
		// Living tip (version-free) at the corpus root, nsURI at 3.0.0.
		write(root.resolve(model + "/widget.ecore"),
				"<ecore:EPackage name=\"widget\" nsURI=\"http://acme.com/Widget/3.0.0\"/>\n");
		write(root.resolve(model + "/widget.genmodel"), "<genmodel/>\n");
		// Frozen versions under <host>/<Model>/<version>/, each with its snapshot genmodel. A freeze-in-place
		// (the common pre-split flow) stamps each frozen genmodel's modelDirectory at the project the freeze ran
		// in — here the single living project "widgets" — so the split must re-home them onto the legacy bundle.
		write(root.resolve(model + "/acme.com/Widget/1.0.0/widget.ecore"),
				"<ecore:EPackage name=\"widget100\" nsURI=\"http://acme.com/Widget/1.0.0\"/>\n");
		write(root.resolve(model + "/acme.com/Widget/1.0.0/widget.genmodel"),
				"<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\""
				+ " modelDirectory=\"/widgets/src/main/java\" modelPluginID=\"com.acme.widget\"/>\n");
		write(root.resolve(model + "/acme.com/Widget/2.0.0/widget.ecore"),
				"<ecore:EPackage name=\"widget200\" nsURI=\"http://acme.com/Widget/2.0.0\"/>\n");
		write(root.resolve(model + "/acme.com/Widget/2.0.0/widget.genmodel"),
				"<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\""
				+ " modelDirectory=\"/widgets/src/main/java\" modelPluginID=\"com.acme.widget\"/>\n");
		// A realistic plugin.xml: a frozen dynamic_package (1.0.0), the step migrator, and the terminal
		// (3.0.0) emodel_evolution wiring — the three point types the extract partitions across the modules.
		write(root.resolve("src/main/resources/plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "    <resource uri=\"http://acme.com/Widget/1.0.0\" location=\"model/acme.com/Widget/1.0.0/widget.ecore\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "    <migrator migrator=\"com.acme.widget.migrator.WidgetMigratorV1_0_0\""
				+ " source-package-uri=\"http://acme.com/Widget/1.0.0\" target-package-uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource uri=\"http://acme.com/Widget/3.0.0\" location=\"widget.evolution\"/>\n"
				+ "  </extension>\n</plugin>\n");
		write(root.resolve("src/main/resources/widget.evolution"), "<evolution/>\n");
		// Generated code: living package (widget), frozen snapshots (widget100/200), and the logic packages.
		String java = "src/main/java/com/acme/widget";
		write(root.resolve(java + "/widget/Widget.java"), "package com.acme.widget.widget;\n");
		write(root.resolve(java + "/widget100/Widget.java"), "package com.acme.widget.widget100;\n");
		write(root.resolve(java + "/widget200/Widget.java"), "package com.acme.widget.widget200;\n");
		write(root.resolve(java + "/upgrade/BaseWidgetVersionCopier.java"), "package com.acme.widget.upgrade;\n");
		write(root.resolve(java + "/migrator/WidgetMigratorV1_0_0.java"), "package com.acme.widget.migrator;\n");
		write(root.resolve(java + "/builder/WidgetEvolutionBuilder.java"),
				"package com.acme.widget.builder;\n// projectNames.add(\"widgets\");\n");
		write(root.resolve(java + "/runtime/WidgetUpgrade.java"), "package com.acme.widget.runtime;\n");
		return root;
	}

	@Test
	void extractsLegacyAndMigrationOutOfASingleProjectIntoAThreeModuleReactor(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");

		LegacySplitExtractEngine.Result result = LegacySplitExtractEngine.extract(source, spec(), target);

		// Living module: only the version-free tip and the living generated package.
		assertTrue(Files.exists(target.resolve("model/src/main/resources/model/widget.ecore")), "tip ecore -> living");
		assertTrue(Files.exists(target.resolve("model/src/main/resources/model/widget.genmodel")), "tip genmodel -> living");
		assertTrue(Files.exists(target.resolve("model/src/main/java/com/acme/widget/widget/Widget.java")),
				"living generated package -> living module");
		assertFalse(Files.exists(target.resolve("model/src/main/java/com/acme/widget/widget200")),
				"a frozen snapshot package is NOT in the living module");
		assertFalse(Files.exists(target.resolve("model/src/main/resources/model/acme.com")),
				"the frozen corpus is NOT in the living module");

		// Legacy module: the frozen corpus, the version-stamped generated packages, and plugin.xml.
		assertTrue(Files.exists(target.resolve("legacy/src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore")),
				"frozen 1.0.0 corpus -> legacy");
		assertTrue(Files.exists(target.resolve("legacy/src/main/resources/model/acme.com/Widget/2.0.0/widget.ecore")),
				"frozen 2.0.0 corpus -> legacy");
		assertTrue(Files.exists(target.resolve("legacy/src/main/java/com/acme/widget/widget100/Widget.java"))
				&& Files.exists(target.resolve("legacy/src/main/java/com/acme/widget/widget200/Widget.java")),
				"version-stamped generated packages -> legacy");
		assertTrue(Files.exists(target.resolve("legacy/src/main/resources/plugin.xml")), "plugin.xml -> legacy");

		// Migration module: the copier/migrator/runtime packages, and a regenerated builder naming both projects.
		assertTrue(Files.exists(target.resolve("migration/src/main/java/com/acme/widget/upgrade/BaseWidgetVersionCopier.java")),
				"copier package -> migration");
		assertTrue(Files.exists(target.resolve("migration/src/main/java/com/acme/widget/migrator/WidgetMigratorV1_0_0.java")),
				"migrator package -> migration");
		assertTrue(Files.exists(target.resolve("migration/src/main/java/com/acme/widget/runtime/WidgetUpgrade.java")),
				"runtime package -> migration");
		String builder = new String(Files.readAllBytes(
				target.resolve("migration/src/main/java/com/acme/widget/builder/WidgetEvolutionBuilder.java")),
				StandardCharsets.UTF_8);
		assertTrue(builder.contains("projectNames.add(\"widgets-model\")")
				&& builder.contains("projectNames.add(\"widgets-legacy\")"),
				"the builder is regenerated to name both the living and legacy projects");
		assertFalse(builder.contains("// projectNames.add(\"widgets\")"), "the old single-project builder is replaced");
		// The builder references <Model>EvolutionOverlay, so the split must regenerate the overlay too.
		assertTrue(Files.exists(
				target.resolve("migration/src/main/java/com/acme/widget/builder/WidgetEvolutionOverlay.java")),
				"the evolution overlay is regenerated alongside the builder");

		// The reactor is complete: parent aggregates three modules; the living settings carry the split roots.
		String parent = new String(Files.readAllBytes(target.resolve("pom.xml")), StandardCharsets.UTF_8);
		assertTrue(parent.contains("<module>model</module>") && parent.contains("<module>legacy</module>")
				&& parent.contains("<module>migration</module>"), "parent aggregates the three modules");
		EModelSettings settings = EModelSettings.parse(new String(
				Files.readAllBytes(target.resolve("model/.settings/" + EModelSettings.QUALIFIER + ".prefs")),
				StandardCharsets.UTF_8));
		assertTrue("widgets-legacy".equals(settings.get(EModelSettings.LEGACY_PROJECT_NAME)),
				"living settings name the legacy project");

		// Classification is reported, and the source project is left untouched (non-destructive).
		assertTrue(result.getLegacyPackages().contains("widget200"), "widget200 classified legacy");
		assertTrue(result.getLivingPackages().contains("widget"), "widget classified living");
		assertTrue(result.getMigrationPackages().contains("upgrade"), "upgrade classified migration");
		assertTrue(Files.exists(source.resolve("src/main/java/com/acme/widget/widget200/Widget.java")),
				"the source project is preserved (copy, not move)");
	}

	/**
	 * Regression: a freeze-in-place stamps each frozen genmodel's {@code modelDirectory} at the project the
	 * freeze ran in — the living project. Copied verbatim into the legacy module, a later <i>Generate Model
	 * Code</i> would then emit the frozen legacy types back into the living project. The split must re-home each
	 * frozen genmodel onto the legacy bundle so codegen lands there.
	 */
	@Test
	void reHomesFrozenGenmodelsOntoTheLegacyBundleSoCodegenLandsThere(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");

		LegacySplitExtractEngine.extract(source, spec(), target);

		for (String v : new String[] { "1.0.0", "2.0.0" }) {
			Path frozen = target.resolve("legacy/src/main/resources/model/acme.com/Widget/" + v + "/widget.genmodel");
			assertTrue(Files.exists(frozen), "frozen " + v + " genmodel -> legacy");
			String xml = new String(Files.readAllBytes(frozen), StandardCharsets.UTF_8);
			assertTrue(xml.contains("modelDirectory=\"/widgets-legacy/src/main/java\""),
					"frozen " + v + " genmodel is re-homed onto the legacy project, not left pointing at living: " + xml);
			assertTrue(xml.contains("modelPluginID=\"widgets-legacy\""),
					"frozen " + v + " genmodel's plug-in id is re-stamped to the legacy bundle: " + xml);
		}
		// The living tip's own genmodel stays in the living module, untouched by the legacy re-home.
		assertTrue(Files.exists(target.resolve("model/src/main/resources/model/widget.genmodel")),
				"the living tip genmodel stays with the living module");
	}

	@Test
	void stampsRoleMarkersOnAllThreeModulesSoTheGroupIsSelfDescribing(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");

		LegacySplitExtractEngine.extract(source, spec(), target);

		// The living module leads the group: it owns the model and is explicitly the living role.
		EModelSettings living = EModelSettings.parse(read(target, "model/" + EModelSettings.SETTINGS_PATH));
		assertEquals(EModelSettings.Role.LIVING, living.role(), "the model module is the living role");
		assertTrue(living.namesAModel(), "the living module owns the model");
		assertEquals("widgets-model", living.get(EModelSettings.PROJECT_NAME));

		// Each sibling is self-describing as managed via its role marker, back-pointing to the living project,
		// without itself naming the model — so it reads as part of the group but does not enable model authoring.
		EModelSettings legacy = EModelSettings.parse(read(target, "legacy/" + EModelSettings.SETTINGS_PATH));
		assertEquals(EModelSettings.Role.LEGACY, legacy.role(), "the legacy module is the legacy role");
		assertTrue(legacy.isManaged(), "the legacy module is managed");
		assertFalse(legacy.namesAModel(), "but the legacy module does not own the model");
		assertEquals("widgets-model", legacy.get(EModelSettings.LIVING_PROJECT_NAME), "back-pointer to the living project");

		EModelSettings migration = EModelSettings.parse(read(target, "migration/" + EModelSettings.SETTINGS_PATH));
		assertEquals(EModelSettings.Role.MIGRATION, migration.role(), "the migration module is the migration role");
		assertTrue(migration.isManaged());
		assertFalse(migration.namesAModel());
		assertEquals("widgets-model", migration.get(EModelSettings.LIVING_PROJECT_NAME));
	}

	/**
	 * A brown-field PDE layout (the EMF sample): the model dir is {@code model/}, the tip is
	 * {@code extlibrary.ecore}, and the frozen corpus lives under {@code library/extlibrary.ecore/<v>/} —
	 * so the corpus host ({@code library}) and segment ({@code extlibrary.ecore}) are NEITHER the model
	 * name ({@code EXTLibrary}) nor derivable from a spec whose host is blank (adopted before that setting).
	 */
	@Test
	void isSplittableAndExtractsABrownfieldCorpusWhoseHostAndSegmentAreNotTheModelName(@TempDir Path root)
			throws Exception {
		Path source = root.resolve("source");
		String m = "model";
		write(source.resolve(m + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(m + "/extlibrary.genmodel"), "<genmodel/>\n");
		write(source.resolve(m + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		write(source.resolve("plugin.xml"), "<?xml version=\"1.0\"?>\n<plugin/>\n");
		// PDE source layout: code under src/ (not src/main/java), model under model/ (not src/main/resources).
		String java = "src/org/eclipse/emf/examples";
		write(source.resolve(java + "/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve(java + "/extlibrary100/Book.java"), "package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve(java + "/upgrade/BaseEXTLibraryVersionCopier.java"),
				"package org.eclipse.emf.examples.upgrade;\n");
		write(source.resolve(java + "/builder/EXTLibraryEvolutionBuilder.java"),
				"package org.eclipse.emf.examples.builder;\n");

		// Spec as the handler would build it from a pre-fix adopt: host blank, segment not carried.
		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary");

		assertTrue(LegacySplitExtractEngine.isSplittable(source, "", "EXTLibrary", "extlibrary"),
				"the brown-field corpus is recognized without host/segment from settings");

		LegacySplitExtractEngine.extract(source, spec, root.resolve("target"));

		// Regardless of the PDE source layout, the reactor modules use the Maven layout their scaffolds declare.
		assertTrue(Files.exists(root.resolve("target/model/src/main/resources/model/extlibrary.ecore")),
				"tip ecore -> living, under the Maven src/main/resources/model");
		assertTrue(Files.exists(root.resolve(
				"target/legacy/src/main/resources/model/library/extlibrary.ecore/1.0.0/extlibrary.ecore")),
				"frozen 1.0.0 corpus -> legacy under host 'library' + segment 'extlibrary.ecore'");
		assertTrue(Files.exists(root.resolve("target/model/src/main/java/org/eclipse/emf/examples/extlibrary/Book.java")),
				"living generated package -> living module's Maven src/main/java");
		assertTrue(Files.exists(
				root.resolve("target/legacy/src/main/java/org/eclipse/emf/examples/extlibrary100/Book.java")),
				"version-stamped package -> legacy module's Maven src/main/java");

		// Every module has the two source folders its .classpath declares (no "missing required source folder").
		for (String module : new String[] { "model", "legacy", "migration" }) {
			assertTrue(Files.isDirectory(root.resolve("target/" + module + "/src/main/java")),
					module + " has src/main/java");
			assertTrue(Files.isDirectory(root.resolve("target/" + module + "/src/main/resources")),
					module + " has src/main/resources");
		}
	}

	@Test
	void theSpecDefaultsToTheToolingsOwnFrameworkVersionNotAStalePlaceholder() {
		// A generated project must depend on the framework version that produced it, so the compiled
		// classes (EModelUpgrades, EModelEvolutionUtil.reemitPortableEModelEvolution, …) actually exist —
		// not a hard-coded placeholder (once 1.0.0-SNAPSHOT, which resolved to a framework that predated
		// them). So the default must be the version Maven filtered into the tooling's own resource. (Not
		// "anything but 1.0.0-SNAPSHOT": since the reset to 1.0.0 that is the framework's real version.)
		String v = new EModelProjectSpec().getEmodelVersion();
		assertTrue(v != null && !v.trim().isEmpty() && !v.contains("${"), "emodelVersion resolves to a real version");
		java.util.Properties tooling = new java.util.Properties();
		try (java.io.InputStream in = EModelProjectSpec.class
				.getResourceAsStream("/com/humanfactor/emf/tools/emodel-tooling.properties")) {
			tooling.load(in);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		assertEquals(tooling.getProperty("emodelVersion"), v, "emodelVersion is the tooling's own build version");
		// An explicit version (e.g. from a Maven source project's pom) still wins.
		assertTrue("9.9.9".equals(new EModelProjectSpec().setEmodelVersion("9.9.9").getEmodelVersion()),
				"an explicit emodelVersion overrides the default");
	}

	@Test
	void splitsPluginXmlAcrossTheModulesByExtensionPoint(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");

		LegacySplitExtractEngine.extract(source, spec(), target);

		String living = readIfExists(target.resolve("model/src/main/resources/plugin.xml"));
		String legacy = readIfExists(target.resolve("legacy/src/main/resources/plugin.xml"));
		String migration = readIfExists(target.resolve("migration/src/main/resources/plugin.xml"));

		// The terminal emodel_evolution wiring goes to the living module (and the .evolution it names).
		assertTrue(living.contains("emodel_evolution") && living.contains("http://acme.com/Widget/3.0.0"),
				"terminal emodel_evolution -> living plugin.xml");
		assertFalse(living.contains("dynamic_package") || living.contains("emodel_migrator"),
				"the living plugin.xml carries only the terminal evolution wiring");
		assertTrue(Files.exists(target.resolve("model/src/main/resources/widget.evolution")),
				"the .evolution the terminal wiring names ships from the living module");

		// The frozen versions' package registrations go to the legacy module.
		assertTrue(legacy.contains("dynamic_package") && legacy.contains("http://acme.com/Widget/1.0.0"),
				"frozen dynamic_package -> legacy plugin.xml");
		assertFalse(legacy.contains("emodel_evolution") || legacy.contains("emodel_migrator"),
				"the legacy plugin.xml carries no evolution or migrator wiring");

		// The migrator declarations go to the migration module (whose classes they name).
		assertTrue(migration.contains("emodel_migrator")
				&& migration.contains("com.acme.widget.migrator.WidgetMigratorV1_0_0"),
				"emodel_migrator -> migration plugin.xml (its classes live there)");
	}

	private static String readIfExists(Path p) throws Exception {
		return Files.isRegularFile(p) ? new String(Files.readAllBytes(p), StandardCharsets.UTF_8) : "";
	}

	@Test
	void splitPreservesForeignExtensionsWhileCanonicalizingTheManagedOnes(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		// Give the source a foreign extension the framework does not own; it carries no terminal uri, so the
		// routing sends it to the legacy bundle. The projection must re-render the managed extensions canonically
		// while leaving the foreign one (and its child) intact.
		write(source.resolve("src/main/resources/plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"org.example.custom.thing\">\n"
				+ "      <config value=\"keep-me\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "      <resource uri=\"http://acme.com/Widget/1.0.0\" location=\"model/acme.com/Widget/1.0.0/widget.ecore\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource uri=\"http://acme.com/Widget/3.0.0\" location=\"widget.evolution\"/>\n"
				+ "   </extension>\n</plugin>\n");

		LegacySplitExtractEngine.extract(source, spec(), root.resolve("target"));

		String legacy = readIfExists(root.resolve("target/legacy/src/main/resources/plugin.xml"));
		assertTrue(legacy.contains("point=\"org.example.custom.thing\""),
				"the foreign extension is preserved in the split output:\n" + legacy);
		assertTrue(legacy.contains("<config value=\"keep-me\"/>"), "its foreign child is preserved");
		// The managed dynamic_package is still there, in the projection's canonical form.
		assertTrue(legacy.contains("point=\"org.eclipse.emf.ecore.dynamic_package\"")
				&& legacy.contains("uri=\"http://acme.com/Widget/1.0.0\""), "the managed dynamic_package survives");
		assertFalse(legacy.contains("\n\n"), "no blank lines in the split output:\n" + legacy);
	}

	@Test
	void isSplittableRecognizesALiveModelProjectButNotAFlatOrVersionedCorpusOne(@TempDir Path root) throws Exception {
		// A live-model project (version-free tip at the corpus root) is splittable.
		Path live = singleProject(root.resolve("live"));
		assertTrue(LegacySplitExtractEngine.isSplittable(live, "acme.com", "Widget", "widget"),
				"a version-free tip -> splittable");

		// A flat single-version PDE-style model (a bare model/widget.ecore, no versioned corpus) is not.
		Path flat = root.resolve("flat");
		write(flat.resolve("model/widget.ecore"),
				"<ecore:EPackage name=\"widget\" nsURI=\"http://acme.com/Widget/1.0.0\"/>\n");
		assertFalse(LegacySplitExtractEngine.isSplittable(flat, "acme.com", "Widget", "widget"),
				"a flat single-version model has no detectable corpus tip -> not splittable");

		// A wrong modelFileBaseName (the tip is widget.ecore, not model.ecore) is not splittable either.
		assertFalse(LegacySplitExtractEngine.isSplittable(live, "acme.com", "Widget", "model"),
				"a mismatched modelFileBaseName -> not splittable");
	}

	@Test
	void preserveOriginalKeepsTheSourceAsLivingAndGeneratesOnlyLegacyMigrationSiblings(@TempDir Path root)
			throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path reactor = root.resolve("reactor");

		LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		// No generated model module: the ORIGINAL is the living module, untouched (its tip + living package stay).
		assertFalse(Files.exists(reactor.resolve("model")), "preserve-original writes no generated model module");
		assertTrue(Files.exists(source.resolve("src/main/resources/model/widget.ecore")),
				"the original's living tip is left in place");
		assertTrue(Files.exists(source.resolve("src/main/java/com/acme/widget/widget/Widget.java")),
				"the original's living generated package is left in place");

		// The two generated siblings live under the reactor and the parent aggregates only them.
		assertTrue(Files.exists(reactor.resolve("legacy/src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore")),
				"frozen corpus -> the legacy sibling");
		assertTrue(Files.exists(reactor.resolve("migration/src/main/java/com/acme/widget/builder/WidgetEvolutionBuilder.java")),
				"the evolution builder -> the migration sibling");
		String parent = new String(Files.readAllBytes(reactor.resolve("pom.xml")), StandardCharsets.UTF_8);
		assertTrue(parent.contains("<module>legacy</module>") && parent.contains("<module>migration</module>"),
				"the reactor aggregates the two generated siblings");
		assertFalse(parent.contains("<module>model</module>"), "no model module in a preserve-original reactor");

		// The builder names the ORIGINAL (widgets, not widgets-model) as the living project + widgets-legacy.
		String builder = new String(Files.readAllBytes(
				reactor.resolve("migration/src/main/java/com/acme/widget/builder/WidgetEvolutionBuilder.java")),
				StandardCharsets.UTF_8);
		assertTrue(builder.contains("projectNames.add(\"widgets\")") && builder.contains("projectNames.add(\"widgets-legacy\")"),
				"the builder names the preserved original + the legacy sibling");

		// The one additive edit to the original: a .settings that routes freeze-and-bump to the siblings.
		EModelSettings settings = EModelSettings.parse(new String(
				Files.readAllBytes(source.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8));
		assertTrue("widgets".equals(settings.get(EModelSettings.PROJECT_NAME)),
				"the original is recorded as the living project");
		assertTrue("widgets-legacy".equals(settings.get(EModelSettings.LEGACY_PROJECT_NAME)),
				"the living settings name the legacy sibling");
		String legacyDir = settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY);
		assertTrue(legacyDir != null && legacyDir.contains("reactor/legacy") && legacyDir.startsWith(".."),
				"the legacy dir is a relative route from the original to the sibling: " + legacyDir);
	}

	/** A brown-field single project: model {@code EXTLibrary} but nsURI segment {@code extlibrary} (they differ). */
	private Path brownfieldProject(Path root) throws Exception {
		String model = "src/main/resources/model";
		write(root.resolve(model + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http://acme.com/extlibrary/3.0.0\"/>\n");
		write(root.resolve(model + "/extlibrary.genmodel"), "<genmodel/>\n");
		for (String v : new String[] { "1.0.0", "2.0.0" }) {
			write(root.resolve(model + "/acme.com/extlibrary/" + v + "/extlibrary.ecore"),
					"<ecore:EPackage name=\"extlibrary" + v.replace(".", "") + "\" nsURI=\"http://acme.com/extlibrary/"
							+ v + "\"/>\n");
			write(root.resolve(model + "/acme.com/extlibrary/" + v + "/extlibrary.genmodel"),
					"<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\""
							+ " modelDirectory=\"/extlibrary/src/main/java\" modelPluginID=\"com.acme.extlibrary\"/>\n");
		}
		write(root.resolve("src/main/resources/plugin.xml"),
				"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
						+ "  <extension point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
						+ "    <resource uri=\"http://acme.com/extlibrary/1.0.0\" location=\"model/acme.com/extlibrary/1.0.0/extlibrary.ecore\"/>\n"
						+ "  </extension>\n</plugin>\n");
		write(root.resolve("src/main/java/com/acme/extlibrary/extlibrary/EXTLibrary.java"),
				"package com.acme.extlibrary.extlibrary;\n");
		write(root.resolve("src/main/java/com/acme/extlibrary/extlibrary100/EXTLibrary.java"),
				"package com.acme.extlibrary.extlibrary100;\n");
		write(root.resolve("src/main/java/com/acme/extlibrary/extlibrary200/EXTLibrary.java"),
				"package com.acme.extlibrary.extlibrary200;\n");
		return root;
	}

	private EModelProjectSpec brownfieldSpec() {
		return new EModelProjectSpec().setGroupId("com.acme").setArtifactId("extlibrary")
				.setBasePackage("com.acme.extlibrary").setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http://acme.com").setHost("acme.com").setModelFileBaseName("extlibrary");
	}

	@Test
	void standardSplitCarriesTheBrownfieldSegmentSoLineageStillSeesTheVersions(@TempDir Path root) throws Exception {
		// Regression: a brown-field standard split used to drop NS_URI_SEGMENT from the living module, so its
		// corpusSegment fell back to the model name (EXTLibrary) and the Lineage read looked under <host>/EXTLibrary/
		// instead of <host>/extlibrary/ and found 0 versions. The spec here does NOT carry the segment — the engine
		// must recover it from the on-disk corpus.
		Path source = brownfieldProject(root.resolve("source"));
		Path reactor = root.resolve("reactor");
		LegacySplitExtractEngine.extract(source, brownfieldSpec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(false));

		Path model = reactor.resolve("model");
		EModelSettings living = EModelSettings.parse(new String(
				Files.readAllBytes(model.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8));
		assertEquals("extlibrary", living.get(EModelSettings.NS_URI_SEGMENT),
				"the living module records the brown-field nsURI segment");
		assertEquals(java.util.Arrays.asList("1.0.0", "2.0.0"),
				LineageOverviewEngine.build(model, living).getVersions(),
				"the Lineage read resolves the legacy corpus and sees both versions");
	}

	@Test
	void greenfieldSplitLeavesTheSegmentUnset(@TempDir Path root) throws Exception {
		// A green-field model (segment == model name) needs no NS_URI_SEGMENT — corpusSegment falls back correctly.
		Path source = singleProject(root.resolve("source"));
		Path reactor = root.resolve("reactor");
		LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(false));
		EModelSettings living = EModelSettings.parse(new String(
				Files.readAllBytes(reactor.resolve("model").resolve(EModelSettings.SETTINGS_PATH)),
				StandardCharsets.UTF_8));
		assertTrue(living.get(EModelSettings.NS_URI_SEGMENT) == null
				|| living.get(EModelSettings.NS_URI_SEGMENT).isEmpty(), "no segment recorded for a green-field split");
	}

	@Test
	void preserveSplitDoesNotDoubleReportMissingFrozenCustomizations(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path reactor = root.resolve("reactor");
		// Give the living tip a hand-edited @generated NOT customization the frozen twins will not carry.
		write(source.resolve("src/main/java/com/acme/widget/widget/Widget.java"),
				"package com.acme.widget.widget;\npublic class Widget {\n"
						+ "\t/** @generated NOT */\n\tpublic String label() { return \"custom\"; }\n}\n");

		LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		// Preserve deletes the version-stamped frozen packages from the living project — they now live in legacy.
		assertFalse(Files.exists(source.resolve("src/main/java/com/acme/widget/widget100")),
				"the frozen twin is removed from the preserved living project");
		assertFalse(Files.exists(source.resolve("src/main/java/com/acme/widget/widget200")),
				"the second frozen twin is removed too");
		assertTrue(Files.exists(reactor.resolve("legacy/src/main/java/com/acme/widget/widget100/Widget.java")),
				"the frozen twin lives in the legacy sibling");

		// Co-located detection on the living project finds NOTHING (no frozen twin co-located) — no first report.
		List<FrozenGap> coLocated = FrozenCodeCustomizationEngine.detectInProject(source, "com.acme.widget",
				"src/main/java");
		assertTrue(coLocated.isEmpty(), "the preserved living project has no co-located frozen twin to report");

		// The cross-project check reports each frozen version once, on the legacy sibling.
		List<FrozenGap> cross = FrozenCodeCustomizationEngine.detectAcrossProjects(source, reactor.resolve("legacy"),
				"com.acme.widget", "src/main/java");
		assertEquals(2, cross.size(), "one gap per frozen version (widget100, widget200)");

		// The crisp no-double-report invariant: no frozen root is reported by both the living and the legacy check.
		Set<String> coRoots = new LinkedHashSet<String>();
		for (FrozenGap g : coLocated) {
			coRoots.add(g.getFrozenRoot());
		}
		for (FrozenGap g : cross) {
			assertFalse(coRoots.contains(g.getFrozenRoot()),
					g.getFrozenRoot() + " must be reported by exactly one project, not both");
		}
	}

	@Test
	void preserveRemovesTheDuplicateMigrationCodeFromTheLivingProject(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path reactor = root.resolve("reactor");
		// A living bundle that exports the (about-to-be-removed) migration packages alongside its model package.
		write(source.resolve("META-INF/MANIFEST.MF"),
				"Manifest-Version: 1.0\nBundle-SymbolicName: widgets;singleton:=true\n"
				+ "Export-Package: com.acme.widget.widget,\n com.acme.widget.upgrade,\n com.acme.widget.builder\n");

		LegacySplitExtractEngine.Result result = LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		// The migration-logic packages were copied into the migration project, so their now-duplicate copies
		// are deleted from the preserved living project (dead code) — leaving the living tip's own model code.
		for (String pkg : new String[] { "upgrade", "migrator", "builder", "runtime" }) {
			assertFalse(Files.exists(source.resolve("src/main/java/com/acme/widget/" + pkg)),
					pkg + " removed from the living project (it now lives in the migration project)");
		}
		assertTrue(result.getRemovedFromLiving()
				.containsAll(java.util.Arrays.asList("upgrade", "migrator", "builder", "runtime")),
				"the removed packages are reported");
		assertTrue(Files.exists(source.resolve("src/main/java/com/acme/widget/widget/Widget.java")),
				"the living tip's own generated model package is kept");
		assertTrue(Files.exists(
				reactor.resolve("migration/src/main/java/com/acme/widget/upgrade/BaseWidgetVersionCopier.java")),
				"the copier now lives in the migration project");
		// The living manifest's stale exports of the removed packages are cleared; the model export is kept.
		String manifest = read(source, "META-INF/MANIFEST.MF");
		assertFalse(manifest.contains("com.acme.widget.upgrade") || manifest.contains("com.acme.widget.builder"),
				"the living manifest no longer exports the removed migration packages");
		assertTrue(manifest.contains("com.acme.widget.widget"), "the living model package export is kept");
	}

	@Test
	void preserveSplitCanBeReInvokedAfterTheGeneratedModulesAreDeleted(@TempDir Path root) throws Exception {
		// The reported flow: preserve-split, delete the generated reactor, re-split the SAME original.
		Path source = singleProject(root.resolve("source"));
		Path reactor = root.resolve("reactor");

		// 1. First preserve split: the reactor is generated and the original's .settings route to it, so the
		//    split reports as present (what the Split action's guard checks before blocking a re-split).
		LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));
		assertTrue(Files.exists(reactor.resolve("migration/pom.xml"))
				&& Files.exists(reactor.resolve("legacy/pom.xml")), "the reactor was generated");
		EModelSettings afterFirst = EModelSettings.parse(new String(
				Files.readAllBytes(source.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8));
		assertTrue(SplitLayout.isSplitPresent(source, afterFirst), "the split modules are present after the split");

		// 2. The developer deletes the generated reactor to regenerate it.
		deleteRecursively(reactor);
		assertFalse(SplitLayout.isSplitPresent(source, afterFirst),
				"with the modules deleted, the (stale) settings no longer report a live split -> re-split allowed");

		// 3. Re-invoke preserve split on the SAME original — it regenerates the reactor (was blocked before the
		//    fix), and the original's settings stay consistent.
		LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));
		assertTrue(Files.exists(
				reactor.resolve("migration/src/main/java/com/acme/widget/builder/WidgetEvolutionBuilder.java")),
				"the reactor is regenerated on the re-split");
		EModelSettings afterSecond = EModelSettings.parse(new String(
				Files.readAllBytes(source.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8));
		assertTrue(SplitLayout.isSplitPresent(source, afterSecond), "the re-split is present again");
		assertEquals("widgets-legacy", afterSecond.get(EModelSettings.LEGACY_PROJECT_NAME),
				"the living settings still name the legacy sibling after the re-split");
	}

	@Test
	void nativePdeExtractCarriesPluginPropertiesAndListsItInBinIncludes(@TempDir Path root) throws Exception {
		// A brown-field source whose plugin.xml uses %-externalized strings is backed by a plugin.properties.
		Path source = root.resolve("source");
		String mdl = "model";
		write(source.resolve(mdl + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(mdl + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		write(source.resolve("plugin.xml"), "<?xml version=\"1.0\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package name=\"%_UI_Library\" uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\" class=\"x.Y\"/>\n"
				+ "  </extension>\n</plugin>\n");
		write(source.resolve("plugin.properties"), "_UI_Library = Extended Library\n");
		String java = "src/org/eclipse/emf/examples";
		write(source.resolve(java + "/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve(java + "/extlibrary100/Book.java"), "package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve(java + "/upgrade/BaseEXTLibraryVersionCopier.java"), "package org.eclipse.emf.examples.upgrade;\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary")
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE);

		Path target = root.resolve("target");
		LegacySplitExtractEngine.extract(source, spec, target,
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		Path legacy = target.resolve("org.eclipse.emf.examples.library.legacy");
		assertTrue(Files.isRegularFile(legacy.resolve("plugin.xml")), "the legacy version registration ships a plugin.xml");
		assertTrue(Files.isRegularFile(legacy.resolve("plugin.properties")),
				"the %-key plugin.xml's plugin.properties is carried into the legacy bundle");
		String buildProps = new String(Files.readAllBytes(legacy.resolve("build.properties")), StandardCharsets.UTF_8);
		assertTrue(buildProps.contains("plugin.xml"), "bin.includes lists plugin.xml:\n" + buildProps);
		assertTrue(buildProps.contains("plugin.properties"), "bin.includes lists plugin.properties:\n" + buildProps);
	}

	@Test
	void preserveSplitCleansTheOriginalPluginXmlToTheLivingSlice(@TempDir Path root) throws Exception {
		// A live single project whose plugin.xml (as freeze-and-bump leaves it) carries the terminal
		// evolution (living), a migrator (-> migration), and a frozen-version package registration (-> legacy).
		Path source = root.resolve("source");
		String mdl = "model";
		write(source.resolve(mdl + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(mdl + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		write(source.resolve("plugin.xml"), "<?xml version=\"1.0\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\" class=\"x.Y\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "    <migrator migrator=\"org.eclipse.emf.examples.migrator.EXTLibraryMigratorV1_0_0\""
				+ " source-package-uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\""
				+ " target-package-uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "    <resource location=\"extlibrary.evolution\" uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n");
		String java = "src/org/eclipse/emf/examples";
		write(source.resolve(java + "/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve(java + "/extlibrary100/Book.java"), "package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve(java + "/migrator/EXTLibraryMigratorV1_0_0.java"), "package org.eclipse.emf.examples.migrator;\n");
		write(source.resolve(java + "/upgrade/BaseEXTLibraryVersionCopier.java"), "package org.eclipse.emf.examples.upgrade;\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary");

		LegacySplitExtractEngine.extract(source, spec, root.resolve("target"),
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		String living = new String(Files.readAllBytes(source.resolve("plugin.xml")), StandardCharsets.UTF_8);
		assertTrue(living.contains("emodel_evolution"), "the living slice keeps the terminal evolution:\n" + living);
		assertFalse(living.contains("emodel_migrator"),
				"the migrator (moved to the migration bundle) is removed from the preserved original:\n" + living);
		assertFalse(living.contains("generated_package"),
				"the frozen-version registration (moved to legacy) is removed from the preserved original:\n" + living);
	}

	@Test
	void generatedPackageIsRoutedToTheBundleThatHoldsItsClass(@TempDir Path root) throws Exception {
		// The reported case: a plugin.xml with TWO generated_packages for the same (frozen) uri — the living
		// tip's unversioned class, and the freeze-bump version-stamped class — must split by class location.
		Path source = root.resolve("source");
		String mdl = "model";
		write(source.resolve(mdl + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(mdl + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		write(source.resolve("plugin.xml"), "<?xml version=\"1.0\"?>\n<plugin>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package class=\"org.eclipse.emf.examples.extlibrary.EXTLibraryPackage\" genModel=\"model/extlibrary.genmodel\""
				+ " uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n"
				+ "  </extension>\n"
				+ "  <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "    <package class=\"org.eclipse.emf.examples.extlibrary100.EXTLibraryPackage\""
				+ " genModel=\"model/library/extlibrary.ecore/1.0.0/extlibrary.genmodel\""
				+ " uri=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n"
				+ "  </extension>\n</plugin>\n");
		String java = "src/org/eclipse/emf/examples";
		write(source.resolve(java + "/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve(java + "/extlibrary100/Book.java"), "package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve(java + "/upgrade/BaseEXTLibraryVersionCopier.java"), "package org.eclipse.emf.examples.upgrade;\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary")
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE);

		Path target = root.resolve("target");
		LegacySplitExtractEngine.extract(source, spec, target,
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		String legacyPx = new String(Files.readAllBytes(
				target.resolve("org.eclipse.emf.examples.library.legacy/plugin.xml")), StandardCharsets.UTF_8);
		assertTrue(legacyPx.contains("extlibrary100.EXTLibraryPackage"),
				"legacy keeps the version-stamped registration (its class is in legacy):\n" + legacyPx);
		assertFalse(legacyPx.contains("extlibrary.EXTLibraryPackage"),
				"legacy does NOT keep the living tip's unversioned registration (that class is not on its classpath):\n" + legacyPx);

		String livingPx = new String(Files.readAllBytes(
				target.resolve("org.eclipse.emf.examples.library/plugin.xml")), StandardCharsets.UTF_8);
		assertTrue(livingPx.contains("extlibrary.EXTLibraryPackage"),
				"the living module keeps the tip's unversioned registration (its class is in living):\n" + livingPx);
	}

	@Test
	void preserveSplitStripsFrozenCorpusAndVersionStampedCodeFromTheOriginal(@TempDir Path root) throws Exception {
		Path source = root.resolve("source");
		String mdl = "model";
		write(source.resolve(mdl + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(mdl + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		String java = "src/org/eclipse/emf/examples";
		write(source.resolve(java + "/extlibrary/Book.java"), "package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve(java + "/extlibrary100/Book.java"), "package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve(java + "/upgrade/BaseEXTLibraryVersionCopier.java"), "package org.eclipse.emf.examples.upgrade;\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary");

		LegacySplitExtractEngine.extract(source, spec, root.resolve("target"),
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		// The living tip stays; the frozen corpus subtree and the version-stamped code are gone from the original.
		assertTrue(Files.isRegularFile(source.resolve("model/extlibrary.ecore")), "the living tip Ecore is kept");
		assertFalse(Files.exists(source.resolve("model/library")),
				"the frozen <host>/ corpus subtree was removed from the preserved original");
		assertFalse(Files.exists(source.resolve("src/org/eclipse/emf/examples/extlibrary100")),
				"the version-stamped (legacy) generated package was removed from the preserved original");
		assertTrue(Files.exists(source.resolve("src/org/eclipse/emf/examples/extlibrary")),
				"the living tip's own generated package is kept");
	}

	@Test
	void preserveSplitAddsJreCompilationProfileToTheOriginalBuildProperties(@TempDir Path root) throws Exception {
		Path source = root.resolve("source");
		String mdl = "model";
		write(source.resolve(mdl + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(mdl + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary/Book.java"),
				"package org.eclipse.emf.examples.extlibrary;\n");
		// A PDE original whose BREE is BELOW the framework floor (the real extlibrary example ships an old EE)
		// and no jre.compilation.profile — exactly the two things PDE flags after adopt adds a JavaSE-17 dep.
		write(source.resolve("META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\n"
				+ "Bundle-SymbolicName: org.eclipse.emf.examples.library\n"
				+ "Bundle-RequiredExecutionEnvironment: J2SE-1.5\n"
				+ "Require-Bundle: com.humanfactor.emf.emodel\n");
		write(source.resolve("build.properties"),
				"source.. = src/\noutput.. = bin/\nbin.includes = META-INF/,.\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary");

		LegacySplitExtractEngine.extract(source, spec, root.resolve("target"),
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		// The preserved original's BREE is raised to the framework floor (clears "execution environment is
		// lower than one of the plug-in's dependencies")...
		String manifest = read(source, "META-INF/MANIFEST.MF");
		assertTrue(manifest.contains("Bundle-RequiredExecutionEnvironment: JavaSE-17"),
				"the original's BREE is raised to the framework floor:\n" + manifest);
		assertFalse(manifest.contains("J2SE-1.5"), "the old, too-low EE is gone");
		// ...and the build.properties gains a matching jre.compilation.profile (derived from the raised BREE).
		String buildProps = read(source, "build.properties");
		assertTrue(buildProps.contains("jre.compilation.profile = JavaSE-17"),
				"the preserved original's build.properties gains a jre.compilation.profile matching its raised BREE:\n"
						+ buildProps);
	}

	@Test
	void splitExportsTheLegacyPackagesSoTheMigrationCopierSeesThemAsApi(@TempDir Path root) throws Exception {
		// A version-stamped generated package with .impl/.util subpackages (the real EMF-generated shape).
		Path source = singleProject(root.resolve("source"));
		String java = "src/main/java/com/acme/widget";
		write(source.resolve(java + "/widget100/impl/WidgetImpl.java"), "package com.acme.widget.widget100.impl;\n");
		write(source.resolve(java + "/widget100/util/WidgetUtil.java"), "package com.acme.widget.widget100.util;\n");
		Path target = root.resolve("target");

		LegacySplitExtractEngine.extract(source, spec(), target,
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		// The legacy bundle exports every frozen package it received — base + subpackages — so the migration
		// bundle's copier (which requires legacy and references Book/Widget v1.0.0) does not draw an access
		// restriction ("the type is not API (restriction on required project ...)").
		String legacyManifest = read(target, "widgets.legacy/META-INF/MANIFEST.MF");
		assertTrue(legacyManifest.contains("Export-Package:"), "the legacy manifest exports its packages:\n" + legacyManifest);
		assertTrue(legacyManifest.contains("com.acme.widget.widget100"),
				"the legacy manifest exports the frozen version-stamped package:\n" + legacyManifest);
		assertTrue(legacyManifest.contains("com.acme.widget.widget100.impl")
				&& legacyManifest.contains("com.acme.widget.widget100.util"),
				"the legacy manifest exports the frozen package's .impl/.util subpackages:\n" + legacyManifest);

		// The generated PDE .classpath binds the JRE container to the JavaSE-17 execution environment (matching
		// the manifest BREE), so PDE does not flag "the JRE container is not a perfect match to the EE".
		for (String bundle : new String[] { "widgets.legacy", "widgets.migration" }) {
			String classpath = read(target, bundle + "/.classpath");
			assertTrue(classpath.contains("org.eclipse.jdt.launching.JRE_CONTAINER/"
					+ "org.eclipse.jdt.internal.debug.ui.launcher.StandardVMType/JavaSE-17"),
					bundle + " .classpath binds the JRE container to the JavaSE-17 EE:\n" + classpath);
		}
	}

	@Test
	void preserveSplitStripsStaleSubpackageExportsFromTheOriginalManifest(@TempDir Path root) throws Exception {
		Path source = root.resolve("source");
		String mdl = "model";
		write(source.resolve(mdl + "/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0\"/>\n");
		write(source.resolve(mdl + "/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0\"/>\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary/Library.java"),
				"package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary100/Book.java"),
				"package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary100/impl/BookImpl.java"),
				"package org.eclipse.emf.examples.extlibrary100.impl;\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary100/util/ExtlibraryUtil.java"),
				"package org.eclipse.emf.examples.extlibrary100.util;\n");
		// The living manifest exports the tip AND the frozen version-stamped package + its subpackages.
		write(source.resolve("META-INF/MANIFEST.MF"), "Manifest-Version: 1.0\n"
				+ "Bundle-SymbolicName: org.eclipse.emf.examples.library\n"
				+ "Export-Package: org.eclipse.emf.examples.extlibrary,\n"
				+ " org.eclipse.emf.examples.extlibrary100,\n"
				+ " org.eclipse.emf.examples.extlibrary100.impl,\n"
				+ " org.eclipse.emf.examples.extlibrary100.util\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId("org.eclipse.emf.examples")
				.setArtifactId("org.eclipse.emf.examples.library").setBasePackage("org.eclipse.emf.examples")
				.setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase("http:///org/eclipse/emf/examples/library").setHost("").setModelFileBaseName("extlibrary");

		LegacySplitExtractEngine.extract(source, spec, root.resolve("target"),
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		String living = read(source, "META-INF/MANIFEST.MF");
		assertTrue(living.contains("org.eclipse.emf.examples.extlibrary\n")
				|| living.contains("org.eclipse.emf.examples.extlibrary,")
				|| living.endsWith("org.eclipse.emf.examples.extlibrary"),
				"the living tip package is still exported:\n" + living);
		assertFalse(living.contains("extlibrary100"),
				"the frozen version-stamped package and its .impl/.util subpackages are no longer exported "
						+ "(their code was moved to the legacy bundle):\n" + living);
	}

	@Test
	void splitBuilderIsKeyedByTheActualNsUriSegmentNotTheModelNameForBrownfield(@TempDir Path root) throws Exception {
		// Brown-field: the nsURI's package segment ("extlibrary.ecore") differs from the model name
		// ("EXTLibrary"). The regenerated evolution builder must key the scan off the real nsURI segment, or
		// PACKAGE_ID never matches any discovered version and the scan finds zero package evolutions.
		Path source = root.resolve("org.eclipse.emf.examples.library");
		String base = "org.eclipse.emf.examples";
		String prefix = "http:///org/eclipse/emf/examples/library/extlibrary.ecore";
		write(source.resolve("model/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary\" nsURI=\"" + prefix + "/2.0.0\"/>\n");
		write(source.resolve("model/library/extlibrary.ecore/1.0.0/extlibrary.ecore"),
				"<ecore:EPackage name=\"extlibrary100\" nsURI=\"" + prefix + "/1.0.0\"/>\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary/Book.java"),
				"package org.eclipse.emf.examples.extlibrary;\n");
		write(source.resolve("src/org/eclipse/emf/examples/extlibrary100/Book.java"),
				"package org.eclipse.emf.examples.extlibrary100;\n");
		write(source.resolve("src/org/eclipse/emf/examples/upgrade/BaseEXTLibraryVersionCopier.java"),
				"package org.eclipse.emf.examples.upgrade;\n");

		EModelProjectSpec spec = new EModelProjectSpec().setGroupId(base).setArtifactId("org.eclipse.emf.examples.library")
				.setBasePackage(base).setModelName("EXTLibrary").setInitialVersion("1.0.0")
				.setNsUriBase(prefix).setHost("").setModelFileBaseName("extlibrary")
				.setLivingProjectName("org.eclipse.emf.examples.library");

		LegacySplitExtractEngine.extract(source, spec, root.resolve("target"),
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true)
						.setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		String builder = read(root, "target/org.eclipse.emf.examples.library.migration/"
				+ "src/org/eclipse/emf/examples/library/migration/builder/EXTLibraryEvolutionBuilder.java");
		// Keyed by the real nsURI segment "extlibrary.ecore" (= segment(5) of .../extlibrary.ecore/<v>)...
		assertTrue(builder.contains("PACKAGE_ID = \"extlibrary.ecore\""),
				"the builder's PACKAGE_ID is the actual nsURI segment, not the model name:\n" + builder);
		assertTrue(builder.contains("NS_URI_VERSION_PREFIX = \"" + prefix + "\""),
				"the prefix is the actual nsURI base, without a spurious /EXTLibrary segment:\n" + builder);
		// ...and the read-side extractor is the shared trailing-segment one (no fixed offsets to get wrong for
		// this brownfield nsURI — the version is always the last segment, the packageId the one before it).
		assertTrue(builder.contains("new TrailingSegmentMetadataExtractor()"),
				"the generated builder reads by the trailing-segment convention:\n" + builder);
		assertFalse(builder.contains("extlibrary.ecore/EXTLibrary"),
				"the model name is NOT appended as an extra nsURI segment");
	}

	@Test
	void splitWritesCleanlyFormattedPluginXmlWithNoBlankLines(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");
		LegacySplitExtractEngine.extract(source, spec(), target);

		// The DOM writer used to re-indent on top of the source's whitespace text nodes, leaving blank /
		// space-only lines that accumulate on every edit. Every split plugin.xml must now be clean.
		for (String rel : new String[] { "legacy/src/main/resources/plugin.xml",
				"migration/src/main/resources/plugin.xml", "model/src/main/resources/plugin.xml" }) {
			Path p = target.resolve(rel);
			if (!Files.exists(p)) {
				continue;
			}
			String xml = read(target, rel);
			// LF only — the writer normalizes the platform transformer's separator, so a CRLF regression
			// (which turns a blank line into a space-only "\r" on Windows) is caught on every platform.
			assertFalse(xml.contains("\r"), "plugin.xml must use LF line endings, no CR, in " + rel + ":\n" + xml);
			for (String line : xml.split("\n", -1)) {
				assertTrue(line.isEmpty() || !line.trim().isEmpty(),
						"no space-only lines in " + rel + ":\n" + xml);
			}
			// A single trailing newline, no run of blank lines.
			assertFalse(xml.contains("\n\n\n"), "no runs of blank lines in " + rel + ":\n" + xml);
			// The header is on its own lines (declaration, then the eclipse PI, then <plugin>).
			assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>"),
					"clean header in " + rel + ":\n" + xml);
			assertFalse(xml.contains("standalone="), "no standalone attribute in " + rel);
		}
	}

	private static void deleteRecursively(Path dir) throws Exception {
		if (!Files.exists(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			walk.sorted(Comparator.reverseOrder()).forEach(p -> {
				try {
					Files.delete(p);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
		}
	}

	@Test
	void preserveOriginalAcceptsAPlainSingleVersionPluginWithEmptySiblings(@TempDir Path root) throws Exception {
		// A standard single-version EMF model plugin: one model, no frozen <host>/ corpus (not "splittable").
		Path source = root.resolve("source");
		write(source.resolve("src/main/resources/model/widget.ecore"),
				"<ecore:EPackage name=\"widget\" nsURI=\"http://acme.com/Widget/1.0.0\"/>\n");
		write(source.resolve("src/main/java/com/acme/widget/widget/Widget.java"), "package com.acme.widget.widget;\n");
		assertFalse(LegacySplitExtractEngine.isSplittable(source, "acme.com", "Widget", "widget"),
				"a plain single-version plugin is not splittable...");

		Path reactor = root.resolve("reactor");
		// ...but preserve-original accepts it: nothing to move out, so the siblings start empty-but-configured.
		LegacySplitExtractEngine.extract(source, spec(), reactor,
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true));

		assertTrue(Files.exists(source.resolve("src/main/resources/model/widget.ecore")), "the original tip is untouched");
		assertFalse(Files.exists(reactor.resolve("legacy/src/main/resources/model/acme.com")),
				"no frozen corpus to move: the legacy sibling starts empty");
		assertTrue(Files.exists(reactor.resolve("legacy/pom.xml")) && Files.exists(reactor.resolve("migration/pom.xml")),
				"the legacy + migration siblings are configured (poms present)");
		assertTrue(Files.exists(source.resolve(EModelSettings.SETTINGS_PATH)),
				"the original is wired as the living module via .settings");
	}

	@Test
	void tychoPackagingEmitsEclipsePluginModulesWithManifestsAndATargetPlatform(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");

		LegacySplitExtractEngine.extract(source, spec(), target,
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.TYCHO));

		// eclipse-plugin packaging on the generated modules.
		for (String module : new String[] { "model", "legacy", "migration" }) {
			String pom = new String(Files.readAllBytes(target.resolve(module + "/pom.xml")), StandardCharsets.UTF_8);
			assertTrue(pom.contains("<packaging>eclipse-plugin</packaging>"),
					module + " is an eclipse-plugin (Tycho) module");
		}
		// Static manifests are the dependency source of truth (manifest-first).
		String legacyManifest = new String(
				Files.readAllBytes(target.resolve("legacy/META-INF/MANIFEST.MF")), StandardCharsets.UTF_8);
		assertTrue(legacyManifest.contains("Bundle-SymbolicName: widgets-legacy"), "legacy BSN in the manifest");
		assertTrue(legacyManifest.contains("Require-Bundle:") && legacyManifest.contains("org.eclipse.emf.ecore"),
				"legacy Require-Bundle carries EMF");
		String migrationManifest = new String(
				Files.readAllBytes(target.resolve("migration/META-INF/MANIFEST.MF")), StandardCharsets.UTF_8);
		assertTrue(migrationManifest.contains("widgets-model") && migrationManifest.contains("widgets-legacy"),
				"migration requires both the living and legacy bundles for the cross-version copier");
		// build.properties + PDE natures + a Tycho reactor parent + a .target platform.
		assertTrue(Files.exists(target.resolve("legacy/build.properties")), "legacy has build.properties");
		String legacyProject = new String(
				Files.readAllBytes(target.resolve("legacy/.project")), StandardCharsets.UTF_8);
		assertTrue(legacyProject.contains("org.eclipse.pde.PluginNature"), "legacy .project carries the PDE nature");
		String parent = new String(Files.readAllBytes(target.resolve("pom.xml")), StandardCharsets.UTF_8);
		assertTrue(parent.contains("tycho-maven-plugin") && parent.contains("target-platform-configuration"),
				"the reactor parent is a Tycho reactor");
		assertTrue(Files.exists(target.resolve("widgets.target")), "a .target platform is generated");
		// The framework resolves from its p2 site (in the .target), not pomDependencies (only SLF4J stays).
		String targetFile = new String(Files.readAllBytes(target.resolve("widgets.target")), StandardCharsets.UTF_8);
		assertTrue(targetFile.contains("com.humanfactor.emf.emodel.runtime.feature.feature.group"),
				"the .target pulls the framework runtime feature from p2");
		assertFalse(parent.contains("<artifactId>emodel</artifactId>"),
				"the framework is resolved from p2, not as a Maven dependency");
		// Locks in the fixes a real Tycho build surfaced (the reactor builds green against a local p2 site).
		assertTrue(parent.contains("<file>${maven.multiModuleProjectDirectory}/widgets.target</file>"),
				"the reactor-root target is referenced per-module via the multi-module dir property");
		assertFalse(targetFile.contains("includeSource=\"true\""),
				"all .target locations share includeSource (Tycho rejects a mismatch)");
		assertFalse(new String(Files.readAllBytes(target.resolve("legacy/build.properties")), StandardCharsets.UTF_8)
				.contains("src/main/resources"), "build.properties does not double-package the resources");
	}

	@Test
	void pdePackagingExtractsPomLessNativePluginsInThePdeLayout(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");

		LegacySplitExtractEngine.extract(source, spec(), target,
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.PDE));

		String living = "widgets";               // the living BSN (= artifactId here; no preserve/livingProjectName)
		String legacy = "widgets.legacy";
		String migration = "widgets.migration";

		// Pom-less, native PDE layout with BSN-named project dirs at the workspace root: the frozen corpus lands
		// under <legacyBsn>/model (not src/main/resources), generated code under the PDE src/ folder, and no
		// reactor pom / module poms are written. The migration code is REPACKAGED under the migration bundle's
		// own package (widgets.migration.*), so it does not split the source basePackage (com.acme.widget) with
		// the living project. The version-stamped legacy generated types stay under basePackage (they live here).
		assertFalse(Files.exists(target.resolve("pom.xml")), "no reactor pom for a native PDE extract");
		assertFalse(Files.exists(target.resolve(legacy + "/pom.xml")), "no module pom (native PDE)");
		assertTrue(Files.exists(target.resolve(legacy + "/model/acme.com/Widget/1.0.0/widget.ecore")),
				"frozen corpus -> <legacyBsn>/model (PDE layout)");
		assertTrue(Files.exists(target.resolve(legacy + "/src/com/acme/widget/widget100/Widget.java")),
				"version-stamped package -> <legacyBsn>/src, still under basePackage");
		// The builder/copier are repackaged under widgets.migration.* (not the source com.acme.widget.*).
		assertTrue(Files.exists(
				target.resolve(migration + "/src/widgets/migration/builder/WidgetEvolutionBuilder.java")),
				"the builder -> <migrationBsn>/src under the migration package");
		assertFalse(Files.exists(target.resolve(migration + "/src/com/acme/widget/builder/WidgetEvolutionBuilder.java")),
				"the builder is NOT left under the source basePackage (no split package with the living project)");
		assertTrue(read(target, migration + "/src/widgets/migration/upgrade/BaseWidgetVersionCopier.java")
				.contains("package widgets.migration.upgrade;"), "the copied copier's package is repackaged");
		assertTrue(read(target, migration + "/.project").contains("<name>" + migration + "</name>"),
				"the migration .project name is its BSN");
		// The migration bundle exports its own builder package (matching where the builder now lives).
		assertTrue(read(target, migration + "/META-INF/MANIFEST.MF").contains("Export-Package: widgets.migration.builder"),
				"the migration manifest exports the repackaged builder package");
		assertTrue(Files.exists(target.resolve(legacy + "/META-INF/MANIFEST.MF"))
				&& Files.exists(target.resolve(legacy + "/build.properties")), "PDE bundle envelope written");
		// The shared self-contained .target + category.xml live in a dedicated <livingBsn>.releng project, not
		// at the workspace root; the root is clean.
		assertFalse(Files.exists(target.resolve("README.md")), "no README at the workspace root");
		String releng = "widgets.releng";
		String targetFile = read(target, releng + "/" + living + ".target");
		assertTrue(targetFile.contains("slf4j.api")
				&& targetFile.contains("com.humanfactor.emf.emodel.runtime.feature.feature.group"),
				"the native PDE target is self-contained (in the releng project)");
		// A deployable <livingBsn>.feature (+ category in the releng project) over the three plug-ins.
		String feature = read(target, living + ".feature/feature.xml");
		assertTrue(feature.contains("id=\"" + living + "\"") && feature.contains("id=\"" + legacy + "\"")
				&& feature.contains("id=\"" + migration + "\""), "the feature aggregates the three BSN-named plug-ins");
		assertTrue(Files.exists(target.resolve(releng + "/category.xml")),
				"category.xml (in the releng project) for the Export wizard");
	}

	@Test
	void plannedProjectDirsNamesTheGeneratedProjectsForThePreflight(@TempDir Path root) throws Exception {
		Path target = root.resolve("ws");

		// Native PDE, preserve: the BSN-named legacy + migration plug-ins, the releng and feature projects —
		// but NOT a model module (the preserved original is the living tip, outside targetRoot).
		java.util.List<Path> pde = LegacySplitExtractEngine.plannedProjectDirs(target,
				spec().setLivingProjectName("com.acme.widgets"),
				new LegacySplitExtractEngine.Options().setPreserveOriginal(true)
						.setPackaging(EModelProjectSpec.PackagingStyle.PDE));
		java.util.List<String> pdeNames = new java.util.ArrayList<String>();
		for (Path p : pde) {
			pdeNames.add(p.getFileName().toString());
		}
		assertEquals(java.util.Arrays.asList("com.acme.widgets.legacy", "com.acme.widgets.migration",
				"com.acme.widgets.releng", "com.acme.widgets.feature"), pdeNames,
				"the PDE preserve preflight names the BSN legacy/migration plug-ins + releng + feature");

		// Maven, non-preserve: the three generic module folders under the reactor, no releng/feature.
		java.util.List<Path> maven = LegacySplitExtractEngine.plannedProjectDirs(target, spec(),
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.MAVEN));
		java.util.List<String> mavenNames = new java.util.ArrayList<String>();
		for (Path p : maven) {
			mavenNames.add(p.getFileName().toString());
		}
		assertEquals(java.util.Arrays.asList("model", "legacy", "migration"), mavenNames,
				"the Maven preflight names the three reactor module folders");
	}

	@Test
	void reRunningAPdeSplitOverwritesLeftoverFilesInsteadOfFailing(@TempDir Path root) throws Exception {
		// Re-splitting into a targetRoot that still holds a previous run's generated modules (e.g. the developer
		// deleted the generated projects from the workspace but not their on-disk folders — common with the
		// native-PDE workspace-root layout) must regenerate idempotently, not throw FileAlreadyExistsException
		// on the first frozen Ecore already present. The generated modules are derived artifacts under
		// targetRoot; the extract overwrites them (as its writeString already does), leaving the source intact.
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");
		LegacySplitExtractEngine.Options opts = new LegacySplitExtractEngine.Options()
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE);

		LegacySplitExtractEngine.extract(source, spec(), target, opts);
		assertTrue(Files.exists(target.resolve("widgets.legacy/model/acme.com/Widget/1.0.0/widget.ecore")),
				"first run wrote the frozen corpus");

		// Second run into the same (non-empty) targetRoot: previously threw FileAlreadyExistsException on the
		// frozen Ecore copy; now it overwrites and completes.
		LegacySplitExtractEngine.Result rerun = LegacySplitExtractEngine.extract(source, spec(), target, opts);
		assertFalse(rerun.getWritten().isEmpty(), "the re-run regenerates the split");
		assertTrue(Files.exists(target.resolve("widgets.legacy/model/acme.com/Widget/1.0.0/widget.ecore")),
				"the frozen corpus is present after the idempotent re-run");
	}

	@Test
	void tychoFrameworkP2RepoIsConfigurable(@TempDir Path root) throws Exception {
		Path source = singleProject(root.resolve("source"));
		Path target = root.resolve("target");
		String repo = "file:/opt/emodel/p2";

		LegacySplitExtractEngine.extract(source, spec().setFrameworkP2Repo(repo), target,
				new LegacySplitExtractEngine.Options().setPackaging(EModelProjectSpec.PackagingStyle.TYCHO));

		String targetFile = new String(Files.readAllBytes(target.resolve("widgets.target")), StandardCharsets.UTF_8);
		assertTrue(targetFile.contains(repo), "the configured framework p2 repo lands in the .target");
		String parent = new String(Files.readAllBytes(target.resolve("pom.xml")), StandardCharsets.UTF_8);
		assertTrue(parent.contains(repo), "the configured framework p2 repo lands in the reactor pom property");
	}

	@Test
	void refusesAVersionedCorpusWithNoDistinctLivingTip(@TempDir Path root) throws Exception {
		// A versioned-corpus layout: every version in its own dir, no version-free tip at the corpus root.
		Path source = root.resolve("source");
		write(source.resolve("src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore"),
				"<ecore:EPackage name=\"widget\" nsURI=\"http://acme.com/Widget/1.0.0\"/>\n");
		assertThrows(IllegalStateException.class,
				() -> LegacySplitExtractEngine.extract(source, spec(), root.resolve("target")));
	}
}
