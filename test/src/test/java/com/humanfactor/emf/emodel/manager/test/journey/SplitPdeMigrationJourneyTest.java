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
import com.humanfactor.emf.tools.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.ProjectScaffold;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;

import junit.framework.TestCase;

/**
 * Phase 5, native-PDE variant of {@link SplitTychoMigrationJourneyTest}: the same <b>migration round-trip on
 * built OSGi bundles</b>, but for a <b>native-PDE</b> split (bundle-root {@code plugin.xml} shipped via {@code
 * bin.includes}, not {@code src/main/resources}). It generates a native-PDE living/legacy/migration split,
 * evolves it one version with the real Freeze-and-Bump engine, generates the runtime batch-upgrade seam, wraps
 * the pom-less plug-ins in the Tycho machinery the PDE Export wizard's p2 publisher drives (as
 * {@link com.humanfactor.emf.tools.PdeFeatureExportIntegrationTest} does), builds them with a real {@code mvn
 * clean verify} against the framework p2 site, and then runs the framework's standalone {@code BatchUpgradeCli}
 * against the <b>built bundle jars</b> to upgrade a v1.0.0 instance to the terminal version.
 *
 * <p>This proves native-PDE standalone discovery end to end: the {@code plugin.xml} slices (living tip
 * {@code dynamic_package}, frozen version in the legacy bundle, migrator in the migration bundle) actually
 * ship at the jar root via {@code bin.includes} and let the classpath scan resolve the whole lineage — the
 * same round-trip {@code SplitTychoMigrationJourneyTest} proves for Maven/Tycho.
 *
 * <p><b>Opt-in, skipped by default</b> (mirrors the other Tycho ITs): needs the network, Tycho, {@code mvn},
 * and a built framework p2 site. Run with:
 * <pre>{@code
 * mvn -pl test test -Dtest=SplitPdeMigrationJourneyTest -Demf.tychoIt=true \
 *   -Demf.frameworkP2Repo=file:/abs/releng/com.humanfactor.emf.emodel.repository/target/repository
 * }</pre>
 */
public class SplitPdeMigrationJourneyTest extends TestCase {

	private static final String GROUP = "com.example";
	private static final String ARTIFACT = "demo";
	private static final String V1 = "http://example.com/Demo/1.0.0";
	private static final String V2 = "http://example.com/Demo/1.1.0";
	// Native PDE names each plug-in dir after its Bundle-SymbolicName (livingBsn = artifactId; no living name).
	private static final String MODEL = ARTIFACT;                 // demo
	private static final String LEGACY = ARTIFACT + ".legacy";    // demo.legacy
	private static final String MIGRATION = ARTIFACT + ".migration"; // demo.migration
	private static final String RUNTIME = ARTIFACT + ".runtime";  // demo.runtime (dedicated adapter plug-in)
	private static final String RELENG = ARTIFACT + ".releng";
	// Native PDE puts the migration scaffold code under the migration bundle's package; the runtime adapter
	// lives in its own <livingBsn>.runtime bundle, so the facade's package is that bundle (facadeBase = MODEL).
	private static final String MIGRATION_PKG = MIGRATION;        // demo.migration
	private static final String CONFIGURER = RUNTIME + ".DemoBatchUpgradeConfigurer"; // demo.runtime.*

