package com.humanfactor.emf.emodel.manager.test.journey;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.humanfactor.emf.tools.CopierStyle;
import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.ProjectScaffold;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;

import junit.framework.TestCase;

/**
 * Phase 5 of the developer-journey harness (see {@code docs/Developer-Journey-Test-Coverage-Plan.md}, S5):
 * an <b>opt-in packaging journey</b> that builds an <b>evolved living/legacy/migration split with real
 * Tycho</b>. It generates a self-contained split (Tycho packaging), evolves it one version with the real
 * Freeze-and-Bump engine (freezing 1.0.0 into the legacy module, bumping the living tip to 1.1.0, scaffolding
 * the reflective migrator into the migration module), generates the runtime batch-upgrade seam, and then
 * builds the whole reactor with a real {@code mvn clean verify} against the framework p2 site — asserting the
 * <b>freeze-bump + generate-runtime output compiles and assembles as OSGi bundles</b>.
 *
 * <p>This goes beyond {@link PreserveTychoBuildIntegrationTest} (a single-version <i>preserve</i> reactor with
 * an external living stub): here the reactor is self-contained and <b>multi-version</b>, so it exercises the
 * split-evolution path — the frozen legacy version, the generated migrator, and the {@code generate-runtime}
 * facade/configurer — all building under Tycho.
 *
 * <p><b>Scope note (honest about the migration round-trip).</b> Running the migration against the built
 * bundles standalone additionally needs each bundle to ship a {@code plugin.xml} (the {@code dynamic_package}
 * / {@code emodel_migrator} contributions the classpath scan reads). A generated Maven/Tycho split does
 * <i>not</i> ship those today (it is discovered via the Eclipse platform registry in-IDE), so a standalone
 * {@code BatchUpgradeCli} against the built jars finds the bundles but no packages. Shipping the split's
 * {@code plugin.xml} for standalone discovery — which would let this journey assert the full round-trip — is
 * the remaining Phase 5 work; the real Maven-packaging migration round-trip is already covered by the
 * {@code example}-based archetype IT ({@code -Parchetype-it}, whose consumer test upgrades on load).
 *
 * <p><b>Opt-in, skipped by default</b> (mirrors {@code PreserveTychoBuildIntegrationTest}): a Tycho build needs
 * the network, Tycho, {@code mvn}, and a built framework p2 site. So it runs only when {@code -Demf.tychoIt=true}
 * and {@code -Demf.frameworkP2Repo=file:.../releng/com.humanfactor.emf.emodel.repository/target/repository} are
 * given (build the p2 site first: {@code mvn -Peclipse-ui install} then {@code mvn -f releng/pom.xml verify}):
 * <pre>{@code
 * mvn -pl test test -Dtest=SplitTychoMigrationJourneyTest -Demf.tychoIt=true \
 *   -Demf.frameworkP2Repo=file:/abs/releng/com.humanfactor.emf.emodel.repository/target/repository
 * }</pre>
 */
public class SplitTychoMigrationJourneyTest extends TestCase {

	private static final String V1 = "http://example.com/Demo/1.0.0";

