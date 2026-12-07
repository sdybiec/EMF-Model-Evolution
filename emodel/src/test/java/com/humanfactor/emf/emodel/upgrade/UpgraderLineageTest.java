package com.humanfactor.emf.emodel.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;

/**
 * An upgrader handles one lineage: the versions of one root package. It counts the lineages an evolution holds, and
 * warns when there is more than one, since "the newest version" is then the newest of either.
 */
class UpgraderLineageTest {

	private final EModelFactory factory = EModelFactory.eINSTANCE;

	@Test
	void oneRootPackageWithDependentsIsOneLineage() {
		EModelEvolution evolution = factory.createEModelEvolution();
		EPackageEvolution library = packageEvolution(evolution, "Library");
		EPackageEvolution person = packageEvolution(evolution, "Person");
		for (String version : new String[] { "1.0.0", "2.0.0" }) {
			// Each version's root is Library; Person is a package it depends on.
			model(evolution, descriptor(library, "http://example.com/Library/" + version),
					descriptor(person, "http://example.com/Person/" + version));
		}
		assertEquals(Collections.singleton("Library"), EModelEvolutionModelUpgrader.lineages(evolution));
	}

	@Test
	void twoRootPackagesAreTwoLineages() {
		EModelEvolution evolution = factory.createEModelEvolution();
		EPackageEvolution library = packageEvolution(evolution, "Library");
		EPackageEvolution person = packageEvolution(evolution, "Person");
		model(evolution, descriptor(library, "http://example.com/Library/1.0.0"));
		model(evolution, descriptor(person, "http://example.com/Person/3.0.0"));
		assertEquals(new java.util.TreeSet<String>(Arrays.asList("Library", "Person")),
				EModelEvolutionModelUpgrader.lineages(evolution));
		// The case the warning is for: the evolution's newest version is the other package's.
		assertEquals("http://example.com/Person/3.0.0",
				evolution.getMostRecentEModelVersion().getRootEPackage().getNsURI());
		new EModelEvolutionModelUpgrader(evolution); // logs the warning; does not refuse
	}

	@Test
	void aRootOutsideAnyPackageEvolutionIsKeyedByItsNamespace() {
		EModelEvolution evolution = factory.createEModelEvolution();
		for (String nsURI : new String[] { "http://example.com/Shop/1.0.0", "http://example.com/Shop/1.1.0" }) {
			DynamicEPackageDescriptor descriptor = factory.createDynamicEPackageDescriptor();
			descriptor.setNsURI(nsURI);
			model(evolution, descriptor);
		}
		assertEquals(Collections.singleton("http://example.com/Shop/"), EModelEvolutionModelUpgrader.lineages(evolution));
	}

	private EPackageEvolution packageEvolution(EModelEvolution evolution, String packageId) {
		EPackageEvolution packageEvolution = factory.createEPackageEvolution();
		packageEvolution.setPackageId(packageId);
		evolution.getPackageEvolutions().add(packageEvolution);
		return packageEvolution;
	}

	private DynamicEPackageDescriptor descriptor(EPackageEvolution packageEvolution, String nsURI) {
		DynamicEPackageDescriptor descriptor = factory.createDynamicEPackageDescriptor();
		descriptor.setNsURI(nsURI);
		descriptor.setVersionId(version(nsURI));
		packageEvolution.getDynamicEPackageDescriptors().add(descriptor);
		return descriptor;
	}

	private static com.humanfactor.emf.upgrade.VersionIdentifier version(String nsURI) {
		try {
			return new com.humanfactor.emf.upgrade.VersionIdentifier(nsURI.substring(nsURI.lastIndexOf('/') + 1));
		} catch (com.humanfactor.emf.upgrade.VersionException e) {
			throw new IllegalArgumentException(e);
		}
	}

	private EModel model(EModelEvolution evolution, DynamicEPackageDescriptor... packages) {
		EModel eModel = factory.createEModel();
		eModel.getDependentEPackages().addAll(Arrays.asList(packages));
		eModel.setVersionId(version(packages[0].getNsURI()));
		evolution.getModels().add(eModel);
		return eModel;
	}
}
