package com.humanfactor.emf.emodel.manager.test;

import java.util.List;

import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.DynamicResourceDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;
import com.humanfactor.emf.upgrade.VersionIdentifier;

import junit.framework.TestCase;

/**
 * The auto-detect (generated-preferred, dynamic-fallback) descriptor type and the fully
 * scan-derived {@code buildEModels} it enables for a single-package model.
 */
public class ScanDerivedEvolutionTest extends TestCase {

	private static final String NS = "http://www.humanfactor.com/Library/";
	private static final String MIGRATOR_PACKAGE = "com.humanfactor.emf.emodel.manager.test.migrator";

	/** createEModelAutoDetect prefers a generated descriptor and falls back to a dynamic one. */
	public void testAutoDetectPrefersGeneratedFallsBackToDynamic() throws Exception {
		EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		EPackageEvolution packageEvolution = EModelFactory.eINSTANCE.createEPackageEvolution();
		packageEvolution.setPackageId("Widget");
		evolution.getPackageEvolutions().add(packageEvolution);

		GeneratedEPackageDescriptor generated = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		generated.setVersionId(new VersionIdentifier("2.0.0"));
		generated.setNsURI("urn:Widget/2.0.0");
		packageEvolution.getGeneratedEPackageDescriptors().add(generated);

		DynamicEPackageDescriptor dynamic = EModelFactory.eINSTANCE.createDynamicEPackageDescriptor();
		dynamic.setVersionId(new VersionIdentifier("1.0.0"));
		dynamic.setNsURI("urn:Widget/1.0.0");
		packageEvolution.getDynamicEPackageDescriptors().add(dynamic);

		TinyBuilder builder = new TinyBuilder();
		builder.useEvolution(evolution);

		EModel v2 = builder.createEModelAutoDetect("Widget", new VersionIdentifier("2.0.0"), null);
		assertNotNull(v2);
		assertTrue("a generated descriptor -> generated resource descriptor",
				v2.getResourceDescriptor() instanceof GeneratedResourceDescriptor);

		EModel v1 = builder.createEModelAutoDetect("Widget", new VersionIdentifier("1.0.0"), null);
		assertNotNull(v1);
		assertTrue("only a dynamic descriptor -> dynamic resource descriptor (the fallback)",
				v1.getResourceDescriptor() instanceof DynamicResourceDescriptor);

		assertNull("a version with no descriptor is skipped",
				builder.createEModelAutoDetect("Widget", new VersionIdentifier("9.9.9"), null));
	}

	/**
	 * A single-package builder whose {@code buildEModels} is the one-line {@code buildEModelsFromScan}
	 * reconstructs the whole Library lineage: every version becomes an EModel (type auto-detected),
	 * and the scanned migrators link the chain — no hand-listed versions or migrators.
	 */
	public void testFullyScanDerivedLibraryChain() throws Exception {
		ResourceSet resourceSet = new ResourceSetImpl();
		EModelRegistrySetup.initialize(resourceSet);

		EModelEvolution evolution = new EModelEvolutionBuilderFactory(new LibraryScanDerivedBuilder())
				.createEModelEvolution();

		List<EModel> models = evolution.getModels();
		assertTrue("all Library versions became EModels from the scan (found " + models.size() + ")",
				models.size() >= 9);

		// The terminal 2.4.0 has a generated package (library240), so it auto-detects as generated.
		EModel terminal = evolution.findEModel(NS + "2.4.0");
		assertNotNull("terminal 2.4.0 present", terminal);
		assertTrue("2.4.0 auto-detected as generated",
				terminal.getResourceDescriptor() instanceof GeneratedResourceDescriptor);

		// The 2.3.0 -> 2.4.0 migrator was discovered by scanning and linked to its target EModel.
		IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(NS + "2.3.0");
		assertNotNull("2.3.0 migrator discovered by the scan", migrator);
		assertNotNull("its chain link is wired", migrator.getNextEModel());
		assertEquals(new VersionIdentifier("2.4.0"), migrator.getNextEModel().getVersionId());
	}

	/** The corpus builder, but single-package (Library only) and fully scan-derived. */
	static class LibraryScanDerivedBuilder extends ScanningLibraryEvolutionBuilder {
		@Override
		protected String[] getPackageIds() {
			return new String[] { "Library" };
		}

		@Override
		public void buildEModels() throws VersionedEPackageException {
			buildEModelsFromScan("Library", MIGRATOR_PACKAGE);
		}
	}

	/** A bare builder exposing {@code eModelEvolution} so createEModelAutoDetect can be unit-tested. */
	static class TinyBuilder extends BaseEvolutionBuilder {
		void useEvolution(EModelEvolution evolution) {
			this.eModelEvolution = evolution;
		}

		@Override
		public String getNSURIRegExPattern() {
			return ".*";
		}

		@Override
		protected String[] getPackageIds() {
			return new String[] {};
		}

		@Override
		protected String getFileExtension(VersionedEPackageDescriptor descriptor) {
			return "x";
		}

		@Override
		public EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {
			return null;
		}

		@Override
		public void buildEModels() {
		}
	}
}
