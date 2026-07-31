package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;
import com.humanfactor.emf.tools.scaffold.RuntimeAdapterScaffold;

/**
 * A dedicated native-PDE <b>runtime</b> bundle holds the generated {@code <Model>Upgrade} facade in its OWN
 * package, while the evolution builder + migrators stay in the migration bundle. These tests pin that the
 * facade lands in the runtime package but still keys its migrator package + evolution builder off the
 * migration bundle, and that the runtime bundle's envelope requires migration and exports the facade.
 */
class RuntimeBundleScaffoldTest {

	private static final String FACADE_BASE = "org.acme.widget";                 // runtime bundle
	private static final String MIGRATOR_BASE = "org.acme.widget.migration";     // migration bundle
	private static final String RUNTIME_BSN = "org.acme.widget.runtime";
	private static final String BUILDER = MIGRATOR_BASE + ".builder.WidgetEvolutionBuilder";

	private static String read(Path p) throws Exception {
		return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
	}

	@Test
	void facadeSitsInRuntimePackageButKeysMigratorsOffTheMigrationBundle() {
		String facade = RuntimeAdapterScaffold.renderFacade("Widget", FACADE_BASE, MIGRATOR_BASE,
				"http://acme.org/Widget", "widget", BUILDER, Collections.<String, String>emptyMap());
		assertTrue(facade.contains("package " + FACADE_BASE + ".runtime;"),
				"facade in the runtime bundle's own package:\n" + facade);
		assertTrue(facade.contains("import " + BUILDER + ";"), "imports the migration bundle's evolution builder");
		assertTrue(facade.contains("MIGRATOR_PACKAGE = \"" + MIGRATOR_BASE + ".migrator\""),
				"MIGRATOR_PACKAGE points at the migration bundle, not the runtime bundle");
		assertTrue(facade.contains(MIGRATOR_BASE + ".evolution.resource"),
				"the evolution-resource property key follows the migration base");
	}

	@Test
	void generateWritesFacadeAndConfigurerUnderTheRuntimePackage(@TempDir Path root) throws Exception {
		List<Path> written = RuntimeAdapterScaffold.generate("Widget", FACADE_BASE, MIGRATOR_BASE,
				"http://acme.org/Widget", "widget", BUILDER, root, false, Collections.<String, String>emptyMap());
		assertTrue(written.stream().anyMatch(p -> norm(p).endsWith("org/acme/widget/runtime/WidgetUpgrade.java")),
				"facade under the runtime package; wrote " + written);
		assertTrue(written.stream()
				.anyMatch(p -> norm(p).endsWith("org/acme/widget/runtime/WidgetBatchUpgradeConfigurer.java")),
				"configurer under the runtime package; wrote " + written);
	}

	@Test
	void runtimeEnvelopeRequiresMigrationAndExportsTheFacadePackage(@TempDir Path root) throws Exception {
		Path runtimeRoot = root.resolve(RUNTIME_BSN);
		ProjectScaffold.writeRuntimeBundleEnvelope(runtimeRoot, RUNTIME_BSN, MIGRATOR_BASE, FACADE_BASE);

		String manifest = read(runtimeRoot.resolve("META-INF/MANIFEST.MF"));
		assertTrue(manifest.contains("Bundle-SymbolicName: " + RUNTIME_BSN), "the runtime BSN:\n" + manifest);
		assertTrue(manifest.contains(MIGRATOR_BASE), "requires the migration bundle");
		assertTrue(manifest.contains("Export-Package: " + FACADE_BASE + ".runtime"), "exports the facade package");

		String buildProps = read(runtimeRoot.resolve("build.properties"));
		assertFalse(buildProps.contains("model/"), "the runtime bundle ships no model/ corpus:\n" + buildProps);
		assertTrue(buildProps.contains("source.. = src/"), "compiles src/");
		assertTrue(Files.isDirectory(runtimeRoot.resolve("src")), "an (empty) src/ source folder is created");
		assertTrue(Files.isRegularFile(runtimeRoot.resolve(".project")), ".project written");
		assertTrue(Files.isRegularFile(runtimeRoot.resolve(".classpath")), ".classpath written");
	}

	private static String norm(Path p) {
		return p.toString().replace('\\', '/');
	}
}
