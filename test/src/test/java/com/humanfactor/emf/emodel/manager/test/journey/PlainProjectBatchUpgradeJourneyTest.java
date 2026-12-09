package com.humanfactor.emf.emodel.manager.test.journey;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;

import org.eclipse.emf.ecore.EcorePackage;

import com.humanfactor.emf.tools.engine.EvolutionWiringEngine;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.spec.EvolutionWiringSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.render.ProjectReconcile;
import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;
import com.humanfactor.emf.tools.scaffold.RuntimeAdapterScaffold;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.upgrade.BatchUpgradeCli;

/**
 * A plain single-project EModel model, as New EModel Project makes it, runs its own upgrades: scaffold it, cut
 * 1.1.0 with Freeze and Bump (wiring the project's {@code plugin.xml}, as the IDE and the Maven goal do), generate
 * its runtime adapter, build it, and batch-upgrade a 1.0.0 file with {@link BatchUpgradeCli} in a separate JVM,
 * which is how the IDE's Batch Upgrade and {@code emodel:batch-upgrade} run it.
 *
 * <p>It runs twice, with the model on the classpath in the two forms it takes: the build's output folder (what the
 * IDE launch and the Maven goals put there) and the built bundle jar (what a consumer depends on). Before 2.0.1 a
 * plain project was a plain jar with its {@code plugin.xml}, if any, at the project root: the generated evolution
 * builder's scan found none of its versions, and the upgrade failed.
 */
public class PlainProjectBatchUpgradeJourneyTest extends JourneyTestBase {

	private static final String ARTIFACT = "orders-model";
	private static final String BASE_PACKAGE = "com.example.orders";
	private static final String HOST = "www.example.com";
	private static final String NS_PREFIX = "http://www.example.com/Orders";

	public void testBatchUpgradeFromTheBuildOutputFolder() throws Exception {
		Path classes = buildPlainProject();
		assertUpgrades(classes);
	}

	public void testBatchUpgradeFromTheBundleJar() throws Exception {
		Path classes = buildPlainProject();
		assertUpgrades(bundleJar(classes));
	}

	/** Scaffolds, evolves and builds the plain project; returns its output folder (classes + resources). */
	private Path buildPlainProject() throws Exception {
		Path project = work.resolve("project");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId(ARTIFACT)
				.setBasePackage(BASE_PACKAGE).setModelName("Orders")
				.setInitialVersion("1.0.0").setNsUriBase("http://www.example.com")
				.setHost(HOST).setModelFileBaseName("model")
				.setGenerated(false);
		ProjectScaffold.generate(spec, project);
		String pom = new String(Files.readAllBytes(project.resolve("pom.xml")), StandardCharsets.UTF_8);
		assertTrue("a plain project is an OSGi bundle, so its plugin.xml is found at run time:\n" + pom,
				pom.contains("<packaging>bundle</packaging>")
						&& pom.contains("<Bundle-SymbolicName>" + ARTIFACT + "</Bundle-SymbolicName>"));
		Path pluginXml = project.resolve("src/main/resources/plugin.xml");
		assertTrue("the project registers its first version in src/main/resources/plugin.xml",
				Files.isRegularFile(pluginXml));

		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Orders").setNewVersion("1.1.0").setBasePackage(BASE_PACKAGE)
				.setLivingEcore(ecore(project, "1.0.0"))
				.setModelDirectory(project.resolve("src/main/resources/model"))
				.setOutputDirectory(project.resolve("src/main/java"))
				.setCopierStyle(CopierStyle.REFLECTIVE)
				.setPluginXml(pluginXml));
		JourneyEcoreEdits.addAttribute(ecore(project, "1.1.0"), "Orders", "status",
				EcorePackage.eINSTANCE.getEString(), "open");
		// New Migrator then wires the step again, as the IDE's wizard does by default: idempotent for the
		// migrator, and no terminal seeded into this scan-assembled plugin.xml.
		EvolutionWiringEngine.wire(pluginXml, new EvolutionWiringSpec()
				.setMigratorClass(BASE_PACKAGE + ".migrator.OrdersMigratorV1_0_0")
				.setSourcePackageUri(NS_PREFIX + "/1.0.0").setTargetPackageUri(NS_PREFIX + "/1.1.0")
				.setEvolutionLocation("orders.evolution"));
		String wired = new String(Files.readAllBytes(pluginXml), StandardCharsets.UTF_8);
		assertFalse("no emodel_evolution terminal in a scan-assembled plugin.xml:\n" + wired,
				wired.contains("emodel_evolution"));
		assertTrue("both versions stay registered after the freeze:\n" + wired,
				wired.contains(NS_PREFIX + "/1.0.0") && wired.contains(NS_PREFIX + "/1.1.0"));
		ProjectReconcile drift = ProjectReconcile.forProjectBundle(project, EModelSettings.parse(new String(
				Files.readAllBytes(project.resolve(EModelSettings.SETTINGS_PATH)), StandardCharsets.UTF_8)));
		assertTrue("the wired project is in canonical form, so the builder reports no drift:\n" + drift.render()
				+ "\nplugin.xml:\n" + wired,
				drift.isClean());

