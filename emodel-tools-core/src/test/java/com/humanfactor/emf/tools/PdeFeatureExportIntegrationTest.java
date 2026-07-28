package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

/**
 * Heavyweight integration test: it proves the <b>native-PDE feature + category</b> a split generates
 * ({@code PdeScaffold.featureXml}/{@code categoryXml}) are valid p2 inputs that assemble into the same
 * deployable, categorized p2 update site the Eclipse <i>Export &gt; Deployable features</i> wizard produces.
 *
 * <p>The interactive Export wizard cannot run headlessly, but it ultimately drives the Eclipse <b>p2
 * publisher</b> — exactly what a Tycho {@code eclipse-feature} + {@code eclipse-repository} invokes. So this
 * test harvests the generated native-PDE {@code feature.xml} + {@code category.xml} <b>verbatim</b>, wraps
 * them in that Tycho machinery around the real built split bundles, runs {@code mvn clean verify}, and
 * asserts the published p2 site contains the feature jar, the three plug-ins, and the category IU. Only the
 * driver differs (Tycho vs the IDE wizard); the p2 assembly is identical.
 *
 * <p><b>Opt-in, skipped by default</b> (same gating as {@link PreserveTychoBuildIntegrationTest}): needs the
 * network (Eclipse release p2), Tycho, {@code mvn}, and a built framework p2 site. Run with:
 *
 * <pre>{@code
 * mvn -Ptycho-it -pl emodel-tools-core -Dtycho.skip=true -Dtest=PdeFeatureExportIntegrationTest test
 * }</pre>
 */
@EnabledIfSystemProperty(named = "emf.tychoIt", matches = "true")
class PdeFeatureExportIntegrationTest {

	private static final String GROUP = "com.example";
	private static final String ARTIFACT = "demo";

	@Test
	void nativePdeFeatureAndCategoryAssembleIntoAP2Site(@TempDir Path root) throws Exception {
		String frameworkP2Repo = System.getProperty("emf.frameworkP2Repo");
		assumeTrue(frameworkP2Repo != null && !frameworkP2Repo.trim().isEmpty(),
				"set -Demf.frameworkP2Repo to the framework p2 site (a file: URL of the releng repository output)");
		String mvn = System.getProperty("emf.mvn", "mvn");

		// 1. A native-PDE split exactly as the split action writes it to the workspace root: the three
		//    BSN-named plug-ins (dir = Bundle-SymbolicName), the shared self-contained .target and the category
		//    in <livingBsn>.releng, and the deployable feature in <livingBsn>.feature.
		Path reactor = root.resolve("reactor");
		ProjectScaffold.generate(spec(frameworkP2Repo, EModelProjectSpec.PackagingStyle.PDE), reactor);

		// The plug-in dirs are their Bundle-SymbolicNames (livingBsn = the artifactId here; no living name set).
		String model = ARTIFACT;                 // demo
		String legacy = ARTIFACT + ".legacy";
		String migration = ARTIFACT + ".migration";
		String feature = ARTIFACT + ".feature";
		String releng = ARTIFACT + ".releng";

		// 2. Wrap the pom-less native plug-ins + the generated feature + category in the Tycho machinery the
		//    Export wizard's p2 publisher runs: eclipse-plugin poms on the three plug-ins, an eclipse-feature
		//    pom on the feature, an eclipse-repository pom on the category, and a reactor parent resolving the
		//    native self-contained .target. The feature's plug-in ids ARE the plug-in BSNs, so they match.
		for (String plugin : new String[] { model, legacy, migration }) {
			write(reactor.resolve(plugin + "/pom.xml"), childPom(plugin, "eclipse-plugin"));
		}
		write(reactor.resolve(feature + "/pom.xml"), childPom(feature, "eclipse-feature"));
		Path repoDir = reactor.resolve(ARTIFACT + ".repository");
		Files.createDirectories(repoDir);
		Files.copy(reactor.resolve(releng + "/category.xml"), repoDir.resolve("category.xml"));
		write(repoDir.resolve("pom.xml"), childPom(ARTIFACT + ".repository", "eclipse-repository"));
		write(reactor.resolve("pom.xml"), reactorParentPom(
				Arrays.asList(model, legacy, migration, feature, ARTIFACT + ".repository"),
				releng + "/" + model + ".target"));

		// 3. Build: the p2 publisher assembles the categorized update site.
		int timeoutMinutes = Integer.getInteger("emf.tychoItTimeoutMinutes", 12);
		BuildResult build = runMaven(mvn, reactor, timeoutMinutes);
		assertEquals(0, build.exitCode,
				"the native feature + category must assemble a p2 site. Tail:\n" + tail(build.output, 60));
		assertTrue(build.output.contains("BUILD SUCCESS"), "Maven reports BUILD SUCCESS");

		// 4. The published p2 site: the feature jar, the three BSN-named split plug-ins, and the category IU.
		Path repository = repoDir.resolve("target/repository");
		assertTrue(anyFileStartsWith(repository.resolve("features"), feature + "_"),
				"the feature is packaged into the p2 site's features/");
		for (String bundle : new String[] { model + "_", legacy + "_", migration + "_" }) {
			assertTrue(anyFileStartsWith(repository.resolve("plugins"), bundle),
					"the split bundle " + bundle + " ships under plugins/");
		}
		String content = readContentXml(repository.resolve("content.jar"));
		assertTrue(content.contains(feature + ".feature.group"), "the feature group IU is published");
		assertTrue(content.contains("org.eclipse.equinox.p2.type.category"),
				"the category.xml produced a category IU (a categorized site, as the Export wizard makes)");
	}