	private Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-pde-split");
	}

	@Override
	protected void tearDown() throws Exception {
		if (work != null) {
			deleteRecursively(work);
		}
	}

	public void testPdeBuiltSplitMigratesAnInstance() throws Exception {
		String p2 = System.getProperty("emf.frameworkP2Repo");
		if (!"true".equals(System.getProperty("emf.tychoIt")) || p2 == null || p2.trim().isEmpty()) {
			System.out.println("SKIP SplitPdeMigrationJourneyTest: opt-in (set -Demf.tychoIt=true and "
					+ "-Demf.frameworkP2Repo=<file: url of the framework p2 site>)");
			return;
		}
		String mvn = System.getProperty("emf.mvn", "mvn");

		// 1. Generate a native-PDE living/legacy/migration split (BSN-named plug-in dirs + releng .target).
		Path reactor = work.resolve("reactor");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId(GROUP).setArtifactId(ARTIFACT).setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo")
				.setGenerated(false).setSplit(true)
				.setPackaging(PackagingStyle.PDE).setFrameworkP2Repo(p2);
		ProjectScaffold.generate(spec, reactor);

		// 2. Evolve one version. Native PDE puts the corpus under model/ (bundle root), Java under src/, and the
		//    plugin.xml at the bundle root; the migration code lives under the migration bundle's package.
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Demo").setNewVersion("1.1.0").setBasePackage("com.example.demo")
				.setMigrationBasePackage(MIGRATION_PKG)
				.setLivingEcore(reactor.resolve(MODEL + "/model/demo.ecore"))
				.setModelDirectory(reactor.resolve(LEGACY + "/model"))
				.setOutputDirectory(reactor.resolve(MIGRATION + "/src"))
				.setPluginXml(reactor.resolve(MODEL + "/plugin.xml"))
				.setLegacyPluginXml(reactor.resolve(LEGACY + "/plugin.xml"))
				.setMigrationPluginXml(reactor.resolve(MIGRATION + "/plugin.xml"))
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// 3. Generate the runtime batch-upgrade seam into a DEDICATED runtime bundle (demo.runtime): its own PDE
		//    envelope (requiring the migration bundle) + the facade in package demo.runtime, keyed off the
		//    migration bundle for the evolution builder + migrator package. Mirrors what Create Runtime Adapter
		//    does in the IDE for a native-PDE split.
		ProjectScaffold.writeRuntimeBundleEnvelope(reactor.resolve(RUNTIME), RUNTIME, MIGRATION, MODEL);
		RuntimeAdapterScaffold.generate("Demo", MODEL, MIGRATION_PKG, V1, "demo",
				MIGRATION_PKG + ".builder.DemoEvolutionBuilder", reactor.resolve(RUNTIME + "/src"), false,
				java.util.Collections.<String, String>emptyMap());

		// 4. Wrap the pom-less native plug-ins in the Tycho machinery (eclipse-plugin poms + a reactor parent
		//    resolving the split's self-contained .target) and build them for real.
		for (String plugin : new String[] { MODEL, LEGACY, MIGRATION, RUNTIME }) {
			write(reactor.resolve(plugin + "/pom.xml"), childPom(plugin, "eclipse-plugin"));
		}
		write(reactor.resolve("pom.xml"), reactorParentPom(Arrays.asList(MODEL, LEGACY, MIGRATION, RUNTIME),
				RELENG + "/" + MODEL + ".target"));

		int timeoutMinutes = Integer.getInteger("emf.tychoItTimeoutMinutes", 15);
		BuildResult build = runMaven(mvn, reactor, timeoutMinutes);
		assertEquals("the native-PDE split must build (mvn clean verify). Tail:\n" + tail(build.output, 80),
				0, build.exitCode);
		assertTrue("Maven reports BUILD SUCCESS", build.output.contains("BUILD SUCCESS"));

		// 5. Collect the built bundle jars (one per plug-in's target/) — scanned in place, beside the source
		//    .project folders. A native-PDE bundle's .project <name> IS its Bundle-SymbolicName, so the standalone
		//    scan sees an empty source-folder placeholder of the same name; the hardened scanner
		//    (StandaloneProjectScanner: jar contributions supersede an empty same-name placeholder) resolves it,
		//    so no copy-to-clean-dir is needed. See ScannerJarSupersedesEmptyProjectTest.
		List<Path> builtJars = new ArrayList<Path>();
		for (String plugin : new String[] { MODEL, LEGACY, MIGRATION, RUNTIME }) {
			builtJars.addAll(jarsIn(reactor.resolve(plugin).resolve("target")));
		}
		assertTrue("the reactor produced bundle jars (found " + builtJars + ")", builtJars.size() >= 4);

		// 6. Persist a v1.0.0 instance, then run the standalone BatchUpgradeCli against the BUILT bundle jars.
		Path inDir = work.resolve("in");
		Path outDir = work.resolve("out");
		Files.createDirectories(inDir);
		Files.write(inDir.resolve("demo-instance.demo"), v1Instance().getBytes(StandardCharsets.UTF_8));

		BuildResult migrate = runBatchUpgradeCli(builtJars, inDir, outDir, work, timeoutMinutes);
		assertEquals("the batch upgrade against the native-PDE-built bundles must succeed. Tail:\n"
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

	// ---- Tycho wrapping for the pom-less native plug-ins (mirrors PdeFeatureExportIntegrationTest) --------

	private static String reactorParentPom(List<String> modules, String targetFileRelative) {
		StringBuilder sb = new StringBuilder();
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n");
		sb.append("  <groupId>").append(GROUP).append("</groupId>\n");
		sb.append("  <artifactId>").append(ARTIFACT).append(".parent</artifactId>\n");
		sb.append("  <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  <packaging>pom</packaging>\n");
		sb.append("  <properties>\n    <tycho.version>4.0.8</tycho.version>\n  </properties>\n");
		sb.append("  <modules>\n");
		for (String module : modules) {
			sb.append("    <module>").append(module).append("</module>\n");
		}
		sb.append("  </modules>\n");
		sb.append("  <build>\n    <plugins>\n");
		sb.append("      <plugin>\n        <groupId>org.eclipse.tycho</groupId>\n");
		sb.append("        <artifactId>tycho-maven-plugin</artifactId>\n");
		sb.append("        <version>${tycho.version}</version>\n        <extensions>true</extensions>\n");
		sb.append("      </plugin>\n");
		sb.append("      <plugin>\n        <groupId>org.eclipse.tycho</groupId>\n");
		sb.append("        <artifactId>target-platform-configuration</artifactId>\n");
		sb.append("        <version>${tycho.version}</version>\n");
		sb.append("        <configuration>\n");
		sb.append("          <executionEnvironment>JavaSE-17</executionEnvironment>\n");
		sb.append("          <target>\n            <file>${maven.multiModuleProjectDirectory}/")
				.append(targetFileRelative).append("</file>\n          </target>\n");
		sb.append("          <environments>\n");
		sb.append("            <environment><os>linux</os><ws>gtk</ws><arch>x86_64</arch></environment>\n");
		sb.append("            <environment><os>win32</os><ws>win32</ws><arch>x86_64</arch></environment>\n");
		sb.append("            <environment><os>macosx</os><ws>cocoa</ws><arch>x86_64</arch></environment>\n");
		sb.append("            <environment><os>macosx</os><ws>cocoa</ws><arch>aarch64</arch></environment>\n");
		sb.append("          </environments>\n");
		sb.append("        </configuration>\n");
		sb.append("      </plugin>\n");
		sb.append("    </plugins>\n  </build>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	private static String childPom(String artifactId, String packaging) {
		return "<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n"
				+ "         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
				+ "         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n"
				+ "  <modelVersion>4.0.0</modelVersion>\n"
				+ "  <parent><groupId>" + GROUP + "</groupId><artifactId>" + ARTIFACT
				+ ".parent</artifactId><version>1.0.0-SNAPSHOT</version></parent>\n"
				+ "  <artifactId>" + artifactId + "</artifactId>\n"
				+ "  <packaging>" + packaging + "</packaging>\n"
				+ "</project>\n";
	}

	// ---- process helpers (mirror SplitTychoMigrationJourneyTest) ----------------------------------------

	private static BuildResult runMaven(String mvn, Path reactor, int timeoutMinutes) throws Exception {
		return runProcess(new ArrayList<String>(Arrays.asList(
				mvn, "-B", "-e", "-f", reactor.resolve("pom.xml").toString(), "clean", "verify")),
				reactor, timeoutMinutes);
	}

	private static BuildResult runBatchUpgradeCli(List<Path> builtJars, Path inDir, Path outDir, Path cwd,
			int timeoutMinutes) throws Exception {
		return forkMain(builtJars, "com.humanfactor.emf.upgrade.BatchUpgradeCli",
				new String[] { "--configurer", CONFIGURER, "--input", inDir.toAbsolutePath().toString(),
						"--output", outDir.toAbsolutePath().toString(), "--ext", "demo" },
				cwd, timeoutMinutes);
	}

	private static BuildResult forkMain(List<Path> builtJars, String mainClass, String[] args, Path dir,
			int timeoutMinutes) throws Exception {
		StringBuilder cp = new StringBuilder(InProcessBuild.runtimeClasspath());
		for (Path jar : builtJars) {
			cp.append(File.pathSeparator).append(jar.toAbsolutePath());
		}
		String javaBin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
		List<String> cmd = new ArrayList<String>(Arrays.asList(javaBin, "-cp", cp.toString(), mainClass));
		cmd.addAll(Arrays.asList(args));
		return runProcess(cmd, dir, timeoutMinutes);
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

	private static void write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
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
