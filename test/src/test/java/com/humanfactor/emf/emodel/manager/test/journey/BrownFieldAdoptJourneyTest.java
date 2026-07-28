package com.humanfactor.emf.emodel.manager.test.journey;

import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.evolutionbuilder.projectmap.EModelUpgrades;
import com.humanfactor.emf.tools.AdoptionScaffold;
import com.humanfactor.emf.tools.CopierStyle;
import com.humanfactor.emf.tools.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.ModelIntrospector;
import com.humanfactor.emf.tools.ModelIntrospector.ModelFacts;

import junit.framework.TestCase;

/**
 * Phase 3 of the developer-journey harness (see {@code docs/Developer-Journey-Test-Coverage-Plan.md}, S3): a
 * <b>brown-field adopt</b> journey. It starts from a model that already exists as a bare {@code .ecore} with
 * <i>no</i> framework authoring artifacts — no evolution builder, no copier, no settings, no genmodel — runs
 * the real <b>adopt</b> path to bring it under management, then evolves it forward and migrates an instance.
 *
 * <p>This exercises the seam the green-field journeys skip: {@code ProjectScaffold.generate} wires the
 * builder/copier up front, whereas here the model pre-exists and the tooling must <i>discover</i>
 * its identity ({@link ModelIntrospector#introspect}) and generate only the missing authoring artifacts
 * ({@link AdoptionScaffold} base copier + evolution overlay + evolution builder) — the exact adopt sequence
 * the {@code emodel:adopt} mojo runs. From there the journey is the Phase 1 shape: freeze-and-bump forward
 * three additive steps, compile the whole generated result (adopt output + the freeze-bump migrators), and
 * migrate a v1.0.0 instance across the lineage to the terminal, asserting each additive delta survived.
 *
 * <p>Discovery seam (as in the other journeys): versions are sourced from the model directory via
 * {@link DynamicDirectoryEvolutionBuilder} rather than the {@code plugin.xml} classpath scan.
 */
public class BrownFieldAdoptJourneyTest extends TestCase {

	private static final String HOST = "acme.example";
	private static final String MODEL = "Inventory";
	private static final String BASE_PACKAGE = "com.acme.inventory";
	private static final String MIGRATOR_PACKAGE = BASE_PACKAGE + ".migrator";
	private static final String NS_PREFIX = "http://acme.example/Inventory";
	private static final String V1 = NS_PREFIX + "/1.0.0";
	private static final String TERMINAL = NS_PREFIX + "/1.3.0";

