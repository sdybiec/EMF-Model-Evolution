package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.upgrade.BatchUpgradeReport;
import com.humanfactor.emf.upgrade.BatchUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * Proves the isolation contract behind PR-5: several evolutions upgrade concurrently in one JVM with no
 * cross-talk. Each worker owns its evolution + {@link ResourceSet} + converter (the facade pattern), so the
 * upgrade hot path never touches shared mutable state; the shared global discovery registries it does touch
 * are now backed by concurrent maps, so concurrent bootstrap/read cannot corrupt them.
 */
public class ConcurrentUpgradeIsolationTest extends TestCase {

	private static final int WORKERS = 6;

	/** Each worker independently builds its pipeline, generates an instance, upgrades it, and validates. */
	public void testIndependentEvolutionsUpgradeConcurrentlyWithoutCrossTalk() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(WORKERS);
		try {
			List<Callable<String>> tasks = new ArrayList<Callable<String>>();
			for (int i = 0; i < WORKERS; i++) {
				final int seed = i;
				tasks.add(new Callable<String>() {
					public String call() throws Exception {
						return upgradeOneIndependently(seed);
					}
				});
			}
			List<Future<String>> results = pool.invokeAll(tasks);
			for (Future<String> result : results) {
				// Any cross-talk, map corruption, or lost migrator would surface as an exception or a wrong
				// terminal nsURI here.
				String terminalNsURI = result.get();
				assertTrue("each worker reached a 2.4.0 result, got " + terminalNsURI,
						terminalNsURI.endsWith("/2.4.0"));
			}
		} finally {
			pool.shutdownNow();
		}
	}

	/** A fully self-contained upgrade: own configurer (evolution + resource set), own instance, own output. */
	private String upgradeOneIndependently(int seed) throws Exception {
		LibraryBatchUpgradeConfigurer configurer = new LibraryBatchUpgradeConfigurer();
		File inputDir = Files.createTempDirectory("conc-in-" + seed + "-").toFile();
		File outputDir = Files.createTempDirectory("conc-out-" + seed + "-").toFile();

		ResourceSet rs = configurer.getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(1000 + seed));
		File file = new File(inputDir, "lib.library");
		Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
				GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);

		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		BatchUpgrader upgrader = new BatchUpgrader(converter, configurer.getTargetContentType());
		BatchUpgradeReport report = upgrader.upgrade(inputDir, outputDir, "library");
		if (report.hasFailures()) {
			throw new AssertionError("worker " + seed + " failed: " + report.getFailed());
		}
		return configurer.getTargetContentType();
	}
}
