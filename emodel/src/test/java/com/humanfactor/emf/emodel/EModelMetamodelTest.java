package com.humanfactor.emf.emodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Exercises package/factory initialization and the Phase 1 lookup operations.
 */
class EModelMetamodelTest {

	private final EModelFactory factory = EModelFactory.eINSTANCE;

	@Test
	void packageInitializesAndRegisters() {
		assertNotNull(EModelPackage.eINSTANCE);
		assertEquals(EModelPackage.eNS_URI, EModelPackage.eINSTANCE.getNsURI());
		assertSame(EModelPackage.eINSTANCE, EPackage.Registry.INSTANCE.getEPackage(EModelPackage.eNS_URI));
		assertEquals("EModelEvolution", EModelPackage.Literals.EMODEL_EVOLUTION.getName());
		assertEquals(EModelPackage.EMODEL_EVOLUTION_FEATURE_COUNT,
				EModelPackage.Literals.EMODEL_EVOLUTION.getFeatureCount());
		assertTrue(EModelPackage.Literals.VERSIONED_EPACKAGE_DESCRIPTOR.isAbstract());
		assertTrue(EModelPackage.Literals.DYNAMIC_EPACKAGE_DESCRIPTOR.getEAllSuperTypes()
				.contains(EModelPackage.Literals.VERSIONED_EPACKAGE_DESCRIPTOR));
	}

	@Test
	void factoryCreatesConcreteClasses() {
		assertNotNull(factory.createEModelEvolution());
		assertNotNull(factory.createEModel());
		assertNotNull(factory.createEPackageEvolution());
		assertNotNull(factory.createDynamicEPackageDescriptor());
		assertNotNull(factory.createGeneratedEPackageDescriptor());
		assertNotNull(factory.createMigrator());
		assertNotNull(factory.createNamespaceURIFormatter());
	}

	@Test
	void mostRecentEModelVersionPicksGreatestVersion() throws Exception {
		Fixture f = new Fixture();
		assertSame(f.model150, f.evolution.getMostRecentEModelVersion());
	}

	@Test
	void findEModelByVersionId() throws Exception {
		Fixture f = new Fixture();
		assertSame(f.model100, f.evolution.findEModel(new VersionIdentifier("1.0.0")));
		assertSame(f.model140, f.evolution.findEModel(new VersionIdentifier("1.4.0")));
		assertSame(f.model150, f.evolution.findEModel(new VersionIdentifier("1.5.0")));
		assertNull(f.evolution.findEModel(new VersionIdentifier("9.9.9")));
	}

	@Test
	void findEModelByContentType() throws Exception {
		Fixture f = new Fixture();
		assertSame(f.model140, f.evolution.findEModel("http://humanfactor.com/RML/1.4.0"));
		assertSame(f.model150, f.evolution.findEModel("http://humanfactor.com/RML/1.5.0"));
		assertNull(f.evolution.findEModel("http://humanfactor.com/RML/8.0.0"));
	}

	@Test
	void findEPackageDescriptorSelectsDynamicVsGenerated() throws Exception {
		Fixture f = new Fixture();
		VersionIdentifier v150 = new VersionIdentifier("1.5.0");

		VersionedEPackageDescriptor dyn = f.evolution.findEPackageDescriptor("RML", v150,
				EPackageDescriptorType.DYNAMIC);
		assertNotNull(dyn);
		assertTrue(dyn instanceof DynamicEPackageDescriptor);

		VersionedEPackageDescriptor gen = f.evolution.findEPackageDescriptor("RML", v150,
				EPackageDescriptorType.GENERATED);
		assertNotNull(gen);
		assertTrue(gen instanceof GeneratedEPackageDescriptor);

		// v1.4.0 has only a dynamic descriptor
		assertNotNull(f.evolution.findEPackageDescriptor("RML", new VersionIdentifier("1.4.0"),
				EPackageDescriptorType.DYNAMIC));
		assertNull(f.evolution.findEPackageDescriptor("RML", new VersionIdentifier("1.4.0"),
				EPackageDescriptorType.GENERATED));

		assertNull(f.evolution.findEPackageDescriptor("NOSUCH", v150, EPackageDescriptorType.DYNAMIC));
	}

