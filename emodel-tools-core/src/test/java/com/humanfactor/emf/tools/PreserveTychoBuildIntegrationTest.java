package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarInputStream;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/**
 * Heavyweight integration test: it actually <b>builds</b> a generated <em>preserve-original + Tycho</em>
 * split reactor with a real {@code mvn clean verify}, proving the generated poms / manifests / {@code
 * .target} / {@code build.properties} resolve and compile — including the migration bundle compiling
 * against the framework bundles resolved from the framework <b>p2 site</b> via {@code Require-Bundle}.
 *
 * <p><b>Opt-in, skipped by default.</b> A Tycho build needs the Eclipse release p2 (network), Tycho, {@code
 * mvn} on the path, and a <b>published/built framework p2 site</b> — none guaranteed in a plain unit-test
 * run. So this test is disabled unless {@code -Demf.tychoIt=true} <em>and</em> the framework p2 site is
 * given via {@code -Demf.frameworkP2Repo} (a {@code file:} URL of {@code
 * releng/com.humanfactor.emf.emodel.repository/target/repository}, or a published site). It also assumes
 * the framework artifacts the generated poms reference (the {@code emodel-maven-plugin} at the tooling
 * version) are installed — i.e. run it after a framework build. Override the Maven binary with {@code
 * -Demf.mvn} and the timeout with {@code -Demf.tychoItTimeoutMinutes}.
 *
 * <pre>{@code
 * mvn -pl emodel-tools-core -Dtycho.skip=true -Demf.tychoIt=true \
 *   -Demf.frameworkP2Repo=file:/abs/releng/com.humanfactor.emf.emodel.repository/target/repository \
 *   -Dtest=PreserveTychoBuildIntegrationTest test
 * }</pre>
 *
 * <p>The preserve reactor is <em>not</em> self-contained — its living bundle is the untouched original
 * outside the reactor — so the test reproduces the documented headless step: it builds a minimal living
 * OSGi bundle (the original's symbolic name) and adds it to the {@code .target} as a {@code Directory}
 * location before building. That is exactly what the generated {@code .target}'s comment tells a developer
 * to do.
 */
@EnabledIfSystemProperty(named = "emf.tychoIt", matches = "true")
class PreserveTychoBuildIntegrationTest {

	private static final String ECORE = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n"
			+ "    xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
			+ "    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"demo\"\n"
			+ "    nsURI=\"http://example.com/Demo/1.0.0\" nsPrefix=\"demo\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Demo\"/>\n"
			+ "</ecore:EPackage>\n";

	@Test
	void preserveTychoReactorBuildsAgainstTheFrameworkP2Site(@TempDir Path root) throws Exception {
		String frameworkP2Repo = System.getProperty("emf.frameworkP2Repo");
		assumeTrue(frameworkP2Repo != null && !frameworkP2Repo.trim().isEmpty(),
				"set -Demf.frameworkP2Repo to the framework p2 site (a file: URL of the releng repository output)");
		String mvn = System.getProperty("emf.mvn", "mvn");

		// 1. A single-version model project — the "original" a preserve split keeps as the living module.
		Path source = root.resolve("source");
		writeString(source.resolve("src/main/resources/model/demo.ecore"), ECORE);

		// 2. Extract preserve-original + Tycho -> a two-module legacy/migration reactor; the original's
		//    .settings are routed to it. livingProjectName=demo => the migration bundle Require-Bundles "demo".
		Path reactor = root.resolve("reactor");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("demo").setBasePackage("com.example.demo")
				.setModelName("Demo").setNsUriBase("http://example.com").setHost("example.com")
				.setModelFileBaseName("demo").setLivingProjectName("demo")
				.setPackaging(EModelProjectSpec.PackagingStyle.TYCHO).setFrameworkP2Repo(frameworkP2Repo);
		LegacySplitExtractEngine.extract(source, spec, reactor, new LegacySplitExtractEngine.Options()
				.setPreserveOriginal(true).setPackaging(EModelProjectSpec.PackagingStyle.TYCHO));

		// 3. Build the living bundle (BSN=demo) and wire it into the reactor's target platform — the
		//    documented headless step for a preserve split, whose living bundle lives outside the reactor.
		Path livingRepo = root.resolve("living-repo");
		writeLivingBundle(livingRepo.resolve("demo_1.0.0.jar"), "demo", "1.0.0");
		addDirectoryLocation(reactor.resolve("demo.target"), livingRepo);

		// 4. Build it for real.
		int timeoutMinutes = Integer.getInteger("emf.tychoItTimeoutMinutes", 12);
		BuildResult build = runMaven(mvn, reactor, timeoutMinutes);
		assertEquals(0, build.exitCode,
				"the preserve+Tycho reactor must build (mvn clean verify). Tail:\n" + tail(build.output, 60));
		assertTrue(build.output.contains("BUILD SUCCESS"), "Maven reports BUILD SUCCESS");

		// 5. The generated bundles are produced, and the migration bundle compiled its evolution builder
		//    against the framework resolved from p2.
		Path migrationJar = reactor.resolve("migration/target/demo-migration-1.0.0-SNAPSHOT.jar");
		Path legacyJar = reactor.resolve("legacy/target/demo-legacy-1.0.0-SNAPSHOT.jar");
		assertTrue(Files.isRegularFile(migrationJar), "the migration bundle jar is built: " + migrationJar);
		assertTrue(Files.isRegularFile(legacyJar), "the legacy bundle jar is built: " + legacyJar);
		assertTrue(jarHasEntry(migrationJar, "com/example/demo/builder/DemoEvolutionBuilder.class"),
				"the migration bundle contains the compiled evolution builder (compiled against the framework)");
	}

