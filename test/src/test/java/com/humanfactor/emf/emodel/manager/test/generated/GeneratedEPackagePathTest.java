package com.humanfactor.emf.emodel.manager.test.generated;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URL;
import java.util.Collections;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.codegen.ecore.genmodel.GenModelPackage;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;
import com.humanfactor.emf.emodel.test.model.library.LibraryPackage;

import junit.framework.TestCase;

/**
 * End-to-end coverage of the <b>generated</b>-EPackage resolution path — the
 * counterpart to {@code ModelVersionUpgradeTest}, which exercises the
 * <b>dynamic</b> (.ecore-loaded) path.
 *
 * <p>Drives the real, compiled v2.3.0 Library model (the {@code test.model.library}
 * module) through:
 * <ul>
 *   <li>{@link GeneratedEPackageDescriptor#loadEPackage()} — reflectively invoking
 *       {@code LibraryPackageImpl.init()} to obtain the generated EPackage
 *       singleton;</li>
 *   <li>{@code getPackageImplClassName()} / {@code getResourceFactoryImplClassName()}
 *       — deriving the impl and resource-factory class names from the GenModel;</li>
 *   <li>{@link GeneratedResourceDescriptor#getResourceFactoryClassName()} and
 *       {@code getFactoryDescriptor()} — building the generated resource factory;</li>
 *   <li>a full save/reload round-trip of a generated instance through that factory.</li>
 * </ul>
 */
public class GeneratedEPackagePathTest extends TestCase {

	private static final String LIBRARY_NS_URI = LibraryPackage.eNS_URI; // http://www.humanfactor.com/Library/2.3.0
	private static final String PKG_IMPL =
			"com.humanfactor.emf.emodel.test.model.library.impl.LibraryPackageImpl";
	private static final String RF_IMPL =
			"com.humanfactor.emf.emodel.test.model.library.util.LibraryResourceFactoryImpl";

	private final EModelFactory factory = EModelFactory.eINSTANCE;
	private ClassLoader previousTccl;

	@Override
	protected void setUp() {
		// GeneratedEPackageDescriptorImpl.loadEPackageClass / the standalone
		// factory-descriptor path resolve generated classes via the plugin's
		// class loader (thread context loader). Pin it to this test's loader.
		previousTccl = Thread.currentThread().getContextClassLoader();
		Thread.currentThread().setContextClassLoader(getClass().getClassLoader());

		// Standalone bootstrap that Eclipse would provide: resource factories for
		// .ecore/.genmodel and the GenModel package, so getGenModel() can load the
		// GenModel to derive impl class names.
		GenModelPackage.eINSTANCE.eClass();
		Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap()
				.put("ecore", new EcoreResourceFactoryImpl());
		Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap()
				.put("genmodel", new XMIResourceFactoryImpl());
	}

	@Override
	protected void tearDown() {
		Thread.currentThread().setContextClassLoader(previousTccl);
	}

	/** loadEPackage() resolves to the generated singleton via reflective init(). */
	public void testLoadGeneratedEPackageByReflection() throws Exception {
		GeneratedEPackageDescriptor descriptor = factory.createGeneratedEPackageDescriptor();
		descriptor.setNsURI(LIBRARY_NS_URI);
		descriptor.setPackageImplClassName(PKG_IMPL); // explicit: no GenModel needed

		EPackage loaded = descriptor.loadEPackage();

		assertNotNull("generated EPackage should load", loaded);
		assertEquals(LIBRARY_NS_URI, loaded.getNsURI());
		assertSame("must be the generated LibraryPackage singleton", LibraryPackage.eINSTANCE, loaded);
	}

	/** getPackageImplClassName()/getResourceFactoryImplClassName() derive names from the GenModel. */
	public void testDeriveClassNamesFromGenModel() throws Exception {
		URI genModelURI = locateGenModel();
		// getGenModel() gates on the nsURI being present in the location map.
		EcorePlugin.getEPackageNsURIToGenModelLocationMap(false).put(LIBRARY_NS_URI, genModelURI);

		GeneratedEPackageDescriptor descriptor = factory.createGeneratedEPackageDescriptor();
		descriptor.setNsURI(LIBRARY_NS_URI);
		descriptor.setGenModelURI(genModelURI);

		assertEquals(PKG_IMPL, descriptor.getPackageImplClassName());
		assertEquals(RF_IMPL, descriptor.getResourceFactoryImplClassName());
	}

