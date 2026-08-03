package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.nio.file.Files;
import java.util.Random;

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
 * Exercises the {@link BatchUpgrader.Options} added for recoverable/auditable runs: atomic writes (no leftover
 * temp files, complete output), dry-run (nothing written), backup (originals preserved), resume (skip
 * already-upgraded), and the machine-readable run manifest.
 */
public class BatchUpgradeOptionsTest extends TestCase {

	private File inputDir;
	private LibraryBatchUpgradeConfigurer configurer;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		inputDir = Files.createTempDirectory("batch-opts-in-").toFile();
		configurer = new LibraryBatchUpgradeConfigurer();
		ResourceSet rs = configurer.getResourceSet();
		for (int seed = 0; seed < 3; seed++) {
			EObject library = GeneratedLibraryFactory.generate(new Random(500 + seed));
			File file = new File(inputDir, "lib-" + seed + ".library");
			Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
					GeneratedLibraryFactory.currentNsUri());
			resource.getContents().add(library);
			resource.save(null);
			resource.unload();
			rs.getResources().remove(resource);
		}
	}

	private BatchUpgrader upgrader() {
		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		return new BatchUpgrader(converter, configurer.getTargetContentType());
	}

	public void testAtomicWriteLeavesNoTempFilesAndWritesManifest() throws Exception {
		File out = Files.createTempDirectory("batch-opts-out-").toFile();
		BatchUpgradeReport report = upgrader().upgrade(inputDir, out, "library");
		assertEquals("all three upgraded", 3, report.successCount());
		// Every output present; no leftover .tmp files.
		for (int seed = 0; seed < 3; seed++) {
			assertTrue(new File(out, "lib-" + seed + ".library").length() > 0);
		}
		for (File f : out.listFiles()) {
			assertFalse("no leftover temp file: " + f.getName(), f.getName().endsWith(".tmp"));
		}
		File manifest = new File(out, "upgrade-manifest.tsv");
		assertTrue("a run manifest was written", manifest.isFile());
		String text = new String(Files.readAllBytes(manifest.toPath()));
		assertTrue("manifest records the upgrades", text.contains("UPGRADED\tlib-0.library"));
	}

	public void testDryRunWritesNothing() throws Exception {
		File out = Files.createTempDirectory("batch-opts-dry-").toFile();
		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.dryRun = true;
		BatchUpgradeReport report = upgrader().upgrade(inputDir, out, "library", opts);
		assertEquals("the run still reports what would upgrade", 3, report.successCount());
		assertEquals("but nothing was written", 0, out.listFiles().length);
	}

	public void testBackupPreservesOriginals() throws Exception {
		File out = Files.createTempDirectory("batch-opts-bkout-").toFile();
		File backup = Files.createTempDirectory("batch-opts-bak-").toFile();
		long originalLen = new File(inputDir, "lib-0.library").length();
		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.backupDir = backup;
		upgrader().upgrade(inputDir, out, "library", opts);
		File backedUp = new File(backup, "lib-0.library");
		assertTrue("original backed up", backedUp.isFile());
		assertEquals("backup is the untouched original", originalLen, backedUp.length());
	}

	public void testResumeSkipsAlreadyUpgraded() throws Exception {
		File out = Files.createTempDirectory("batch-opts-res-").toFile();
		// Pre-seed one output as if a previous run had produced it.
		Files.write(new File(out, "lib-0.library").toPath(), "already".getBytes());
		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.resume = true;
		BatchUpgradeReport report = upgrader().upgrade(inputDir, out, "library", opts);
		assertEquals("the already-present file was skipped", 1, report.getSkipped().size());
		assertEquals("lib-0.library", report.getSkipped().get(0));
		assertEquals("the other two upgraded", 2, report.successCount());
	}
}
