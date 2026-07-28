package com.humanfactor.emf.emodel.manager.test.journey;

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.evolutionbuilder.projectmap.EModelUpgrades;
import com.humanfactor.emf.tools.CopierStyle;
import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.ProjectScaffold;

import junit.framework.TestCase;

/**
 * Phase 1 of the developer-journey harness (see {@code docs/Developer-Journey-Test-Coverage-Plan.md}, S1):
 * a green-field <b>mechanical lineage</b>. It drives the real engines to build a multi-version model whose
 * every step is a purely additive, name-matching-copiable change — the schema-change kinds that need no
 * hand-written copier body — then compiles the whole generated lineage and migrates a single version-1
 * instance all the way to the terminal, asserting each step's delta survived.
 *
 * <p>The lineage is grown one freeze-and-bump at a time (the real {@link FreezeAndBumpEngine}), and between
 * bumps the living ecore is edited with an additive delta the way a developer would in the model editor:
 * <ol>
 * <li>1.0.0 → 1.1.0: add {@code Widget.count} (EInt, default 1) — a primitive attribute with a default.</li>
 * <li>1.1.0 → 1.2.0: add {@code Widget.status} (EString, default "active") — a string attribute.</li>
 * <li>1.2.0 → 1.3.0: add a whole {@code Gadget} EClass and a {@code Widget.gadgets} containment reference to
 * it — a structural addition (new type + new containment).</li>
 * </ol>
 * A v1.0.0 {@code Widget} then migrates 1.0.0 → 1.3.0 through the three generated reflective migrators, and
 * the terminal instance is asserted to carry the two defaulted attributes and to be typed by a package that
 * defines the new class and reference. So a mechanical-step regression — a copier that fails to default a new
 * attribute, a bump that drops a classifier, a migrator that mis-links the chain — surfaces as a failed
 * migration across the lineage, not just a single-step check.
 *
 * <p>Discovery seam (as in {@link GreenFieldMigrationJourneyTest}): versions are sourced from the generated
 * ecores via {@link DynamicDirectoryEvolutionBuilder} rather than the {@code plugin.xml} classpath scan,
 * which a fresh temp project isn't on. Everything downstream — the migrator scan, the copier execution, the
 * multi-step upgrade — is the untouched runtime path.
 */
public class GreenFieldLineageJourneyTest extends TestCase {

	private static final String BASE_PACKAGE = "com.example.journey";
	private static final String MIGRATOR_PACKAGE = BASE_PACKAGE + ".migrator";
	private static final String HOST = "example.com";
	private static final String NS_PREFIX = "http://example.com/Widget";
	private static final String V1 = NS_PREFIX + "/1.0.0";
	private static final String TERMINAL = NS_PREFIX + "/1.3.0";

	private Path work;

	@Override
	protected void setUp() throws Exception {
		work = Files.createTempDirectory("journey-lineage");
	}

	@Override
	protected void tearDown() throws Exception {
		if (work != null) {
			deleteRecursively(work);
		}
	}

	public void testGreenFieldMechanicalLineageMigratesAcrossAllSteps() throws Exception {
		if (!InProcessBuild.compilerAvailable()) {
			System.out.println("SKIP GreenFieldLineageJourneyTest: no system Java compiler (JRE runtime)");
			return;
		}

		// 1. Green-field: a plain dynamic Widget project (v1.0.0 = Widget{name}).
		Path project = work.resolve("project");
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId("com.example").setArtifactId("journey")
				.setBasePackage(BASE_PACKAGE).setModelName("Widget")
				.setInitialVersion("1.0.0").setNsUriBase("http://example.com")
				.setHost(HOST).setModelFileBaseName("widget")
				.setGenerated(false);
		ProjectScaffold.generate(spec, project);

		// 2. Grow the lineage: each freeze-and-bump cuts the next version (reflective migrator), and the new
		//    tip is then edited with one additive, name-matching-copiable delta.
		bump(project, "1.0.0", "1.1.0");
		addAttribute(ecore(project, "1.1.0"), "Widget", "count", EcorePackage.eINSTANCE.getEInt(), "1");

		bump(project, "1.1.0", "1.2.0");
		addAttribute(ecore(project, "1.2.0"), "Widget", "status", EcorePackage.eINSTANCE.getEString(), "active");

		bump(project, "1.2.0", "1.3.0");
		addClassWithContainment(ecore(project, "1.3.0"), "Gadget", "Widget", "gadgets");

		// 3. Compile the whole generated lineage in-process (three migrators + their reflective copiers, plus
		//    the base copier / overlay / evolution builder the New-Project engine wrote).
		Path classes = work.resolve("classes");
		InProcessBuild.Result build = InProcessBuild.compile(project.resolve("src/main/java"), classes);
		assertTrue("the generated mechanical lineage must compile in-process; diagnostics:\n" + build.diagnostics,
				build.success);

		// 4. Migrate a v1.0.0 instance all the way to the terminal version through the generated migrators.
		ClassLoader previous = Thread.currentThread().getContextClassLoader();
		try (URLClassLoader loader = InProcessBuild.loaderOver(classes)) {
			Thread.currentThread().setContextClassLoader(loader);

			ResourceSet resourceSet = EModelUpgrades.install(new ResourceSetImpl(),
					new DynamicDirectoryEvolutionBuilder(project.resolve("src/main/resources"), "widget.ecore",
							"Widget", MIGRATOR_PACKAGE, NS_PREFIX + "/\\d+\\.\\d+\\.\\d+$", "widget"));

			Path oldFile = writeV1Instance(resourceSet);
			Resource loaded = resourceSet.getResource(URI.createFileURI(oldFile.toString()), true);
			assertUpgraded(loaded);
		} finally {
			Thread.currentThread().setContextClassLoader(previous);
		}
	}

