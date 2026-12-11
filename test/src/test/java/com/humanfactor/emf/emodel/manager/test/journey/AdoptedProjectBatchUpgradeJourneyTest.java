package com.humanfactor.emf.emodel.manager.test.journey;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.render.ProjectReconcile;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.scaffold.RuntimeAdapterScaffold;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.upgrade.BatchUpgradeCli;

/**
 * A model adopted into an ordinary Maven project (jar packaging, not an OSGi bundle) runs its own upgrades: adopt
 * its {@code .ecore}, cut 1.1.0 with Freeze and Bump wiring the project's {@code src/main/resources/plugin.xml},
 * generate the runtime adapter, build, and batch-upgrade a 1.0.0 file with {@link BatchUpgradeCli} in a separate
 * JVM, as the IDE's Batch Upgrade and {@code emodel:batch-upgrade} run it. Three ways the model reaches the runtime:
 * the build's output folder of a project imported into Eclipse (found by its {@code .project}) and of a Maven-only
 * project (found by its {@code pom.xml}), and the plain jar a consumer depends on (found by its {@code
 * pom.properties}).
 */
public class AdoptedProjectBatchUpgradeJourneyTest extends JourneyTestBase {

	private static final String PROJECT = "inventory-app";
	private static final String MODEL = "Inventory";
	private static final String BASE_PACKAGE = "com.example.inventory";
	private static final String HOST = "www.example.com";
	private static final String NS_PREFIX = "http://www.example.com/Inventory";

	/** Imported into Eclipse: the output folder is found by the project's {@code .project}. */
	public void testBatchUpgradeFromTheOutputFolderOfAnEclipseProject() throws Exception {
		assertUpgrades(adoptAndBuild(true));
	}

	/** Maven only (emodel:adopt, no IDE): the output folder is found by the project's {@code pom.xml}. */
	public void testBatchUpgradeFromTheOutputFolderOfAMavenOnlyProject() throws Exception {
		assertUpgrades(adoptAndBuild(false));
	}

	/** A consumer of the plain jar: no bundle name, no {@code .project}, found by its {@code pom.properties}. */
	public void testBatchUpgradeFromThePlainJar() throws Exception {
		assertUpgrades(plainJar(adoptAndBuild(false)));
	}

	/** Adopts the model into the Maven project, freezes 1.1.0, generates the adapter, builds; returns the classes. */
	private Path adoptAndBuild(boolean eclipseProject) throws Exception {
		Path project = work.resolve(PROJECT);
		Files.createDirectories(project);
		Files.write(project.resolve("pom.xml"), ("<project xmlns=\"http://maven.apache.org/POM/4.0.0\">\n"
				+ "  <modelVersion>4.0.0</modelVersion>\n  <groupId>com.example</groupId>\n"
				+ "  <artifactId>" + PROJECT + "</artifactId>\n  <version>1.0.0</version>\n"
				+ "  <packaging>jar</packaging>\n</project>\n").getBytes(StandardCharsets.UTF_8));
		if (eclipseProject) {
			Files.write(project.resolve(".project"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
					+ "<projectDescription>\n  <name>" + PROJECT + "</name>\n</projectDescription>\n")
					.getBytes(StandardCharsets.UTF_8));
		}
		Path v1 = ecore(project, "1.0.0");
		Files.createDirectories(v1.getParent());
		Files.write(v1, ecoreXml(NS_PREFIX + "/1.0.0").getBytes(StandardCharsets.UTF_8));

		// Adopt, as the IDE's Add EModel Evolution and emodel:adopt do: the authoring artifacts, scanning this project.
		Path javaDir = project.resolve("src/main/java");
		AdoptionScaffold.generateBaseCopier(MODEL, BASE_PACKAGE, NS_PREFIX, javaDir, false);
		AdoptionScaffold.generateEvolutionOverlay(MODEL, BASE_PACKAGE, javaDir, false);
		AdoptionScaffold.generateEvolutionBuilder(MODEL, BASE_PACKAGE, NS_PREFIX, "inventory", "1.0.0", PROJECT, javaDir,
				false, false);

		Path pluginXml = project.resolve("src/main/resources/plugin.xml");
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName(MODEL).setNewVersion("1.1.0").setBasePackage(BASE_PACKAGE)
				.setLivingEcore(v1)
				.setModelDirectory(project.resolve("src/main/resources/model"))
				.setOutputDirectory(javaDir)
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setPluginXml(pluginXml));
		RuntimeAdapterScaffold.generate(MODEL, BASE_PACKAGE, NS_PREFIX + "/1.1.0", "inventory",
				BASE_PACKAGE + ".builder." + AdoptionScaffold.evolutionBuilderClassName(MODEL), javaDir, false);
		String wired = new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		assertTrue("both versions are registered after the first freeze:\n" + wired,
				wired.contains(NS_PREFIX + "/1.0.0\"") && wired.contains(NS_PREFIX + "/1.1.0\""));
		EModelSettings settings = new EModelSettings().set(EModelSettings.MODEL_NAME, MODEL)
				.set(EModelSettings.BASE_PACKAGE, BASE_PACKAGE);
		ProjectReconcile drift = ProjectReconcile.forProjectBundle(project, settings);
		assertTrue("the adopted project is in canonical form, so the builder reports no drift:\n" + drift.render(),
				drift.isClean());