	// ---- helpers ---------------------------------------------------------------------------------------

	private static EModelProjectSpec spec(String frameworkP2Repo, EModelProjectSpec.PackagingStyle packaging) {
		return new EModelProjectSpec().setGroupId(GROUP).setArtifactId(ARTIFACT).setBasePackage("com.example.demo")
				.setModelName("Demo").setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost("example.com").setModelFileBaseName("demo").setGenerated(false).setSplit(true)
				.setPackaging(packaging).setFrameworkP2Repo(frameworkP2Repo);
	}

	/**
	 * The reactor parent that builds the native-PDE plug-ins (+ feature + repository) with Tycho against the
	 * split's own self-contained {@code .target} — the same p2 publisher machinery the Export wizard drives.
	 * Its artifactId is {@code <artifact>.parent} so it does not collide with the {@code <artifact>} model
	 * plug-in (whose dir/BSN is the bare artifactId under the native naming convention).
	 */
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
		sb.append("  <properties>\n");
		sb.append("    <tycho.version>4.0.8</tycho.version>\n");
		sb.append("  </properties>\n");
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
		// The native .target sits in the releng dir but <file> is resolved per-module, so reference it through
		// the reactor root (the same pattern TychoScaffold uses for its reactor-root target).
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

	/** A minimal Tycho child pom (parented to {@code <artifact>.parent}) for the given {@code packaging}. */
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

	private static boolean anyFileStartsWith(Path dir, String prefix) throws Exception {
		if (!Files.isDirectory(dir)) {
			return false;
		}
		try (Stream<Path> files = Files.list(dir)) {
			return files.anyMatch(p -> p.getFileName().toString().startsWith(prefix));
		}
	}

	/** Reads {@code content.xml} out of a p2 {@code content.jar}. */
	private static String readContentXml(Path contentJar) throws Exception {
		if (!Files.isRegularFile(contentJar)) {
			return "";
		}
		try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(contentJar))) {
			for (ZipEntry entry; (entry = zis.getNextEntry()) != null;) {
				if ("content.xml".equals(entry.getName())) {
					ByteArrayOutputStream out = new ByteArrayOutputStream();
					byte[] buffer = new byte[8192];
					for (int n; (n = zis.read(buffer)) > 0;) {
						out.write(buffer, 0, n);
					}
					return new String(out.toByteArray(), StandardCharsets.UTF_8);
				}
			}
		}
		return "";
	}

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
}
