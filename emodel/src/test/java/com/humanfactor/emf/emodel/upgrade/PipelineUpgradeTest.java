package com.humanfactor.emf.emodel.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingCopierMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Multi-step, registry-driven upgrade: a serialized v1.0.0 instance is walked
 * through {@code 1.0.0 -> 1.4.0 -> 1.5.0} by two chained
 * {@link NameMatchingCopierMigrator}s, resolved purely from the
 * {@link IMigrator.Registry} and {@link EModelEvolution.Registry}. Proves the
 * pipeline chains steps, preserves data across every hop, and lands in the
 * requested target content type.
 */
class PipelineUpgradeTest {

	private static final String V1_NS = "http://humanfactor.com/pipe/1.0.0";
	private static final String V2_NS = "http://humanfactor.com/pipe/1.4.0";
	private static final String V3_NS = "http://humanfactor.com/pipe/1.5.0";

	private final EcoreFactory ecore = EcoreFactory.eINSTANCE;
	private final EModelFactory emodel = EModelFactory.eINSTANCE;

	@AfterEach
	void cleanupRegistries() {
		IMigrator.Registry.INSTANCE.remove(V1_NS);
		IMigrator.Registry.INSTANCE.remove(V2_NS);
		EModelEvolution.Registry.INSTANCE.remove(V1_NS);
		EModelEvolution.Registry.INSTANCE.remove(V2_NS);
		EModelEvolution.Registry.INSTANCE.remove(V3_NS);
	}

	@Test
	void upgradesAcrossThreeVersionsThroughTheRegistry() throws Exception {
		EPackage v1 = buildPackage(V1_NS, 1);
		EPackage v2 = buildPackage(V2_NS, 2); // adds Item.created
		EPackage v3 = buildPackage(V3_NS, 3); // adds Item.created, Item.note

		registerFactory(V1_NS, V2_NS, V3_NS);

		EModelEvolution evolution = wireEvolution(v1, v2, v3);
		registerEvolution(evolution, V1_NS, V2_NS, V3_NS);

		// Two chained migrators keyed by their SOURCE content type.
		IMigrator.Registry.INSTANCE.put(V1_NS, new NameMatchingCopierMigrator(V1_NS, V2_NS));
		IMigrator.Registry.INSTANCE.put(V2_NS, new NameMatchingCopierMigrator(V2_NS, V3_NS));

		byte[] sourceBytes = buildV1Instance(v1);

		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader();

		assertTrue(upgrader.needsUpgrade(V1_NS), "a v1 model should need upgrading to the latest version");
		assertEquals(2, upgrader.getNumberOfUpgradesNeeded(V1_NS, V3_NS));

		InputStream upgraded = upgrader.upgradeModel(new ByteArrayInputStream(sourceBytes), V1_NS, V3_NS,
				new BasicMonitor());
		assertEquals(V3_NS, upgrader.getMostRecentContentType());
		assertTrue(upgrader.getUpgradedFileSize() > 0);

		// Re-read the upgraded bytes against the v3 package and check the data survived.
		EObject container = read(upgraded, v3, V3_NS);
		EClass v3Container = (EClass) v3.getEClassifier("Container");
		EClass v3Item = (EClass) v3.getEClassifier("Item");
		assertEquals(V3_NS, container.eClass().getEPackage().getNsURI());

		@SuppressWarnings("unchecked")
		List<EObject> migratedItems = (List<EObject>) container.eGet(v3Container.getEStructuralFeature("items"));
		assertEquals(2, migratedItems.size());
		EObject a = migratedItems.get(0);
		EObject b = migratedItems.get(1);
		assertEquals("a", a.eGet(v3Item.getEStructuralFeature("name")));
		assertEquals("b", b.eGet(v3Item.getEStructuralFeature("name")));

		// The non-containment cross-reference was carried through both hops and
		// re-targeted to the migrated peer.
		assertSame(b, a.eGet(v3Item.getEStructuralFeature("peer")));

		// Features added along the way exist on the v3 instance.
		assertNotNull(v3Item.getEStructuralFeature("created"));
		assertNotNull(v3Item.getEStructuralFeature("note"));
	}

	@Test
	void missingMigratorFailsWithAClearError() throws Exception {
		EPackage v1 = buildPackage(V1_NS, 1);
		EPackage v2 = buildPackage(V2_NS, 2);
		EPackage v3 = buildPackage(V3_NS, 3);
		registerFactory(V1_NS, V2_NS, V3_NS);
		EModelEvolution evolution = wireEvolution(v1, v2, v3);
		registerEvolution(evolution, V1_NS, V2_NS, V3_NS);

		// Only the first hop is registered; the second is missing.
		IMigrator.Registry.INSTANCE.put(V1_NS, new NameMatchingCopierMigrator(V1_NS, V2_NS));

		byte[] sourceBytes = buildV1Instance(v1);
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader();

		ModelEvolutionException ex = assertThrows(ModelEvolutionException.class,
				() -> upgrader.upgradeModel(new ByteArrayInputStream(sourceBytes), V1_NS, V3_NS, new BasicMonitor()));
		assertTrue(ex.getMessage().contains(V2_NS), "error should name the content type with no migrator");
	}