	// ---- helpers ---------------------------------------------------------------------------------------

	/** Runs {@code mvn -B -e -f <reactor>/pom.xml clean verify}, inheriting the environment (proxy/CA). */
	private static BuildResult runMaven(String mvn, Path reactor, int timeoutMinutes) throws Exception {
		List<String> cmd = Arrays.asList(mvn, "-B", "-e", "-f", reactor.resolve("pom.xml").toString(),
				"clean", "verify");
		ProcessBuilder pb = new ProcessBuilder(cmd).directory(reactor.toFile()).redirectErrorStream(true);
		Process process;
		try {
			process = pb.start();
		} catch (Exception e) {
			assumeTrue(false, "could not launch '" + mvn + "' (set -Demf.mvn): " + e);
			throw new IllegalStateException(e); // unreachable
		}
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

	/** Writes a minimal, valid OSGi bundle jar (manifest only) with the given symbolic name + version. */
	private static void writeLivingBundle(Path jar, String bsn, String version) throws Exception {
		Manifest mf = new Manifest();
		Attributes a = mf.getMainAttributes();
		a.put(Attributes.Name.MANIFEST_VERSION, "1.0");
		a.putValue("Bundle-ManifestVersion", "2");
		a.putValue("Bundle-Name", bsn + " living tip");
		a.putValue("Bundle-SymbolicName", bsn);
		a.putValue("Bundle-Version", version);
		a.putValue("Bundle-RequiredExecutionEnvironment", "JavaSE-17");
		Files.createDirectories(jar.getParent());
		try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jar), mf)) {
			// manifest-only bundle: Require-Bundle only needs the bundle to exist, not export packages
		}
	}

	/** Adds a {@code Directory} location (the living bundle) to a generated {@code .target}. */
	private static void addDirectoryLocation(Path target, Path dir) throws Exception {
		String content = new String(Files.readAllBytes(target), StandardCharsets.UTF_8);
		String location = "    <location path=\"" + dir.toAbsolutePath() + "\" type=\"Directory\"/>\n";
		Files.write(target, content.replace("  </locations>", location + "  </locations>")
				.getBytes(StandardCharsets.UTF_8));
	}

	private static boolean jarHasEntry(Path jar, String entry) throws Exception {
		try (JarInputStream in = new JarInputStream(Files.newInputStream(jar))) {
			for (java.util.jar.JarEntry e; (e = in.getNextJarEntry()) != null;) {
				if (entry.equals(e.getName())) {
					return true;
				}
			}
		}
		return false;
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

	private static void writeString(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
	}
}
