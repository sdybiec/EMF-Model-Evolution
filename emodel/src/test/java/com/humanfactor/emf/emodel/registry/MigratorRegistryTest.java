package com.humanfactor.emf.emodel.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.ecore.EObject;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.upgrade.copier.AbstractMigrator;

/**
 * Exercises the Phase 2 registries and the migrator base classes independent of
 * any environment: descriptor-to-value resolution, caching, and the
 * {@link AbstractMigrator} lifecycle.
 */
class MigratorRegistryTest {

	private static final String SRC = "http://humanfactor.com/RML/1.4.0";
	private static final String TGT = "http://humanfactor.com/RML/1.5.0";

	@Test
	void globalRegistrySingletonsExist() {
		assertNotNull(IMigrator.Registry.INSTANCE);
		assertNotNull(EModelEvolution.Registry.INSTANCE);
	}

	@Test
	void migratorRegistryResolvesAndCachesDescriptor() {
		IMigratorRegistry registry = new IMigratorRegistry();
		final NoOpEObjectMigrator migrator = new NoOpEObjectMigrator(SRC, TGT);

		registry.put(SRC, new IMigrator.Descriptor() {
			public IMigrator getMigrator() {
				return migrator;
			}

			public String getSourceEModelPackageURI() {
				return SRC;
			}

			public String getTargetEModelPackageURI() {
				return TGT;
			}
		});

		// Stored as a Descriptor until first resolved.
		assertTrue(registry.get(SRC) instanceof IMigrator.Descriptor);

		IMigrator resolved = registry.getMigrator(SRC);
		assertSame(migrator, resolved);
		assertEquals(SRC, resolved.getSourceEModelPackageURI());
		assertEquals(TGT, resolved.getTargetEModelPackageURI());

		// Cached: the entry is now the resolved migrator, and lookup is stable.
		assertTrue(registry.get(SRC) instanceof IMigrator);
		assertSame(resolved, registry.getMigrator(SRC));
	}

	@Test
	void evolutionRegistryResolvesAndCachesDescriptor() {
		EModelEvolutionRegistry registry = new EModelEvolutionRegistry();
		final EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		evolution.setName("RML");

		registry.put(SRC, (EModelEvolution.Descriptor) () -> evolution);

		assertTrue(registry.get(SRC) instanceof EModelEvolution.Descriptor);
		assertSame(evolution, registry.getEModelEvolution(SRC));
		assertTrue(registry.get(SRC) instanceof EModelEvolution);
		assertSame(evolution, registry.getEModelEvolution(SRC));
	}

	@Test
	void noArgEvolutionLookupReturnsNullWhenEmpty() {
		assertNull(new EModelEvolutionRegistry().getEModelEvolution());
	}

	@Test
	void noArgEvolutionLookupReturnsTheSoleLineage() {
		EModelEvolutionRegistry registry = new EModelEvolutionRegistry();
		EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		evolution.setName("RML");

		// One lineage is registered under each of its version nsURIs — the same instance under many keys.
		registry.put(SRC, evolution);
		registry.put(TGT, evolution);

		assertSame(evolution, registry.getEModelEvolution());
	}

	@Test
	void noArgEvolutionLookupTreatsSeparateLoadsOfOneLineageAsOne() {
		EModelEvolutionRegistry registry = new EModelEvolutionRegistry();

		// Standalone registers a distinct Descriptor per version nsURI, so each key can resolve to a
		// separate load (distinct instance) of the SAME lineage. De-dup is by name here (no models set).
		EModelEvolution loadA = EModelFactory.eINSTANCE.createEModelEvolution();
		loadA.setName("RML");
		EModelEvolution loadB = EModelFactory.eINSTANCE.createEModelEvolution();
		loadB.setName("RML");
		registry.put(SRC, (EModelEvolution.Descriptor) () -> loadA);
		registry.put(TGT, (EModelEvolution.Descriptor) () -> loadB);

		// Not ambiguous: both keys are the "RML" lineage, so the first resolved load is returned.
		assertSame(loadA, registry.getEModelEvolution());
	}

	@Test
	void noArgEvolutionLookupThrowsWhenLineagesAmbiguous() {
		EModelEvolutionRegistry registry = new EModelEvolutionRegistry();
		EModelEvolution rml = EModelFactory.eINSTANCE.createEModelEvolution();
		rml.setName("RML");
		EModelEvolution library = EModelFactory.eINSTANCE.createEModelEvolution();
		library.setName("Library");
		registry.put(SRC, rml);
		registry.put(TGT, library);

		assertThrows(IllegalStateException.class, registry::getEModelEvolution);
	}

	@Test
	void registryDelegatesOnMiss() {
		EModelEvolutionRegistry delegate = new EModelEvolutionRegistry();
		EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		delegate.put(SRC, (EModelEvolution.Descriptor) () -> evolution);

		EModelEvolutionRegistry registry = new EModelEvolutionRegistry(delegate);
		assertSame(evolution, registry.getEModelEvolution(SRC));
		assertTrue(registry.containsKey(SRC));
		assertFalse(registry.containsKey("http://nope"));
	}

	@Test
	void noOpMigratorReturnsSource() throws Exception {
		NoOpEObjectMigrator migrator = new NoOpEObjectMigrator(SRC, TGT);
		EObject source = EModelFactory.eINSTANCE.createEModel();
		assertSame(source, migrator.migrate(source, new BasicMonitor()));
	}

	@Test
	void abstractMigratorRunsFullLifecycle() throws Exception {
		RecordingMigrator migrator = new RecordingMigrator(SRC, TGT);
		EObject source = EModelFactory.eINSTANCE.createEModel();

		EObject result = migrator.migrate(source, new BasicMonitor());

		assertSame(source, result); // RecordingMigrator returns the source as the "upgrade"
		assertEquals("prepare,upgrade,finalize,cleanup", migrator.trace.toString());
	}

	/** Minimal concrete {@link AbstractMigrator} that records lifecycle calls. */
	static class RecordingMigrator extends AbstractMigrator<StringBuilder> {
		final StringBuilder trace = new StringBuilder();

		RecordingMigrator(String source, String target) {
			super(source, target);
		}

		private void mark(String phase) {
			if (trace.length() > 0) {
				trace.append(',');
			}
			trace.append(phase);
		}

		@Override
		protected StringBuilder prepare(EObject sourceEObject, org.eclipse.emf.common.util.Monitor monitor) {
			mark("prepare");
			return trace;
		}

		@Override
		protected EObject upgrade(EObject sourceEObject, StringBuilder context,
				org.eclipse.emf.common.util.Monitor monitor) {
			mark("upgrade");
			return sourceEObject;
		}

		@Override
		protected void finalize(EObject sourceEObject, EObject migratedEObject, StringBuilder context,
				org.eclipse.emf.common.util.Monitor monitor) {
			mark("finalize");
		}

		@Override
		protected void cleanup(StringBuilder context) {
			mark("cleanup");
		}
	}
}
