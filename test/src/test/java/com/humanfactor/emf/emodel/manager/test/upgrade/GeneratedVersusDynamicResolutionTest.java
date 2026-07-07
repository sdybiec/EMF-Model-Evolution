package com.humanfactor.emf.emodel.manager.test.upgrade;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.impl.DynamicEObjectImpl;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectMap;

import junit.framework.TestCase;

/**
 * Confirms that the standalone package-registry bootstrap
 * ({@link StandaloneProjectMap#findOrCreateProjectMap(ResourceSet)}) resolves each
 * versioned nsURI to the <b>generated</b> compiled {@code EPackage} rather than a
 * dynamic (Ecore-loaded) one.
 *
 * <p>This matters because {@code plugin.xml} registers <em>both</em> a
 * {@code generated_package} and a {@code dynamic_package} for every nsURI, and the
 * type-safe migrators (e.g. {@code LibraryUpgradeNameMatchingCopierV1_1_0}) cast loaded
 * objects to generated interfaces — a cast that throws {@code ClassCastException} if the
 * registry ever resolved the nsURI to a dynamic package ({@link DynamicEObjectImpl}). It
 * also checks that the per-{@code ResourceSet} registry and the global registry agree on
 * the same singleton, so instance loading and descriptor resolution can't split-brain.
 */
public class GeneratedVersusDynamicResolutionTest extends TestCase {

	private ResourceSet resourceSet;

	/** Versions whose migrators use type-safe generated classes — must resolve GENERATED. */
	private static final String[] GENERATED_NS_URIS = {
			"http://www.humanfactor.com/Library/1.1.0",
			"http://www.humanfactor.com/Library/2.0.0",
			"http://www.humanfactor.com/Library/2.1.0",
			"http://www.humanfactor.com/Library/2.1.5",
			"http://www.humanfactor.com/Library/2.2.0",
			"http://www.humanfactor.com/Person/1.1.0",
	};

	@Override
	protected void setUp() {
		resourceSet = new ResourceSetImpl();
		StandaloneProjectMap.findOrCreateProjectMap(resourceSet);
	}

	/** Every type-safe version resolves to a generated (non-dynamic) EPackage. */
	public void testGeneratedVersionsResolveGenerated() {
		for (String nsURI : GENERATED_NS_URIS) {
			EPackage pkg = resourceSet.getPackageRegistry().getEPackage(nsURI);
			assertNotNull("No EPackage resolved for " + nsURI, pkg);
			EObject instance = pkg.getEFactoryInstance().create(firstConcreteEClass(pkg));
			assertFalse(nsURI + " resolved to a DYNAMIC EPackage; type-safe copiers would fail to cast.",
					instance instanceof DynamicEObjectImpl);
		}
	}

	/** The 2.2.0 package resolves to the exact compiled generated singleton (identity). */
	public void testResolvesGeneratedSingletonIdentity() {
		EPackage pkg = resourceSet.getPackageRegistry().getEPackage("http://www.humanfactor.com/Library/2.2.0");
		assertSame("2.2.0 must resolve to the compiled library220.LibraryPackage singleton",
				com.humanfactor.emf.emodel.manager.test.model.library220.LibraryPackage.eINSTANCE, pkg);
	}

	/** The per-ResourceSet registry and the global registry must agree on the same instance. */
	public void testResourceSetAndGlobalRegistryAgree() {
		for (String nsURI : GENERATED_NS_URIS) {
			EPackage rsPkg = resourceSet.getPackageRegistry().getEPackage(nsURI);
			EPackage globalPkg = EPackage.Registry.INSTANCE.getEPackage(nsURI);
			assertSame("ResourceSet and global registries disagree for " + nsURI, rsPkg, globalPkg);
		}
	}

	private EClass firstConcreteEClass(EPackage pkg) {
		for (EClassifier classifier : pkg.getEClassifiers()) {
			if (classifier instanceof EClass) {
				EClass eClass = (EClass) classifier;
				if (!eClass.isAbstract() && !eClass.isInterface()) {
					return eClass;
				}
			}
		}
		throw new IllegalStateException("No concrete EClass in " + pkg.getNsURI());
	}
}
