package com.humanfactor.emf.emodel.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader.Lineages;
import com.humanfactor.emf.upgrade.ContentTypeStatus;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.NewerVersionException;

/**
 * An upgrader handles one lineage: the versions of one root package. It counts the lineages an evolution holds, and
 * when there is more than one, since "the newest version" is then the newest of either, it does as its
 * {@link Lineages} policy says: answers per lineage (the default since 2.0), refuses, or warns (1.x's default).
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
		new EModelEvolutionModelUpgrader(evolution, Lineages.WARN); // logs the warning; does not refuse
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

	@Test
	void theRefusePolicyRefusesTwoLineagesNamingThem() {
		IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
				() -> new EModelEvolutionModelUpgrader(twoLineages(), Lineages.REFUSE));
		assertTrue(refused.getMessage().contains("[Library, Person]"), refused.getMessage());
	}

	@Test
	void everyPolicyTakesOneLineageAsItIs() throws Exception {
		EModelEvolution evolution = factory.createEModelEvolution();
		EPackageEvolution library = packageEvolution(evolution, "Library");
		model(evolution, descriptor(library, "http://example.com/Library/1.0.0"));
		model(evolution, descriptor(library, "http://example.com/Library/2.0.0"));
		for (Lineages policy : Lineages.values()) {
			EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution, policy);
			assertEquals("http://example.com/Library/2.0.0", upgrader.getMostRecentContentType(), policy.name());
			assertTrue(upgrader.needsUpgrade("http://example.com/Library/1.0.0"), policy.name());
		}
	}

	@Test
	void theWarnPolicyAnswersWithTheNewestOfEither() throws Exception {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(twoLineages(), Lineages.WARN);
		assertEquals(Lineages.WARN, upgrader.getLineagePolicy());
		// What the warning is about: Library 2.0.0 is current, but the upgrader calls it older than Person 3.0.0.
		assertEquals("http://example.com/Person/3.0.0", upgrader.getMostRecentContentType());
		assertEquals(ContentTypeStatus.OLDER, upgrader.classify("http://example.com/Library/2.0.0"));
		assertEquals("http://example.com/Person/3.0.0",
				upgrader.getMostRecentContentType("http://example.com/Library/1.0.0"));
	}

	@Test
	void thePerLineagePolicyAnswersWithinEachModelsLineage() throws Exception {
		EModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(twoLineages());
		assertEquals(Lineages.PER_LINEAGE, upgrader.getLineagePolicy(), "the default since 2.0");

		assertEquals(ContentTypeStatus.CURRENT, upgrader.classify("http://example.com/Library/2.0.0"));
		assertEquals(ContentTypeStatus.OLDER, upgrader.classify("http://example.com/Library/1.0.0"));
		assertEquals(ContentTypeStatus.CURRENT, upgrader.classify("http://example.com/Person/3.0.0"));
		assertTrue(upgrader.needsUpgrade("http://example.com/Library/1.0.0"));
		assertFalse(upgrader.needsUpgrade("http://example.com/Library/2.0.0"));
		assertFalse(upgrader.needsUpgrade("http://example.com/Person/3.0.0"));
		assertEquals("http://example.com/Library/2.0.0",
				upgrader.getMostRecentContentType("http://example.com/Library/1.0.0"));
		assertEquals("http://example.com/Person/3.0.0",
				upgrader.getMostRecentContentType("http://example.com/Person/3.0.0"));

		// A version newer than its own lineage's newest is newer, though older than the other's.
		assertEquals(ContentTypeStatus.NEWER, upgrader.classify("http://example.com/Library/2.5.0"));
		NewerVersionException newer = assertThrows(NewerVersionException.class,
				() -> upgrader.needsUpgrade("http://example.com/Library/2.5.0"));
		assertEquals("http://example.com/Library/2.0.0", newer.getNewestKnownContentType());

		// "The newest version", of no model in particular, has no one answer.
		assertThrows(IllegalStateException.class, upgrader::getMostRecentContentType);

		// An upgrade from one lineage to another is refused.
		ModelEvolutionException across = assertThrows(ModelEvolutionException.class,
				() -> upgrader.upgradeModel(new java.io.ByteArrayInputStream(new byte[0]),
						"http://example.com/Library/1.0.0", "http://example.com/Person/3.0.0",
						new org.eclipse.emf.common.util.BasicMonitor()));
		assertTrue(across.getMessage().contains("different lineages"), across.getMessage());
	}

	/** Library 1.0.0 and 2.0.0, and Person 3.0.0: two root packages, whose newest versions differ. */
	private EModelEvolution twoLineages() {
		EModelEvolution evolution = factory.createEModelEvolution();
		EPackageEvolution library = packageEvolution(evolution, "Library");
		EPackageEvolution person = packageEvolution(evolution, "Person");
		model(evolution, descriptor(library, "http://example.com/Library/1.0.0"));
		model(evolution, descriptor(library, "http://example.com/Library/2.0.0"));
		model(evolution, descriptor(person, "http://example.com/Person/3.0.0"));
		return evolution;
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
		com.humanfactor.emf.emodel.DynamicResourceDescriptor resource = factory.createDynamicResourceDescriptor();
		resource.setContentType(packages[0].getNsURI());
		eModel.setResourceDescriptor(resource);
		evolution.getModels().add(eModel);
		return eModel;
	}
}