		RuntimeAdapterScaffold.generate("Orders", BASE_PACKAGE, NS_PREFIX + "/1.1.0", "model",
				BASE_PACKAGE + ".builder." + AdoptionScaffold.evolutionBuilderClassName("Orders"),
				project.resolve("src/main/java"), false);

		Path classes = project.resolve("target/classes"); // where Maven builds it, under the project
		InProcessBuild.Result build = InProcessBuild.compile(project.resolve("src/main/java"), classes);
		assertTrue("the plain project compiles; diagnostics:\n" + build.diagnostics, build.success);
		copyTree(project.resolve("src/main/resources"), classes); // what Maven's resources phase does
		return classes;
	}

	/** Batch-upgrades a 1.0.0 file in a separate JVM with {@code model} on its classpath, and checks the result. */
	private void assertUpgrades(Path model) throws Exception {
		Path in = Files.createDirectories(work.resolve("in"));
		Path out = work.resolve("out");
		Files.write(in.resolve("spring.model"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<orders:Orders xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n"
				+ "    xmlns:orders=\"" + NS_PREFIX + "/1.0.0\" name=\"Spring catalogue\"/>\n")
				.getBytes(StandardCharsets.UTF_8));

		List<String> command = new ArrayList<String>(Arrays.asList(
				Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
				"-cp", model + java.io.File.pathSeparator + System.getProperty("java.class.path"),
				BatchUpgradeCli.class.getName(),
				"--configurer", BASE_PACKAGE + ".runtime.OrdersBatchUpgradeConfigurer",
				"--input", in.toString(), "--output", out.toString(), "--ext", "model"));
		ProcessRunner.Result run = ProcessRunner.run(command, work, 5);
		assertEquals("the batch upgrade succeeds. Output:\n" + ProcessRunner.tail(run.output, 40), 0, run.exitCode);

		String upgraded = new String(Files.readAllBytes(out.resolve("spring.model")), StandardCharsets.UTF_8);
		assertTrue("the file is at 1.1.0:\n" + upgraded, upgraded.contains(NS_PREFIX + "/1.1.0"));
		assertTrue("and keeps its name:\n" + upgraded, upgraded.contains("Spring catalogue"));
	}

	/**
	 * The output folder packed as the bundle jar the scaffolded pom builds: plugin.xml at the root, a BSN, and a
	 * directory entry for each folder, as bnd writes them (the classpath migrator scan lists a package through
	 * its directory).
	 */
	private Path bundleJar(Path classes) throws Exception {
		Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		manifest.getMainAttributes().putValue("Bundle-ManifestVersion", "2");
		manifest.getMainAttributes().putValue("Bundle-SymbolicName", ARTIFACT);
		Path jar = work.resolve(ARTIFACT + "-1.0.0.jar");
		try (OutputStream file = Files.newOutputStream(jar);
				JarOutputStream out = new JarOutputStream(file, manifest);
				Stream<Path> files = Files.walk(classes)) {
			for (Path f : (Iterable<Path>) files.filter(f -> !f.equals(classes))::iterator) {
				String name = classes.relativize(f).toString().replace('\\', '/');
				if (name.equals("META-INF/MANIFEST.MF")) {
					continue; // the jar's own manifest is written above
				}
				out.putNextEntry(new JarEntry(Files.isDirectory(f) ? name + "/" : name));
				if (Files.isRegularFile(f)) {
					Files.copy(f, out);
				}
				out.closeEntry();
			}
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
		return project.resolve("src/main/resources/model/" + HOST + "/Orders/" + version + "/model.ecore");
	}
}
