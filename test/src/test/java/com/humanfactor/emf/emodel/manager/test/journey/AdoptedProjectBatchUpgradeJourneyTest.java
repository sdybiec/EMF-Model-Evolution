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
 * A model adopted into an ordinary Maven project (jar packaging, imported into Eclipse, so it has a {@code
 * .project}) runs its own upgrades: adopt its {@code .ecore}, cut 1.1.0 with Freeze and Bump wiring the project's
 * {@code src/main/resources/plugin.xml}, generate the runtime adapter, build, and batch-upgrade a 1.0.0 file with
 * {@link BatchUpgradeCli} in a separate JVM from the build's output folder, as the IDE's Batch Upgrade and {@code
 * emodel:batch-upgrade} run it.
 */
public class AdoptedProjectBatchUpgradeJourneyTest extends JourneyTestBase {

	private static final String PROJECT = "inventory-app";
	private static final String MODEL = "Inventory";
	private static final String BASE_PACKAGE = "com.example.inventory";
	private static final String HOST = "www.example.com";
	private static final String NS_PREFIX = "http://www.example.com/Inventory";

	public void testBatchUpgradeOfAnAdoptedMavenProject() throws Exception {
		Path project = work.resolve(PROJECT);
		Files.createDirectories(project);
		Files.write(project.resolve("pom.xml"), ("<project xmlns=\"http://maven.apache.org/POM/4.0.0\">\n"
				+ "  <modelVersion>4.0.0</modelVersion>\n  <groupId>com.example</groupId>\n"
				+ "  <artifactId>" + PROJECT + "</artifactId>\n  <version>1.0.0</version>\n"
				+ "  <packaging>jar</packaging>\n</project>\n").getBytes(StandardCharsets.UTF_8));
		Files.write(project.resolve(".project"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<projectDescription>\n"
				+ "  <name>" + PROJECT + "</name>\n</projectDescription>\n").getBytes(StandardCharsets.UTF_8));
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

		Path in = Files.createDirectories(work.resolve("in"));
		Path out = work.resolve("out");
		Files.write(in.resolve("store.inventory"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<inventory:Inventory xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n"
				+ "    xmlns:inventory=\"" + NS_PREFIX + "/1.0.0\" label=\"warehouse-A\"/>\n")
				.getBytes(StandardCharsets.UTF_8));
		List<String> command = new ArrayList<String>(Arrays.asList(
				Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", classes + java.io.File.pathSeparator + System.getProperty("java.class.path"),
				BatchUpgradeCli.class.getName(),
				"--configurer", BASE_PACKAGE + ".runtime." + MODEL + "BatchUpgradeConfigurer",
				"--input", in.toString(), "--output", out.toString(), "--ext", "inventory"));
		ProcessRunner.Result run = ProcessRunner.run(command, work, 5);
		assertEquals("the batch upgrade succeeds. plugin.xml:\n" + wired + "\nOutput:\n"
				+ ProcessRunner.tail(run.output, 30), 0, run.exitCode);
		String upgraded = new String(Files.readAllBytes(out.resolve("store.inventory")), StandardCharsets.UTF_8);
		assertTrue("the file is at 1.1.0:\n" + upgraded, upgraded.contains(NS_PREFIX + "/1.1.0"));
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
