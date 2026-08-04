package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.nio.file.Files;
import java.util.Random;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader;
import com.humanfactor.emf.upgrade.BatchUpgradeReport;
import com.humanfactor.emf.upgrade.BatchUpgrader;
import com.humanfactor.emf.upgrade.MigrationCancelledException;
import com.humanfactor.emf.upgrade.ResourceBudget;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * Proves PR-6 (cut A — safety & predictability): the full-DOM engine is safe and predictable at scale even
 * though it is not out-of-core. A pre-flight size guard refuses (or warns about) an oversized instance
 * <b>before</b> the load, and a cancelled monitor stops a run promptly — both at the batch level and at the
 * per-step engine checkpoint.
 */
public class LargeModelGuardTest extends TestCase {

	private LibraryBatchUpgradeConfigurer configurer;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		configurer = new LibraryBatchUpgradeConfigurer();
	}

	private File writeInstance(File dir, int seed) throws Exception {
		ResourceSet rs = configurer.getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(seed));
		File file = new File(dir, "lib-" + seed + ".library");
		Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
				GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);
		return file;
	}

	private BatchUpgrader upgrader() {
		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		return new BatchUpgrader(converter, configurer.getTargetContentType());
	}

	public void testOversizeInstanceIsRefusedBeforeLoad() throws Exception {
		File in = Files.createTempDirectory("lg-in-").toFile();
		File out = Files.createTempDirectory("lg-out-").toFile();
		File file = writeInstance(in, 1);

		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.budget = ResourceBudget.of(ResourceBudget.Policy.REFUSE, 1); // 1-byte cap: everything is "oversized"
		BatchUpgradeReport report = upgrader().upgrade(in, out, "library", opts);

		assertEquals("the oversized instance was refused, not upgraded", 0, report.successCount());
		assertEquals("it is recorded as a failure so the exit code reflects it", 1, report.failureCount());
		assertFalse("nothing was written for the refused instance", new File(out, file.getName()).exists());
	}

	public void testOversizeWarnPolicyStillUpgrades() throws Exception {
		File in = Files.createTempDirectory("lgw-in-").toFile();
		File out = Files.createTempDirectory("lgw-out-").toFile();
		File file = writeInstance(in, 2);

		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.budget = ResourceBudget.of(ResourceBudget.Policy.WARN, 1); // over the cap, but WARN proceeds
		BatchUpgradeReport report = upgrader().upgrade(in, out, "library", opts);

		assertEquals("WARN proceeds past the cap", 1, report.successCount());
		assertEquals(0, report.failureCount());
		assertTrue("the instance was upgraded", new File(out, file.getName()).isFile());
	}

	public void testCancelledMonitorStopsTheBatchBeforeAnyFile() throws Exception {
		File in = Files.createTempDirectory("lgc-in-").toFile();
		File out = Files.createTempDirectory("lgc-out-").toFile();
		writeInstance(in, 3);
		writeInstance(in, 4);
		writeInstance(in, 5);

		BasicMonitor cancelled = new BasicMonitor();
		cancelled.setCanceled(true);
		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.monitor = cancelled;
		BatchUpgradeReport report = upgrader().upgrade(in, out, "library", opts);

		assertEquals("an already-cancelled run processes no files", 0, report.total());
		assertEquals("nothing was written", 0, out.list().length - countNonInstances(out));
	}

	public void testEngineHonoursCancellationAtItsCheckpoint() throws Exception {
		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		EModelEvolutionModelUpgrader engine = (EModelEvolutionModelUpgrader) converter.getModelUpgrader();

		EObject source = GeneratedLibraryFactory.generate(new Random(6));
		EModel sourceEModel = engine.findEModelForInstance(source);
		EModel targetEModel = engine.getMostRecentEModel();

		BasicMonitor cancelled = new BasicMonitor();
		cancelled.setCanceled(true);
		try {
			engine.upgrade(source, sourceEModel, targetEModel, cancelled);
			fail("a cancelled monitor should stop the chain at its first checkpoint");
		} catch (MigrationCancelledException expected) {
			// the per-step checkpoint threw before running the migration
		}
	}

	/** The run manifest / audit files a batch writes are not instances; discount them when asserting emptiness. */
	private static int countNonInstances(File dir) {
		int count = 0;
		String[] names = dir.list();
		if (names != null) {
			for (String name : names) {
				if (!name.endsWith(".library")) {
					count++;
				}
			}
		}
		return count;
	}
}
