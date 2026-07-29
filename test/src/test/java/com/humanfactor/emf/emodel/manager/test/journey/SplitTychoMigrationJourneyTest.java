package com.humanfactor.emf.emodel.manager.test.journey;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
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
 * an <b>opt-in packaging journey</b> that runs a real <b>migration on a Tycho-built OSGi split</b> — the full
 * round-trip, not just a compile/assembly. It generates a self-contained living/legacy/migration split (Tycho
 * packaging), evolves it one version with the real Freeze-and-Bump engine, generates the runtime batch-upgrade
 * seam, builds the whole reactor with a real {@code mvn clean verify} against the framework p2 site, and then
 * runs the framework's standalone {@code BatchUpgradeCli} against the <b>built bundle jars</b> to upgrade a
 * v1.0.0 instance to the terminal version.
 *
 * <p>The round-trip works because the split ships {@code plugin.xml} for standalone discovery: the scaffold
 * writes the living bundle's tip {@code dynamic_package}, and freeze-and-bump advances it while declaring the
 * frozen version's package in the legacy bundle and the migrator in the migration bundle — so the CLI's
 * classpath scan resolves the whole lineage (versions AND the migrator) from the built jars alone.
 *
 * <p>Goes beyond {@link PreserveTychoBuildIntegrationTest} (a single-version <i>preserve</i> reactor with an
 * external living stub): here the reactor is self-contained, multi-version, and actually migrates an instance.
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
	private static final String V2 = "http://example.com/Demo/1.1.0";
	private static final String CONFIGURER = "com.example.demo.runtime.DemoBatchUpgradeConfigurer";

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

	public void testTychoBuiltSplitMigratesAnInstance() throws Exception {
		String p2 = System.getProperty("emf.frameworkP2Repo");
		if (!"true".equals(System.getProperty("emf.tychoIt")) || p2 == null || p2.trim().isEmpty()) {
			System.out.println("SKIP SplitTychoMigrationJourneyTest: opt-in (set -Demf.tychoIt=true and "
					+ "-Demf.frameworkP2Repo=<file: url of the framework p2 site>)");
			return;
		}
		String mvn = System.getProperty("emf.mvn", "mvn");

		// 1. Generate a self-contained Tycho living/legacy/migration split (dynamic living tip). The scaffold
		//    ships the living bundle's tip plugin.xml + empty legacy/migration plugin.xml.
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
		// The three bundles' plugin.xml (Maven/Tycho ship src/main/resources at the jar root).
		Path livingPluginXml = modelModule.resolve("src/main/resources/plugin.xml");
		Path legacyPluginXml = legacyModelDir.getParent().resolve("plugin.xml");
		Path migrationPluginXml = migrationOutDir.getParent().resolve("resources/plugin.xml");

		// 2. Evolve one version: freeze 1.0.0 into the legacy module, bump the living tip to 1.1.0, scaffold the
		//    reflective migrator into the migration module, and wire all three bundles' plugin.xml so the built
		//    jars are discoverable standalone (living tip -> 1.1.0, legacy declares 1.0.0, migration declares the
		//    migrator).
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Demo").setNewVersion("1.1.0").setBasePackage("com.example.demo")
				.setLivingEcore(livingEcore)
				.setModelDirectory(legacyModelDir)
				.setOutputDirectory(migrationOutDir)
				.setPluginXml(livingPluginXml)
				.setLegacyPluginXml(legacyPluginXml)
				.setMigrationPluginXml(migrationPluginXml)
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// 3. Generate the runtime batch-upgrade seam (facade + BatchUpgradeConfigurer) into a DEDICATED runtime
		//    module (eclipse-plugin requiring the migration bundle), and splice it into the reactor — mirroring
		//    what Create Runtime Adapter does in the IDE for a Maven/Tycho split.
		Path runtimeModule = reactor.resolve("runtime");
		ProjectScaffold.writeRuntimeModuleEnvelope(spec, runtimeModule);
		RuntimeAdapterScaffold.generate("Demo", "com.example.demo", V1, "demo",
				"com.example.demo.builder.DemoEvolutionBuilder", runtimeModule.resolve("src/main/java"), false);
		Path reactorPom = reactor.resolve("pom.xml");
		java.nio.file.Files.write(reactorPom, ProjectScaffold.withModule(
				new String(java.nio.file.Files.readAllBytes(reactorPom), java.nio.charset.StandardCharsets.UTF_8),
				"runtime").getBytes(java.nio.charset.StandardCharsets.UTF_8));

		// 4. Build the whole reactor for real against the framework p2 site.
		int timeoutMinutes = Integer.getInteger("emf.tychoItTimeoutMinutes", 15);
		BuildResult build = runMaven(mvn, reactor, timeoutMinutes);
		assertEquals("the Tycho split reactor must build (mvn clean verify). Tail:\n" + tail(build.output, 80),
				0, build.exitCode);
		assertTrue("Maven reports BUILD SUCCESS", build.output.contains("BUILD SUCCESS"));

		// 5. Collect the built bundle jars (one per module's target/).
		List<Path> builtJars = new ArrayList<Path>();
		for (String module : new String[] { "model", "legacy", "migration", "runtime" }) {
			builtJars.addAll(jarsIn(reactor.resolve(module).resolve("target")));
		}
		assertTrue("the reactor produced bundle jars (found " + builtJars + ")", builtJars.size() >= 4);

		// 6. Persist a v1.0.0 instance, then run the framework's standalone BatchUpgradeCli against the BUILT
		//    bundle jars to upgrade it to the terminal version.
		Path inDir = work.resolve("in");
		Path outDir = work.resolve("out");
		Files.createDirectories(inDir);
		Files.write(inDir.resolve("demo-instance.demo"), v1Instance().getBytes(StandardCharsets.UTF_8));

		BuildResult migrate = runBatchUpgradeCli(builtJars, inDir, outDir, timeoutMinutes);
		assertEquals("the batch upgrade against the Tycho-built bundles must succeed. Tail:\n"
				+ tail(migrate.output, 80), 0, migrate.exitCode);

		// 7. The upgraded instance came back at the terminal version.
		List<Path> outputs = walkFiles(outDir).stream()
				.filter(p -> p.getFileName().toString().endsWith(".demo")).collect(Collectors.toList());
		assertEquals("one upgraded instance was written", 1, outputs.size());
		String upgraded = new String(Files.readAllBytes(outputs.get(0)), StandardCharsets.UTF_8);
		assertTrue("the instance was migrated to the terminal version 1.1.0; output was:\n" + upgraded,
				upgraded.contains(V2));
		assertFalse("the instance is no longer at the source version 1.0.0", upgraded.contains(V1));
	}

	/** A v1.0.0 Demo instance (a Demo with a name), the way a v1 app would have persisted it. */
	private static String v1Instance() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<demo:Demo xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:demo=\"" + V1 + "\" name=\"hello\"/>\n";
	}

	// ---- process helpers (mirrors PreserveTychoBuildIntegrationTest) -----------------------------------

	/** Runs {@code mvn -B -e -f <reactor>/pom.xml clean verify}, inheriting the environment (proxy/CA). */
	private static BuildResult runMaven(String mvn, Path reactor, int timeoutMinutes) throws Exception {
		return runProcess(new ArrayList<String>(Arrays.asList(
				mvn, "-B", "-e", "-f", reactor.resolve("pom.xml").toString(), "clean", "verify")),
				reactor, timeoutMinutes);
	}

	/**
	 * Forks {@code java -cp <framework+EMF runtime> + <built bundle jars> BatchUpgradeCli ...}. The framework
	 * runtime and the CLI come from this test module's own (expanded) runtime classpath; the built bundle jars
	 * carry the model/legacy/migration plugin.xml + ecores and the generated configurer/migrator the scan
	 * resolves.
	 */
	private static BuildResult runBatchUpgradeCli(List<Path> builtJars, Path inDir, Path outDir, int timeoutMinutes)
			throws Exception {
		StringBuilder cp = new StringBuilder(InProcessBuild.runtimeClasspath());
		for (Path jar : builtJars) {
			cp.append(File.pathSeparator).append(jar.toAbsolutePath());
		}
		String javaBin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
		List<String> cmd = new ArrayList<String>(Arrays.asList(
				javaBin, "-cp", cp.toString(), "com.humanfactor.emf.upgrade.BatchUpgradeCli",
				"--configurer", CONFIGURER, "--input", inDir.toAbsolutePath().toString(),
				"--output", outDir.toAbsolutePath().toString(), "--ext", "demo"));
		return runProcess(cmd, outDir.getParent(), timeoutMinutes);
	}

	private static BuildResult runProcess(List<String> cmd, Path dir, int timeoutMinutes) throws Exception {
		ProcessBuilder pb = new ProcessBuilder(cmd).directory(dir.toFile()).redirectErrorStream(true);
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
				fail("process timed out after " + timeoutMinutes + " min. Tail:\n" + tail(out.toString(), 60));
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

	private static List<Path> jarsIn(Path dir) throws Exception {
		if (!Files.isDirectory(dir)) {
			return new ArrayList<Path>();
		}
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(p -> p.getFileName().toString().endsWith(".jar")).collect(Collectors.toList());
		}
	}

	private static List<Path> walkFiles(Path dir) throws Exception {
		if (!Files.isDirectory(dir)) {
			return new ArrayList<Path>();
		}
		try (Stream<Path> s = Files.walk(dir)) {
			return s.filter(Files::isRegularFile).collect(Collectors.toList());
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