	private Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-tycho-split");
	}

	@Override
	protected void tearDown() throws Exception {
		if (work != null) {
			deleteRecursively(work);
		}
	}

	public void testEvolvedTychoSplitBuildsAsOsgiBundles() throws Exception {
		String p2 = System.getProperty("emf.frameworkP2Repo");
		if (!"true".equals(System.getProperty("emf.tychoIt")) || p2 == null || p2.trim().isEmpty()) {
			System.out.println("SKIP SplitTychoMigrationJourneyTest: opt-in (set -Demf.tychoIt=true and "
					+ "-Demf.frameworkP2Repo=<file: url of the framework p2 site>)");
			return;
		}
		String mvn = System.getProperty("emf.mvn", "mvn");

		// 1. Generate a self-contained Tycho living/legacy/migration split (dynamic living tip).
		Path reactor = work.resolve("reactor");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo")
				.setGenerated(false).setSplit(true)
				.setPackaging(PackagingStyle.TYCHO).setFrameworkP2Repo(p2);
		ProjectScaffold.generate(spec, reactor);

		Path modelModule = reactor.resolve("model");
		EModelSettings settings = EModelSettings.parse(
				new String(Files.readAllBytes(modelModule.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8));
		Path legacyModelDir = modelModule.resolve(settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY)).normalize();
		Path migrationOutDir = modelModule.resolve(settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY)).normalize();
		Path livingEcore = modelModule.resolve("src/main/resources/model/demo.ecore");

		// 2. Evolve one version: freeze 1.0.0 into the legacy module, bump the living tip to 1.1.0, and
		//    scaffold the reflective migrator into the migration module (the real Freeze-and-Bump engine).
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Demo").setNewVersion("1.1.0").setBasePackage("com.example.demo")
				.setLivingEcore(livingEcore)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(migrationOutDir)
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// 3. Generate the runtime batch-upgrade seam (facade + BatchUpgradeConfigurer) into the migration module.
		RuntimeAdapterScaffold.generate("Demo", "com.example.demo", V1, "demo",
				"com.example.demo.builder.DemoEvolutionBuilder", migrationOutDir, false);

		// 4. Build the whole reactor for real against the framework p2 site.
		int timeoutMinutes = Integer.getInteger("emf.tychoItTimeoutMinutes", 15);
		BuildResult build = runMaven(mvn, reactor, timeoutMinutes);
		assertEquals("the evolved Tycho split reactor must build (mvn clean verify). Tail:\n" + tail(build.output, 80),
				0, build.exitCode);
		assertTrue("Maven reports BUILD SUCCESS", build.output.contains("BUILD SUCCESS"));

		// 5. Each module assembled an OSGi bundle jar.
		Path modelJar = oneJar(reactor.resolve("model/target"));
		Path legacyJar = oneJar(reactor.resolve("legacy/target"));
		Path migrationJar = oneJar(reactor.resolve("migration/target"));

		// 6. The migration bundle compiled the whole split-evolution output against the framework: the
		//    evolution builder, the freeze-bump migrator, and the generate-runtime facade + configurer.
		assertJarHasClass(migrationJar, "com/example/demo/builder/DemoEvolutionBuilder.class");
		assertJarHasClass(migrationJar, "com/example/demo/migrator/DemoMigratorV1_0_0.class");
		assertJarHasClass(migrationJar, "com/example/demo/runtime/DemoUpgrade.class");
		assertJarHasClass(migrationJar, "com/example/demo/runtime/DemoBatchUpgradeConfigurer.class");
		// The legacy bundle carries the frozen v1.0.0 ecore (the corpus snapshot the migrator copies from).
		assertJarHasEntry(legacyJar, "model/example.com/Demo/1.0.0/demo.ecore");
		// The living bundle carries the bumped tip ecore.
		assertJarHasEntry(modelJar, "model/demo.ecore");
	}

	// ---- helpers ---------------------------------------------------------------------------------------

	/** Runs {@code mvn -B -e -f <reactor>/pom.xml clean verify}, inheriting the environment (proxy/CA). */
	private static BuildResult runMaven(String mvn, Path reactor, int timeoutMinutes) throws Exception {
		List<String> cmd = new ArrayList<String>(Arrays.asList(
				mvn, "-B", "-e", "-f", reactor.resolve("pom.xml").toString(), "clean", "verify"));
		ProcessBuilder pb = new ProcessBuilder(cmd).directory(reactor.toFile()).redirectErrorStream(true);
		Process process = pb.start();
		StringBuilder out = new StringBuilder();
		Thread reader = new Thread(() -> {
			try (BufferedReader r = new BufferedReader(
					new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
				for (String line; (line = r.readLine()) != null;) {
					synchronized (out) {
						out.append(line).append('\n');
					}
				}
			} catch (Exception ignored) {
				// stream closed on process exit
			}
		});
		reader.setDaemon(true);
		reader.start();
		if (!process.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
			process.destroyForcibly();
			reader.join(2000);
			synchronized (out) {
				fail("mvn timed out after " + timeoutMinutes + " min. Tail:\n" + tail(out.toString(), 60));
			}
		}
		reader.join(5000);
		synchronized (out) {
			return new BuildResult(process.exitValue(), out.toString());
		}
	}

	private static final class BuildResult {
		final int exitCode;
		final String output;

		BuildResult(int exitCode, String output) {
			this.exitCode = exitCode;
			this.output = output;
		}
	}

	/** The single bundle jar a module's {@code target/} produced (fails if there isn't exactly one). */
	private static Path oneJar(Path targetDir) throws Exception {
		List<Path> jars;
		try (Stream<Path> s = Files.list(targetDir)) {
			jars = s.filter(p -> p.getFileName().toString().endsWith(".jar")).collect(Collectors.toList());
		}
		assertEquals("exactly one bundle jar in " + targetDir + " (was " + jars + ")", 1, jars.size());
		return jars.get(0);
	}

	private static void assertJarHasClass(Path jar, String entry) throws Exception {
		assertJarHasEntry(jar, entry);
	}

	private static void assertJarHasEntry(Path jar, String entry) throws Exception {
		try (JarFile jf = new JarFile(jar.toFile())) {
			assertNotNull("the bundle " + jar.getFileName() + " contains " + entry, jf.getJarEntry(entry));
		}
	}

	private static String tail(String text, int lines) {
		String[] all = text.split("\n");
		int from = Math.max(0, all.length - lines);
		StringBuilder sb = new StringBuilder();
		for (int i = from; i < all.length; i++) {
			sb.append(all[i]).append('\n');
		}
		return sb.toString();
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
