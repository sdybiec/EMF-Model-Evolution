package com.humanfactor.emf.emodel.upgrade.copier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * End-to-end migration through the {@link VersionCopier} engine: a v1 instance is
 * upgraded to v2 by the name-matching {@link NameMatchingCopierMigrator}, driven by
 * an {@link EModelEvolution} that maps the source package to its target package.
 */
class MigrationCopierTest {

	private static final String V1_NS = "http://humanfactor.com/test/1.0.0";
	private static final String V2_NS = "http://humanfactor.com/test/2.0.0";

	private final EcoreFactory ecore = EcoreFactory.eINSTANCE;
	private final EModelFactory emodel = EModelFactory.eINSTANCE;

	@Test
	void migratesNameCompatibleInstanceAcrossVersions() throws Exception {
		EPackage v1 = buildPackage(V1_NS, false);
		EPackage v2 = buildPackage(V2_NS, true); // v2 adds Item.created

		// The migrator re-serializes into a resource of the target content type.
		Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(V1_NS, new XMIResourceFactoryImpl());
		Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(V2_NS, new XMIResourceFactoryImpl());

		EModelEvolution evolution = wireEvolution(v1, v2);
		EModel targetEModel = evolution.findEModel(new VersionIdentifier("2.0.0"));

		// Build a v1 instance: Container[items=[a(peer->b), b]] inside an XMI resource.
		EClass v1Container = (EClass) v1.getEClassifier("Container");
		EClass v1Item = (EClass) v1.getEClassifier("Item");
		EObject container = v1.getEFactoryInstance().create(v1Container);
		EObject a = newItem(v1, v1Item, "a");
		EObject b = newItem(v1, v1Item, "b");
		a.eSet(v1Item.getEStructuralFeature("peer"), b);
		items(container, v1Container).add(a);
		items(container, v1Container).add(b);

		ResourceSet resourceSet = new ResourceSetImpl();
		Resource sourceResource = resourceSet.createResource(URI.createURI("source.xmi"), V1_NS);
		sourceResource.getContents().add(container);

		// Migrate.
		NameMatchingCopierMigrator migrator = new NameMatchingCopierMigrator(V1_NS, V2_NS);
		migrator.setNextEModel(targetEModel);
		EObject migrated = migrator.migrate(container, new BasicMonitor());

		// The instance is now in the v2 package.
		assertNotNull(migrated);
		assertEquals(V2_NS, migrated.eClass().getEPackage().getNsURI());
		assertEquals("Container", migrated.eClass().getName());

		EClass v2Container = (EClass) v2.getEClassifier("Container");
		EClass v2Item = (EClass) v2.getEClassifier("Item");
		List<?> migratedItems = (List<?>) migrated.eGet(v2Container.getEStructuralFeature("items"));
		assertEquals(2, migratedItems.size());

		EObject mA = (EObject) migratedItems.get(0);
		EObject mB = (EObject) migratedItems.get(1);
		assertEquals("a", mA.eGet(v2Item.getEStructuralFeature("name")));
		assertEquals("b", mB.eGet(v2Item.getEStructuralFeature("name")));

		// Cross-reference copied and re-targeted to the migrated instance.
		assertSame(mB, mA.eGet(v2Item.getEStructuralFeature("peer")));

		// The feature added in v2 defaults (nothing to copy from v1).
		assertNull(mA.eGet(v2Item.getEStructuralFeature("created")));
	}

	// ---- fixture helpers ----------------------------------------------------

	private EPackage buildPackage(String nsURI, boolean addCreated) {
		EPackage p = ecore.createEPackage();
		p.setName("test");
		p.setNsPrefix("test");
		p.setNsURI(nsURI);

		EClass item = ecore.createEClass();
		item.setName("Item");
		p.getEClassifiers().add(item);
		EAttribute name = ecore.createEAttribute();
		name.setName("name");
		name.setEType(EcorePackage.Literals.ESTRING);
		item.getEStructuralFeatures().add(name);
		if (addCreated) {
			EAttribute created = ecore.createEAttribute();
			created.setName("created");
			created.setEType(EcorePackage.Literals.ESTRING);
			item.getEStructuralFeatures().add(created);
		}
		EReference peer = ecore.createEReference();
		peer.setName("peer");
		peer.setEType(item);
		peer.setContainment(false);
		item.getEStructuralFeatures().add(peer);

		EClass container = ecore.createEClass();
		container.setName("Container");
		p.getEClassifiers().add(container);
		EReference itemsRef = ecore.createEReference();
		itemsRef.setName("items");
		itemsRef.setEType(item);
		itemsRef.setContainment(true);
		itemsRef.setUpperBound(-1);
		container.getEStructuralFeatures().add(itemsRef);

		return p;
	}

	private EObject newItem(EPackage pkg, EClass itemClass, String name) {
		EObject item = pkg.getEFactoryInstance().create(itemClass);
		item.eSet(itemClass.getEStructuralFeature("name"), name);
		return item;
	}

	@SuppressWarnings("unchecked")
	private List<EObject> items(EObject container, EClass containerClass) {
		return (List<EObject>) container.eGet(containerClass.getEStructuralFeature("items"));
	}

	private EModelEvolution wireEvolution(EPackage v1, EPackage v2) throws Exception {
		EModelEvolution evolution = emodel.createEModelEvolution();
		evolution.setName("test");

		EPackageEvolution pe = emodel.createEPackageEvolution();
		pe.setPackageId("test");
		evolution.getPackageEvolutions().add(pe);

		DynamicEPackageDescriptor d1 = emodel.createDynamicEPackageDescriptor();
		d1.setVersionId(new VersionIdentifier("1.0.0"));
		d1.setNsURI(v1.getNsURI());
		d1.setEPackage(v1);
		pe.getDynamicEPackageDescriptors().add(d1);

		DynamicEPackageDescriptor d2 = emodel.createDynamicEPackageDescriptor();
		d2.setVersionId(new VersionIdentifier("2.0.0"));
		d2.setNsURI(v2.getNsURI());
		d2.setEPackage(v2);
		pe.getDynamicEPackageDescriptors().add(d2);

		EModel m1 = emodel.createEModel();
		m1.setVersionId(new VersionIdentifier("1.0.0"));
		m1.getDependentEPackages().add(d1); // sets d1.eModel opposite
		evolution.getModels().add(m1);

		EModel m2 = emodel.createEModel();
		m2.setVersionId(new VersionIdentifier("2.0.0"));
		m2.getDependentEPackages().add(d2);
		evolution.getModels().add(m2);

		return evolution;
	}
}