		Path classes = project.resolve("target/classes");
		InProcessBuild.Result build = InProcessBuild.compile(javaDir, classes);
		assertTrue("the adopted project compiles; diagnostics:\n" + build.diagnostics, build.success);
		copyTree(project.resolve("src/main/resources"), classes);
		return classes;
	}

	/** Batch-upgrades a 1.0.0 file in a separate JVM with {@code model} on its classpath, and checks the result. */
	private void assertUpgrades(Path model) throws Exception {
		String wired = new String(Files.readAllBytes(work.resolve(PROJECT).resolve("src/main/resources/plugin.xml")),
				StandardCharsets.UTF_8);
		Path in = Files.createDirectories(work.resolve("in"));
		Path out = work.resolve("out");
		Files.write(in.resolve("store.inventory"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<inventory:Inventory xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n"
				+ "    xmlns:inventory=\"" + NS_PREFIX + "/1.0.0\" label=\"warehouse-A\"/>\n")
				.getBytes(StandardCharsets.UTF_8));
		List<String> command = new ArrayList<String>(Arrays.asList(
				Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", model + java.io.File.pathSeparator + System.getProperty("java.class.path"),
				BatchUpgradeCli.class.getName(),
				"--configurer", BASE_PACKAGE + ".runtime." + MODEL + "BatchUpgradeConfigurer",
				"--input", in.toString(), "--output", out.toString(), "--ext", "inventory"));
		ProcessRunner.Result run = ProcessRunner.run(command, work, 5);
		assertEquals("the batch upgrade succeeds. plugin.xml:\n" + wired + "\nOutput:\n"
				+ ProcessRunner.tail(run.output, 30), 0, run.exitCode);
		String upgraded = new String(Files.readAllBytes(out.resolve("store.inventory")), StandardCharsets.UTF_8);
		assertTrue("the file is at 1.1.0:\n" + upgraded, upgraded.contains(NS_PREFIX + "/1.1.0"));
	}

	/**
	 * The classes packed as maven-jar-plugin packs an ordinary project: a manifest with no bundle name, and the
	 * {@code META-INF/maven/<groupId>/<artifactId>/pom.properties} it records the coordinates in.
	 */
	private Path plainJar(Path classes) throws Exception {
		java.util.jar.Manifest manifest = new java.util.jar.Manifest();
		manifest.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
		Path jar = work.resolve(PROJECT + "-1.0.0.jar");
		try (java.io.OutputStream file = Files.newOutputStream(jar);
				java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(file, manifest);
				Stream<Path> files = Files.walk(classes)) {
			for (Path f : (Iterable<Path>) files.filter(f -> !f.equals(classes))::iterator) {
				String name = classes.relativize(f).toString().replace('\\', '/');
				out.putNextEntry(new java.util.jar.JarEntry(Files.isDirectory(f) ? name + "/" : name));
				if (Files.isRegularFile(f)) {
					Files.copy(f, out);
				}
				out.closeEntry();
			}
			for (String dir : new String[] { "META-INF/maven/", "META-INF/maven/com.example/",
					"META-INF/maven/com.example/" + PROJECT + "/" }) {
				out.putNextEntry(new java.util.jar.JarEntry(dir));
				out.closeEntry();
			}
			out.putNextEntry(new java.util.jar.JarEntry("META-INF/maven/com.example/" + PROJECT + "/pom.properties"));
			out.write(("groupId=com.example\nartifactId=" + PROJECT + "\nversion=1.0.0\n").getBytes(StandardCharsets.UTF_8));
			out.closeEntry();
		}
		return jar;
	}

	private static void copyTree(Path from, Path to) throws Exception {
		try (Stream<Path> files = Files.walk(from)) {
			for (Path f : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
				Path target = to.resolve(from.relativize(f).toString());
				Files.createDirectories(target.getParent());
				Files.copy(f, target);
			}
		}
	}

	private static Path ecore(Path project, String version) {
		return project.resolve("src/main/resources/model/" + HOST + "/" + MODEL + "/" + version + "/inventory.ecore");
	}

	private static String ecoreXml(String nsUri) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
				+ "    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"inventory\" "
				+ "nsURI=\"" + nsUri + "\" nsPrefix=\"inventory\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"" + MODEL + "\">\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"label\" "
				+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
				+ "  </eClassifiers>\n"
				+ "</ecore:EPackage>\n";
	}
}