	/** Persist a v1.0.0 Widget (just a name) the way a v1 app would have — before any of the later features. */
	private Path writeV1Instance(ResourceSet resourceSet) throws Exception {
		EPackage pkg = resourceSet.getPackageRegistry().getEPackage(V1);
		assertNotNull("v1.0.0 package registered from the generated ecore", pkg);
		EFactory factory = pkg.getEFactoryInstance();
		EClass widget = (EClass) pkg.getEClassifier("Widget");
		EObject root = factory.create(widget);
		root.eSet(widget.getEStructuralFeature("name"), "demo");

		Path oldFile = Files.createTempFile(work, "widget", ".widget");
		Resource source = new XMIResourceFactoryImpl().createResource(URI.createFileURI(oldFile.toString()));
		source.getContents().add(root);
		source.save(null);
		return oldFile;
	}

	/** The v1 instance came back at the terminal version carrying every additive step's delta. */
	private void assertUpgraded(Resource loaded) {
		EObject root = loaded.getContents().get(0);
		EClass widget = root.eClass();
		EPackage terminalPkg = widget.getEPackage();
		assertEquals("migrated to the terminal version", TERMINAL, terminalPkg.getNsURI());

		// Step 1: the primitive attribute defaulted.
		assertEquals("Widget.count defaulted by the 1.0.0 -> 1.1.0 migrator", Integer.valueOf(1),
				root.eGet(widget.getEStructuralFeature("count")));
		// Step 2: the string attribute defaulted.
		assertEquals("Widget.status defaulted by the 1.1.0 -> 1.2.0 migrator", "active",
				root.eGet(widget.getEStructuralFeature("status")));
		// Step 3: the structural addition — the new class and the new (empty) containment both exist on the tip.
		assertNotNull("the Gadget class added at 1.3.0 is on the terminal package",
				terminalPkg.getEClassifier("Gadget"));
		assertNotNull("the Widget.gadgets containment added at 1.3.0 is on the migrated instance",
				widget.getEStructuralFeature("gadgets"));
		assertTrue("Widget.gadgets is empty on a migrated v1 instance (nothing to carry over)",
				((List<?>) root.eGet(widget.getEStructuralFeature("gadgets"))).isEmpty());
	}

	// ---------------------------------------------------------------------------------------------
	// Lineage authoring: the real freeze-and-bump engine + EMF edits to the living ecore between bumps.
	// ---------------------------------------------------------------------------------------------

	/** Cut the next version off the current tip with a reflective migrator (the real Freeze-and-Bump engine). */
	private void bump(Path project, String tipVersion, String newVersion) throws Exception {
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName("Widget").setNewVersion(newVersion).setBasePackage(BASE_PACKAGE)
				.setLivingEcore(ecore(project, tipVersion))
				.setModelDirectory(project.resolve("src/main/resources/model"))
				.setOutputDirectory(project.resolve("src/main/java"))
				.setCopierStyle(CopierStyle.REFLECTIVE));
	}

	private Path ecore(Path project, String version) {
		return project.resolve("src/main/resources/model/" + HOST + "/Widget/" + version + "/widget.ecore");
	}

	/** Add {@code <className>.<attrName>} of {@code type} with a default literal to a version's living ecore. */
	private void addAttribute(Path ecoreFile, String className, String attrName, EDataType type, String defaultLiteral)
			throws Exception {
		ResourceSet rs = ecoreResourceSet();
		EPackage pkg = load(rs, ecoreFile);
		EClass owner = (EClass) pkg.getEClassifier(className);
		EAttribute attr = EcoreFactory.eINSTANCE.createEAttribute();
		attr.setName(attrName);
		attr.setEType(type);
		attr.setDefaultValueLiteral(defaultLiteral);
		owner.getEStructuralFeatures().add(attr);
		pkg.eResource().save(null);
	}

	/** Add a new EClass (with a {@code String id}) plus a {@code [0..*]} containment to it from an owner class. */
	private void addClassWithContainment(Path ecoreFile, String newClassName, String ownerClassName, String refName)
			throws Exception {
		ResourceSet rs = ecoreResourceSet();
		EPackage pkg = load(rs, ecoreFile);

		EClass added = EcoreFactory.eINSTANCE.createEClass();
		added.setName(newClassName);
		EAttribute id = EcoreFactory.eINSTANCE.createEAttribute();
		id.setName("id");
		id.setEType(EcorePackage.eINSTANCE.getEString());
		added.getEStructuralFeatures().add(id);
		pkg.getEClassifiers().add(added);

		EClass owner = (EClass) pkg.getEClassifier(ownerClassName);
		EReference ref = EcoreFactory.eINSTANCE.createEReference();
		ref.setName(refName);
		ref.setEType(added);
		ref.setContainment(true);
		ref.setUpperBound(-1);
		owner.getEStructuralFeatures().add(ref);

		pkg.eResource().save(null);
	}

	private static ResourceSet ecoreResourceSet() {
		ResourceSet rs = new ResourceSetImpl();
		rs.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
		rs.getPackageRegistry().put(EcorePackage.eNS_URI, EcorePackage.eINSTANCE);
		return rs;
	}

	private static EPackage load(ResourceSet rs, Path ecoreFile) {
		Resource resource = rs.getResource(URI.createFileURI(ecoreFile.toAbsolutePath().toString()), true);
		for (EObject content : resource.getContents()) {
			if (content instanceof EPackage) {
				return (EPackage) content;
			}
		}
		throw new IllegalStateException("no EPackage in " + ecoreFile);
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
