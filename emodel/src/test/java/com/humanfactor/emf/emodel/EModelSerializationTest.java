package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Round-trips an {@link EModelEvolution} instance through XMI to verify the
 * reflective layer (eGet/eSet/eIsSet), datatype conversion, and cross-reference
 * resolution.
 */
class EModelSerializationTest {

	@Test
	void xmiRoundTrip(@TempDir File tmp) throws Exception {
		EModelMetamodelTest.Fixture f = new EModelMetamodelTest.Fixture();
		File file = new File(tmp, "evolution.emodel");
		URI uri = URI.createFileURI(file.getAbsolutePath());

		// Save
		Resource saveResource = newResourceSet().createResource(uri);
		saveResource.getContents().add(f.evolution);
		saveResource.save(null);
		assertTrue(file.length() > 0);

		// Load into a fresh resource set
		ResourceSet loadSet = newResourceSet();
		Resource loadResource = loadSet.getResource(uri, true);
		EModelEvolution loaded = (EModelEvolution) loadResource.getContents().get(0);

		assertEquals("RML", loaded.getName());
		assertEquals(3, loaded.getModels().size());
		assertEquals(1, loaded.getPackageEvolutions().size());

		// Derived operation recomputes on the loaded graph
		EModel mostRecent = loaded.getMostRecentEModelVersion();
		assertEquals(new VersionIdentifier("1.5.0"), mostRecent.getVersionId());
		assertSame(mostRecent, loaded.findEModel("http://humanfactor.com/RML/1.5.0"));

		// Cross-references survived serialization: the migrator chain resolves
		EModel loaded100 = loaded.findEModel(new VersionIdentifier("1.0.0"));
		assertNotNull(loaded100.getMigrator());
		assertEquals(new VersionIdentifier("1.4.0"), loaded100.getMigrator().getNextEModel().getVersionId());
		// containment opposite restored
		assertSame(loaded100, loaded100.getMigrator().getSourceEModel());

		// dynamic vs generated descriptor lookup on the loaded graph
		assertNotNull(loaded.findEPackageDescriptor("RML", new VersionIdentifier("1.5.0"),
				EPackageDescriptorType.GENERATED));
	}

	private static ResourceSet newResourceSet() {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("emodel",
				new XMIResourceFactoryImpl());
		resourceSet.getPackageRegistry().put(EModelPackage.eNS_URI, EModelPackage.eINSTANCE);
		return resourceSet;
	}
}