	private Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-adopt");
	}

	@Override
	protected void tearDown() throws Exception {
		if (work != null) {
			deleteRecursively(work);
		}
	}

	public void testBrownFieldAdoptThenEvolveAndMigrate() throws Exception {
		if (!InProcessBuild.compilerAvailable()) {
			System.out.println("SKIP BrownFieldAdoptJourneyTest: no system Java compiler (JRE runtime)");
			return;
		}

		Path project = work.resolve("project");
		Path javaDir = project.resolve("src/main/java");
		Path modelDir = project.resolve("src/main/resources/model");

		// 1. An UNMANAGED, pre-existing model: a bare versioned ecore with no framework artifacts at all.
		Path ecoreV1 = ecore(project, "1.0.0");
		Files.createDirectories(ecoreV1.getParent());
		Files.write(ecoreV1, unmanagedEcore().getBytes(StandardCharsets.UTF_8));

		// 2. ADOPT: discover the model's identity, then generate only the missing authoring artifacts.
		ModelFacts facts = ModelIntrospector.introspect(ecoreV1, null);
		assertEquals("adopt introspected the nsURI", V1, facts.getNsURI());
		assertEquals("adopt introspected the model name (capitalized package)", MODEL, facts.getModelName());
		assertEquals("adopt introspected the instance file base name", "inventory", facts.getModelFileBaseName());
		assertFalse("the bare ecore has no genmodel, so it is not a generated model", facts.isGenerated());
		assertEquals("adopt introspected the nsURI base (version stripped)", NS_PREFIX, facts.getNsUriBase());

		// The base package cannot be introspected without a genmodel; the developer supplies it (as -Demf.basePackage).
		Path baseCopier = AdoptionScaffold.generateBaseCopier(MODEL, BASE_PACKAGE, NS_PREFIX, javaDir, false);
		Path overlay = AdoptionScaffold.generateEvolutionOverlay(MODEL, BASE_PACKAGE, javaDir, false);
		Path builder = AdoptionScaffold.generateEvolutionBuilder(MODEL, BASE_PACKAGE, NS_PREFIX,
				facts.getModelFileBaseName(), "1.0.0", MODEL, javaDir, false, false);
		assertNotNull("adopt generated the base copier", baseCopier);
		assertNotNull("adopt generated the evolution overlay", overlay);
		assertNotNull("adopt generated the evolution builder", builder);
		assertTrue("all three adopt artifacts exist on disk",
				Files.exists(baseCopier) && Files.exists(overlay) && Files.exists(builder));

		// 3. Now managed: evolve forward with additive, name-matching-copiable deltas (the Phase 1 shape).
		bump(project, "1.0.0", "1.1.0");
		JourneyEcoreEdits.addAttribute(ecore(project, "1.1.0"), MODEL, "count", EcorePackage.eINSTANCE.getEInt(), "1");

		bump(project, "1.1.0", "1.2.0");
		JourneyEcoreEdits.addAttribute(ecore(project, "1.2.0"), MODEL, "status",
				EcorePackage.eINSTANCE.getEString(), "active");

		bump(project, "1.2.0", "1.3.0");
		JourneyEcoreEdits.addAttribute(ecore(project, "1.3.0"), MODEL, "priority",
				EcorePackage.eINSTANCE.getEInt(), "5");

		// 4. Compile everything the adopt + freeze-bump path produced (the adopt-generated builder/copier/
		//    overlay and the reflective migrators) — the layer that catches adopt-scaffold defects.
		Path classes = work.resolve("classes");
		InProcessBuild.Result build = InProcessBuild.compile(javaDir, classes);
		assertTrue("the adopt-generated + evolved code must compile in-process; diagnostics:\n" + build.diagnostics,
				build.success);

		// 5. Migrate a v1.0.0 instance across the adopted-then-evolved lineage to the terminal.
		ClassLoader previous = Thread.currentThread().getContextClassLoader();
		try (URLClassLoader loader = InProcessBuild.loaderOver(classes)) {
			Thread.currentThread().setContextClassLoader(loader);

			ResourceSet resourceSet = EModelUpgrades.install(new ResourceSetImpl(),
					new DynamicDirectoryEvolutionBuilder(project.resolve("src/main/resources"), "inventory.ecore",
							MODEL, MIGRATOR_PACKAGE, NS_PREFIX + "/\\d+\\.\\d+\\.\\d+$", "inventory"));

			Path oldFile = writeV1Instance(resourceSet);
			Resource loaded = resourceSet.getResource(URI.createFileURI(oldFile.toString()), true);
			assertUpgraded(loaded);
		} finally {
			Thread.currentThread().setContextClassLoader(previous);
		}
	}

	/** Persist a v1.0.0 Inventory (just a label) the way the unmanaged model's app would have. */
	private Path writeV1Instance(ResourceSet resourceSet) throws Exception {
		EPackage pkg = resourceSet.getPackageRegistry().getEPackage(V1);
		assertNotNull("v1.0.0 package registered from the adopted ecore", pkg);
		EFactory factory = pkg.getEFactoryInstance();
		EClass inventory = (EClass) pkg.getEClassifier(MODEL);
		EObject root = factory.create(inventory);
		root.eSet(inventory.getEStructuralFeature("label"), "warehouse-A");

		Path oldFile = Files.createTempFile(work, "inventory", ".inventory");
		Resource source = new XMIResourceFactoryImpl().createResource(URI.createFileURI(oldFile.toString()));
		source.getContents().add(root);
		source.save(null);
		return oldFile;
	}

	/** The v1 instance came back at the terminal version carrying every additive step's delta. */
	private void assertUpgraded(Resource loaded) {
		EObject root = loaded.getContents().get(0);
		EClass inventory = root.eClass();
		assertEquals("migrated to the terminal version", TERMINAL, inventory.getEPackage().getNsURI());
		assertEquals("Inventory.count defaulted by the 1.0.0 -> 1.1.0 migrator", Integer.valueOf(1),
				root.eGet(inventory.getEStructuralFeature("count")));
		assertEquals("Inventory.status defaulted by the 1.1.0 -> 1.2.0 migrator", "active",
				root.eGet(inventory.getEStructuralFeature("status")));
		assertEquals("Inventory.priority defaulted by the 1.2.0 -> 1.3.0 migrator", Integer.valueOf(5),
				root.eGet(inventory.getEStructuralFeature("priority")));
		assertEquals("the pre-existing label carried through every step", "warehouse-A",
				root.eGet(inventory.getEStructuralFeature("label")));
	}

	/** Cut the next version off the current tip with a reflective migrator (the real Freeze-and-Bump engine). */
	private void bump(Path project, String tipVersion, String newVersion) throws Exception {
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName(MODEL).setNewVersion(newVersion).setBasePackage(BASE_PACKAGE)
				.setLivingEcore(ecore(project, tipVersion))
				.setModelDirectory(project.resolve("src/main/resources/model"))
				.setOutputDirectory(project.resolve("src/main/java"))
				.setCopierStyle(CopierStyle.REFLECTIVE));
	}

	private Path ecore(Path project, String version) {
		return project.resolve("src/main/resources/model/" + HOST + "/" + MODEL + "/" + version + "/inventory.ecore");
	}

	/** A bare, unmanaged EMF model: an Inventory with a label, at a conventional versioned nsURI, nothing else. */
	private static String unmanagedEcore() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
				+ "    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"inventory\" "
				+ "nsURI=\"" + V1 + "\" nsPrefix=\"inventory\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"" + MODEL + "\">\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"label\" "
				+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
				+ "  </eClassifiers>\n"
				+ "</ecore:EPackage>\n";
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
