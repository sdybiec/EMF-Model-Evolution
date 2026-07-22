package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

	/** A single-project live-model layout: version-free tip, two frozen versions, generated + logic packages. */
	private Path singleProject(Path root) throws Exception {
		String model = "src/main/resources/model";
		// Living tip (version-free) at the corpus root, nsURI at 3.0.0.
		write(root.resolve(model + "/widget.ecore"),
				"<ecore:EPackage name=\"widget\" nsURI=\"http://acme.com/Widget/3.0.0\"/>\n");
		write(root.resolve(model + "/widget.genmodel"), "<genmodel/>\n");
		// Frozen versions under <host>/<Model>/<version>/.
		write(root.resolve(model + "/acme.com/Widget/1.0.0/widget.ecore"),
				"<ecore:EPackage name=\"widget100\" nsURI=\"http://acme.com/Widget/1.0.0\"/>\n");
		write(root.resolve(model + "/acme.com/Widget/2.0.0/widget.ecore"),
				"<ecore:EPackage name=\"widget200\" nsURI=\"http://acme.com/Widget/2.0.0\"/>\n");
		write(root.resolve("src/main/resources/plugin.xml"), "<plugin><!-- versions --></plugin>\n");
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
