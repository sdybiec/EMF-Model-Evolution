package com.humanfactor.emf.emodel.util;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.eclipse.emf.common.util.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The Phase 4 §9.4 fail-hard policy: as the read path becomes the default source, a {@code .evolution}
 * that <b>declares</b> a migrator class which cannot be resolved on the classpath must fail loudly
 * rather than silently drop the upgrade step (which would leave an instance partially migrated).
 * Lenient log-and-continue stays available for diagnostics.
 */
class ResourceEvolutionSourceMigratorPolicyTest {

	private static final String MISSING = "com.acme.DoesNotExistMigrator";

	@Test
	void wiringFailsHardWhenADeclaredMigratorClassCannotBeResolved() {
		EModelEvolution evolution = evolutionDeclaringMigrator(MISSING);
		MigratorWiringException thrown = assertThrows(MigratorWiringException.class,
				() -> ResourceEvolutionSource.wireMigratorsByClassName(evolution, cl()));
		assertEquals(1, thrown.getUnresolvable().size(), "the one unresolvable migrator is reported");
		assertTrue(thrown.getMessage().contains(MISSING), "the message names the unresolvable class");
	}

	@Test
	void lenientModeLogsAndContinuesForAnUnresolvableMigrator() {
		EModelEvolution evolution = evolutionDeclaringMigrator(MISSING);
		assertDoesNotThrow(() -> ResourceEvolutionSource.wireMigratorsByClassName(evolution, cl(), false));
	}

	@Test
	void loadFailsHardEndToEndWhenTheSnapshotDeclaresAMissingMigrator(@TempDir Path dir) throws Exception {
		String uri = URI.createFileURI(dir.resolve("foo.evolution").toString()).toString();
		EModelEvolutionUtil.saveEModelEvolution(evolutionDeclaringMigrator(MISSING), uri);
		// The default read path (load -> wireMigratorsByClassName) fails hard on the missing migrator.
		assertThrows(MigratorWiringException.class, () -> ResourceEvolutionSource.load(uri, cl()));
	}

	/** An evolution 1.0.0 -> 2.0.0 whose one migrator declares {@code migratorClassName}. */
	private static EModelEvolution evolutionDeclaringMigrator(String migratorClassName) {
		EModelEvolution evolution = EModelFactory.eINSTANCE.createEModelEvolution();
		EPackageEvolution packageEvolution = EModelFactory.eINSTANCE.createEPackageEvolution();
		evolution.getPackageEvolutions().add(packageEvolution);

		EModel source = model(packageEvolution, "1.0.0", "http://acme.com/foo/1.0.0");
		EModel target = model(packageEvolution, "2.0.0", "http://acme.com/foo/2.0.0");

		Migrator migrator = EModelFactory.eINSTANCE.createMigrator();
		migrator.setMigratorClassName(migratorClassName);
		migrator.setSourceEModelPackageURI("http://acme.com/foo/1.0.0");
		migrator.setTargetEModelPackageURI("http://acme.com/foo/2.0.0");
		migrator.setNextEModel(target);
		source.setMigrator(migrator);

		evolution.getModels().add(source);
		evolution.getModels().add(target);
		return evolution;
	}

	private static EModel model(EPackageEvolution packageEvolution, String version, String nsURI) {
		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		descriptor.setVersionId(version(version));
		descriptor.setNsURI(nsURI);
		packageEvolution.getGeneratedEPackageDescriptors().add(descriptor);

		EModel model = EModelFactory.eINSTANCE.createEModel();
		model.setVersionId(version(version));
		model.getDependentEPackages().add(descriptor);
		return model;
	}

	private static ClassLoader cl() {
		return ResourceEvolutionSourceMigratorPolicyTest.class.getClassLoader();
	}

	private static VersionIdentifier version(String v) {
		try {
			return new VersionIdentifier(v);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}
}
