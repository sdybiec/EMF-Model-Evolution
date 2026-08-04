package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.upgrade.BackupManifest;
import com.humanfactor.emf.upgrade.BatchUpgrader;
import com.humanfactor.emf.upgrade.RestoreCli;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * Proves PR-2: a verified backup taken during an in-place upgrade can be restored to the <b>exact</b>
 * pre-upgrade bytes with a single command, and the restore verifies against the recorded hash.
 */
public class BackupRestoreTest extends TestCase {

	private LibraryBatchUpgradeConfigurer configurer;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		configurer = new LibraryBatchUpgradeConfigurer();
	}

	public void testBackupIsVerifiedAndRestoresExactOriginalBytes() throws Exception {
		File dir = Files.createTempDirectory("br-in-").toFile();     // upgraded IN PLACE
		File backup = Files.createTempDirectory("br-bak-").toFile();

		// Write a 2.3.0 instance and remember its exact original bytes.
		ResourceSet rs = configurer.getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(21));
		File file = new File(dir, "lib.library");
		Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
				GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);
		byte[] originalBytes = Files.readAllBytes(file.toPath());

		// Upgrade in place (output == input) with a verified backup.
		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.backupDir = backup;
		new BatchUpgrader(converter, configurer.getTargetContentType()).upgrade(dir, dir, "library", opts);

		// The in-place file was overwritten with the upgraded (2.4.0) content...
		assertFalse("the upgrade overwrote the original in place",
				Arrays.equals(originalBytes, Files.readAllBytes(file.toPath())));
		// ...and a verified backup + manifest were produced.
		assertTrue("the original was backed up", new File(backup, "lib.library").isFile());
		String recordedHash = BackupManifest.read(backup.toPath()).get("lib.library");
		assertNotNull("the backup manifest records the original's hash", recordedHash);
		assertEquals("the recorded hash is the original's SHA-256",
				BackupManifest.sha256(new File(backup, "lib.library").toPath()), recordedHash);

		// Restore the originals over the upgraded files, verifying against the manifest.
		RestoreCli.Args args = new RestoreCli.Args();
		args.backupDir = backup;
		args.outputDir = dir;
		RestoreCli.Result result = RestoreCli.run(args, new java.io.PrintStream(new java.io.ByteArrayOutputStream()));
		assertEquals("restore succeeded", RestoreCli.EXIT_OK, result.exitCode);
		assertEquals("one file restored and verified", 1, result.restored);

		// The restored file is byte-for-byte the original.
		assertTrue("restore reproduced the exact pre-upgrade bytes",
				Arrays.equals(originalBytes, Files.readAllBytes(file.toPath())));
	}

	public void testRestoreDetectsATamperedBackup() throws Exception {
		File dir = Files.createTempDirectory("br2-in-").toFile();
		File backup = Files.createTempDirectory("br2-bak-").toFile();
		File restoreTarget = Files.createTempDirectory("br2-out-").toFile();

		ResourceSet rs = configurer.getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(22));
		File file = new File(dir, "lib.library");
		Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
				GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);

		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.backupDir = backup;
		new BatchUpgrader(converter, configurer.getTargetContentType()).upgrade(dir, dir, "library", opts);

		// Corrupt the backup after the fact: the manifest hash no longer matches.
		Files.write(new File(backup, "lib.library").toPath(), "tampered".getBytes());

		RestoreCli.Args args = new RestoreCli.Args();
		args.backupDir = backup;
		args.outputDir = restoreTarget;
		RestoreCli.Result result = RestoreCli.run(args, new java.io.PrintStream(new java.io.ByteArrayOutputStream()));
		assertEquals("a tampered backup is a restore failure", RestoreCli.EXIT_FAILURES, result.exitCode);
		assertEquals(0, result.restored);
	}
}
