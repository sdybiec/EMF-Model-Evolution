package com.humanfactor.emf.emodel.manager.test.journey;

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.tools.CopierStyle;
import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.ProjectScaffold;

import junit.framework.TestCase;

/**
 * Phase 0 plumbing spike for the developer-journey harness (see
 * {@code docs/Developer-Journey-Test-Coverage-Plan.md}). It drives the <b>real</b> green-field engines to
 * generate a project and evolve it one version, then proves the tooling-generated code <b>compiles
 * in-process</b> and its migration classes <b>load and are well-formed</b>.
 *
 * <p>This closes the generate → compile → load seam that neither existing tier covers: the scaffold unit
 * tests stop at "the file exists"; the acceptance harness starts at "the code is already compiled" (it runs
 * against checked-in, pre-generated sources). That seam is exactly where the recent generated-code defects
 * lived (compliance-level {@code @Override}, split packages, stale imports, package renames) — the
 * in-process compile step here is what would catch them.
 *
 * <p>Scope note (honest about how far this test goes): this spike proves generate → compile → load with a
 * <i>dynamic</i> model — it stops at "the migration classes load and are well-formed". Driving a real
 * instance through the framework's upgrade path is the companion {@link GreenFieldMigrationJourneyTest},
 * which extends exactly this journey to an actual version-A → version-B instance migration.
 */
public class GreenFieldJourneyTest extends TestCase {

	private Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-greenfield");
	}

	@Override
	protected void tearDown() throws Exception {
		if (work != null) {
			deleteRecursively(work);
		}
	}

	public void testGreenFieldGenerateEvolveCompileAndLoad() throws Exception {
		if (!InProcessBuild.compilerAvailable()) {
			// A JRE-only runtime has no javac; skip rather than fail (matches the plan's "no silent caps" rule).
			System.out.println("SKIP GreenFieldJourneyTest: no system Java compiler (JRE runtime)");
			return;
		}

		// 1. Green-field: scaffold a fresh DYNAMIC model project with the real New-Project engine.
		Path project = work.resolve("project");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("journey")
				.setBasePackage("com.example.journey").setModelName("Widget")
				.setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("widget")
				.setGenerated(false);
		ProjectScaffold.generate(spec, project);

		// 2. Evolve: freeze v1.0.0 and cut v2.0.0 with a reflective migrator (the real Freeze-and-Bump engine).
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Widget").setNewVersion("2.0.0").setBasePackage("com.example.journey")
				.setLivingEcore(project.resolve("src/main/resources/model/example.com/Widget/1.0.0/widget.ecore"))
				.setModelDirectory(project.resolve("src/main/resources/model"))
				.setOutputDirectory(project.resolve("src/main/java"))
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// 3. Compile ALL the generated Java in-process against the framework + EMF classpath. This is the
		//    layer that catches @Override/compliance, split-package, and stale-import defects.
		Path classes = work.resolve("classes");
		InProcessBuild.Result build = InProcessBuild.compile(project.resolve("src/main/java"), classes);
		assertTrue("the tooling-generated code must compile in-process; diagnostics:\n" + build.diagnostics,
				build.success);

		// 4. Load the compiled generated code and prove the migration classes are well-formed: the evolution
		//    builder instantiates, and the migrator reports the v1.0.0 -> v2.0.0 nsURIs it was generated for.
		try (URLClassLoader loader = InProcessBuild.loaderOver(classes)) {
			Object builder = loader.loadClass("com.example.journey.builder.WidgetEvolutionBuilder")
					.getDeclaredConstructor().newInstance();
			assertNotNull("the generated evolution builder instantiates", builder);

			IMigrator migrator = (IMigrator) loader.loadClass("com.example.journey.migrator.WidgetMigratorV1_0_0")
					.getDeclaredConstructor().newInstance();
			assertTrue("migrator source nsURI is v1.0.0 (was " + migrator.getSourceEModelPackageURI() + ")",
					migrator.getSourceEModelPackageURI().endsWith("/Widget/1.0.0"));
			assertTrue("migrator target nsURI is v2.0.0 (was " + migrator.getTargetEModelPackageURI() + ")",
					migrator.getTargetEModelPackageURI().endsWith("/Widget/2.0.0"));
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
				} catch (Exception ignore) {
					// best-effort temp cleanup
				}
			});
		}
	}
}
