package com.humanfactor.emf.emodel.manager.test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.humanfactor.emf.emodel.registry.ClasspathMigratorScanner;
import com.humanfactor.emf.emodel.registry.IMigrator;

import junit.framework.TestCase;

/**
 * The classpath scan discovers every corpus migrator by its mere presence in the migrator package —
 * the mechanism that lets {@code ScanningLibraryEvolutionBuilder} drop its hand-written migrator
 * list. Each discovered migrator self-reports its source/target nsURIs.
 */
public class MigratorScannerTest extends TestCase {

	private static final String PACKAGE = "com.humanfactor.emf.emodel.manager.test.migrator";

	public void testScanFindsAllNineLibraryMigrators() {
		List<IMigrator> migrators = ClasspathMigratorScanner.scan(PACKAGE);
		assertEquals("all nine corpus migrators discovered by scanning the package", 9, migrators.size());

		// Every migrator self-describes a Library step; sources are the nine non-terminal versions.
		Set<String> sources = new HashSet<String>();
		for (IMigrator migrator : migrators) {
			assertNotNull(migrator.getSourceEModelPackageURI());
			assertNotNull(migrator.getTargetEModelPackageURI());
			assertTrue(migrator.getSourceEModelPackageURI().startsWith("http://www.humanfactor.com/Library/"));
			sources.add(migrator.getSourceEModelPackageURI());
		}
		assertEquals("nine distinct source versions", 9, sources.size());
		assertTrue("the terminal step 2.3.0 -> 2.4.0 is discovered (the one plugin.xml had drifted from)",
				sources.contains("http://www.humanfactor.com/Library/2.3.0"));
	}

	public void testRegisterIntoPopulatesTheRegistryBySourceUri() {
		IMigrator.Registry registry = com.humanfactor.emf.emodel.registry.IMigratorRegistry.INSTANCE;
		int count = ClasspathMigratorScanner.registerInto(registry, PACKAGE,
				Thread.currentThread().getContextClassLoader());
		assertEquals(9, count);
		IMigrator terminal = registry.getMigrator("http://www.humanfactor.com/Library/2.3.0");
		assertNotNull("the 2.3.0 migrator is looked up by its source nsURI (the runtime key)", terminal);
		assertEquals("http://www.humanfactor.com/Library/2.4.0", terminal.getTargetEModelPackageURI());
	}
}