	/** A GeneratedResourceDescriptor derives its factory from the generated root EPackage. */
	public void testGeneratedResourceDescriptorBuildsFactory() throws Exception {
		EModel eModel = newGeneratedEModel(/* setPackageImpl */ false);
		GeneratedResourceDescriptor resourceDescriptor =
				(GeneratedResourceDescriptor) eModel.getResourceDescriptor();

		assertEquals(RF_IMPL, resourceDescriptor.getResourceFactoryClassName());

		Resource.Factory built = resourceDescriptor.getFactoryDescriptor().createFactory();
		assertNotNull("generated resource factory should be built", built);
		assertEquals(RF_IMPL, built.getClass().getName());
	}

	/** Full round-trip: generated package + generated factory serialize and reload an instance. */
	public void testGeneratedFactoryRoundTrip() throws Exception {
		EModel eModel = newGeneratedEModel(/* setPackageImpl */ true);
		GeneratedEPackageDescriptor epkg =
				(GeneratedEPackageDescriptor) eModel.getRootEPackage();
		GeneratedResourceDescriptor resourceDescriptor =
				(GeneratedResourceDescriptor) eModel.getResourceDescriptor();

		EPackage library = epkg.loadEPackage();
		Resource.Factory generatedFactory = resourceDescriptor.getFactoryDescriptor().createFactory();
		assertNotNull(generatedFactory);

		// Build a Library instance with the generated package's own factory.
		EClass libraryClass = (EClass) library.getEClassifier("Library");
		assertNotNull("Library EClass", libraryClass);
		EObject libraryObject = library.getEFactoryInstance().create(libraryClass);
		libraryObject.eSet(libraryClass.getEStructuralFeature("name"), "Round Trip Library");

		URI uri = URI.createURI("generated-path.library");

		// Save through the generated resource factory.
		ResourceSet saveSet = new ResourceSetImpl();
		saveSet.getPackageRegistry().put(LIBRARY_NS_URI, library);
		saveSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("library", generatedFactory);
		Resource saveResource = saveSet.createResource(uri);
		saveResource.getContents().add(libraryObject);

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		saveResource.save(out, Collections.emptyMap());
		String xml = out.toString("UTF-8");
		assertTrue("serialized XML should carry the library nsURI: " + xml, xml.contains(LIBRARY_NS_URI));

		// Reload through a fresh set using the same generated factory.
		ResourceSet loadSet = new ResourceSetImpl();
		loadSet.getPackageRegistry().put(LIBRARY_NS_URI, library);
		loadSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
				.put("library", resourceDescriptor.getFactoryDescriptor().createFactory());
		Resource loadResource = loadSet.createResource(uri);
		loadResource.load(new ByteArrayInputStream(xml.getBytes("UTF-8")), Collections.emptyMap());

		assertEquals(1, loadResource.getContents().size());
		EObject reloaded = loadResource.getContents().get(0);
		assertEquals("Library", reloaded.eClass().getName());
		assertEquals("Round Trip Library",
				reloaded.eGet(reloaded.eClass().getEStructuralFeature("name")));
	}

	// --- helpers ------------------------------------------------------------

	/** An EModel whose root dependent EPackage and resource descriptor are both generated. */
	private EModel newGeneratedEModel(boolean setPackageImpl) {
		GeneratedEPackageDescriptor epkg = factory.createGeneratedEPackageDescriptor();
		epkg.setNsURI(LIBRARY_NS_URI);
		epkg.setResourceFactoryImplClassName(RF_IMPL);
		if (setPackageImpl) {
			epkg.setPackageImplClassName(PKG_IMPL);
		}
		EModel eModel = factory.createEModel();
		eModel.getDependentEPackages().add(epkg); // getRootEPackage() == first dependent
		eModel.setResourceDescriptor(factory.createGeneratedResourceDescriptor());
		return eModel;
	}

	private URI locateGenModel() {
		URL url = getClass().getClassLoader().getResource("model/library.genmodel");
		assertNotNull("library.genmodel must be on the test classpath", url);
		return URI.createURI(url.toString());
	}
}