	@Test
	void migratorChainAndBidirectionalOpposites() throws Exception {
		Fixture f = new Fixture();
		// migrator containment sets the source-model opposite
		assertSame(f.model100, f.model100.getMigrator().getSourceEModel());
		assertSame(f.model140, f.model100.getMigrator().getNextEModel());
		assertSame(f.model150, f.model140.getMigrator().getNextEModel());
		// most-recent model has no migrator (end of chain)
		assertNull(f.model150.getMigrator());

		// resourceDescriptor <-> eModel opposite
		assertSame(f.model140, f.model140.getResourceDescriptor().getEModel());
		// dependentEPackages <-> eModel opposite
		VersionedEPackageDescriptor dep = f.model140.getDependentEPackages().get(0);
		assertTrue(dep.getEModel().contains(f.model140));
	}

	@Test
	void namespaceURIFormatterComposesVersionStampedURI() throws Exception {
		NamespaceURIFormatter formatter = factory.createNamespaceURIFormatter();
		URI uri = formatter.formatURI("http://humanfactor.com", new VersionIdentifier("1.4.0"), "RML");
		assertEquals("http://humanfactor.com/RML/1.4.0", uri.toString());
	}

	/**
	 * Builds a three-version evolution: 1.0.0 -> 1.4.0 -> 1.5.0, with dynamic
	 * descriptors for every version and a generated descriptor for the most recent.
	 */
	static class Fixture {
		final EModelFactory factory = EModelFactory.eINSTANCE;
		final EModelEvolution evolution;
		final EPackageEvolution packageEvolution;
		final EModel model100;
		final EModel model140;
		final EModel model150;

		Fixture() throws VersionedEPackageException {
			evolution = factory.createEModelEvolution();
			evolution.setName("RML");

			packageEvolution = factory.createEPackageEvolution();
			packageEvolution.setPackageId("RML");
			packageEvolution.setNsURIFormatter(factory.createNamespaceURIFormatter());
			evolution.getPackageEvolutions().add(packageEvolution);

			model100 = newVersion("1.0.0", false);
			model140 = newVersion("1.4.0", false);
			model150 = newVersion("1.5.0", true);

			// Wire the linear migrator chain.
			link(model100, model140);
			link(model140, model150);
		}

		private EModel newVersion(String version, boolean generated) throws VersionedEPackageException {
			VersionIdentifier v = versionOf(version);
			String contentType = "http://humanfactor.com/RML/" + version;

			EModel model = factory.createEModel();
			model.setVersionId(v);

			DynamicResourceDescriptor rd = factory.createDynamicResourceDescriptor();
			rd.setContentType(contentType);
			rd.setType(ResourceType.XMI);
			evolution.getResourceDescriptors().add(rd);
			model.setResourceDescriptor(rd);

			DynamicEPackageDescriptor dyn = factory.createDynamicEPackageDescriptor();
			dyn.setVersionId(v);
			dyn.setNsURI(contentType);
			packageEvolution.getDynamicEPackageDescriptors().add(dyn);
			model.getDependentEPackages().add(dyn);

			if (generated) {
				GeneratedEPackageDescriptor gen = factory.createGeneratedEPackageDescriptor();
				gen.setVersionId(v);
				gen.setNsURI(contentType);
				packageEvolution.getGeneratedEPackageDescriptors().add(gen);
			}

			evolution.getModels().add(model);
			return model;
		}

		private void link(EModel source, EModel next) {
			Migrator migrator = factory.createMigrator();
			migrator.setNextEModel(next);
			source.setMigrator(migrator);
		}

		private static VersionIdentifier versionOf(String s) {
			try {
				return new VersionIdentifier(s);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}
	}
}