	// ---- fixtures -----------------------------------------------------------

	/**
	 * @param features 1 = name+peer; 2 adds created; 3 adds created+note.
	 */
	private EPackage buildPackage(String nsURI, int features) {
		EPackage p = ecore.createEPackage();
		p.setName("pipe");
		p.setNsPrefix("pipe");
		p.setNsURI(nsURI);

		EClass item = ecore.createEClass();
		item.setName("Item");
		p.getEClassifiers().add(item);
		item.getEStructuralFeatures().add(attribute("name"));
		if (features >= 2) {
			item.getEStructuralFeatures().add(attribute("created"));
		}
		if (features >= 3) {
			item.getEStructuralFeatures().add(attribute("note"));
		}
		EReference peer = ecore.createEReference();
		peer.setName("peer");
		peer.setEType(item);
		peer.setContainment(false);
		item.getEStructuralFeatures().add(peer);

		EClass container = ecore.createEClass();
		container.setName("Container");
		p.getEClassifiers().add(container);
		EReference items = ecore.createEReference();
		items.setName("items");
		items.setEType(item);
		items.setContainment(true);
		items.setUpperBound(-1);
		container.getEStructuralFeatures().add(items);

		return p;
	}

	private EAttribute attribute(String name) {
		EAttribute a = ecore.createEAttribute();
		a.setName(name);
		a.setEType(EcorePackage.Literals.ESTRING);
		return a;
	}

	private byte[] buildV1Instance(EPackage v1) throws Exception {
		EClass v1Container = (EClass) v1.getEClassifier("Container");
		EClass v1Item = (EClass) v1.getEClassifier("Item");
		EObject container = v1.getEFactoryInstance().create(v1Container);
		EObject a = v1.getEFactoryInstance().create(v1Item);
		a.eSet(v1Item.getEStructuralFeature("name"), "a");
		EObject b = v1.getEFactoryInstance().create(v1Item);
		b.eSet(v1Item.getEStructuralFeature("name"), "b");
		a.eSet(v1Item.getEStructuralFeature("peer"), b);
		@SuppressWarnings("unchecked")
		List<EObject> items = (List<EObject>) container.eGet(v1Container.getEStructuralFeature("items"));
		items.add(a);
		items.add(b);

		ResourceSet rs = new ResourceSetImpl();
		rs.getPackageRegistry().put(v1.getNsURI(), v1);
		rs.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(V1_NS, new XMIResourceFactoryImpl());
		Resource r = rs.createResource(URI.createURI("source.xmi"), V1_NS);
		r.getContents().add(container);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		r.save(out, null);
		return out.toByteArray();
	}

	private EObject read(InputStream in, EPackage pkg, String contentType) throws Exception {
		ResourceSet rs = new ResourceSetImpl();
		rs.getPackageRegistry().put(pkg.getNsURI(), pkg);
		rs.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(contentType, new XMIResourceFactoryImpl());
		Resource r = rs.createResource(URI.createURI("upgraded.xmi"), contentType);
		r.load(in, null);
		return r.getContents().get(0);
	}

	private void registerFactory(String... contentTypes) {
		for (String ct : contentTypes) {
			Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(ct, new XMIResourceFactoryImpl());
		}
	}

	private void registerEvolution(EModelEvolution evolution, String... nsURIs) {
		for (String nsURI : nsURIs) {
			EModelEvolution.Registry.INSTANCE.put(nsURI, evolution);
		}
	}

	private EModelEvolution wireEvolution(EPackage v1, EPackage v2, EPackage v3) {
		EModelEvolution evolution = emodel.createEModelEvolution();
		evolution.setName("pipe");

		EPackageEvolution pe = emodel.createEPackageEvolution();
		pe.setPackageId("pipe");
		evolution.getPackageEvolutions().add(pe);

		addModel(evolution, pe, v1, "1.0.0", V1_NS);
		addModel(evolution, pe, v2, "1.4.0", V2_NS);
		addModel(evolution, pe, v3, "1.5.0", V3_NS);
		return evolution;
	}

	private void addModel(EModelEvolution evolution, EPackageEvolution pe, EPackage pkg, String version,
			String contentType) {
		VersionIdentifier vid;
		try {
			vid = new VersionIdentifier(version);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		DynamicEPackageDescriptor d = emodel.createDynamicEPackageDescriptor();
		d.setVersionId(vid);
		d.setNsURI(pkg.getNsURI());
		d.setEPackage(pkg);
		pe.getDynamicEPackageDescriptors().add(d);

		EModel m = emodel.createEModel();
		m.setVersionId(vid);
		m.getDependentEPackages().add(d);
		ResourceDescriptor rd = emodel.createDynamicResourceDescriptor();
		rd.setContentType(contentType);
		m.setResourceDescriptor(rd);
		evolution.getModels().add(m);
	}
}
