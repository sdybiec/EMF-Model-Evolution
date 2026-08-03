package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.upgrade.BatchFailure;
import com.humanfactor.emf.upgrade.BatchUpgradeReport;
import com.humanfactor.emf.upgrade.BatchUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.upgrade.ValidationPolicy;

import junit.framework.TestCase;

/**
 * Exercises PR-7: a batch with mixed good/bad instances yields a <b>structured</b> failure report, failed
 * inputs land in a <b>dead-letter</b> directory with their diagnosis, and <b>abort-on-failure</b> stops the run.
 */
public class BatchUpgradeFailureTest extends TestCase {

	private LibraryBatchUpgradeConfigurer configurer;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		configurer = new LibraryBatchUpgradeConfigurer();
	}

	private BatchUpgrader upgrader() {
		UpgradingURIConverter converter = configurer.createConverter(ValidationPolicy.WARN);
		return new BatchUpgrader(converter, configurer.getTargetContentType());
	}

	private void writeGoodInstance(File dir, String name, int seed) throws Exception {
		ResourceSet rs = configurer.getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(seed));
		File file = new File(dir, name);
		Resource resource = rs.createResource(URI.createFileURI(file.getAbsolutePath()),
				GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);
		resource.unload();
		rs.getResources().remove(resource);
	}

	public void testMixedBatchYieldsStructuredFailures() throws Exception {
		File in = Files.createTempDirectory("fail-in-").toFile();
		File out = Files.createTempDirectory("fail-out-").toFile();
		writeGoodInstance(in, "good.library", 11);
		Files.write(new File(in, "corrupt.library").toPath(), "<not-valid-xml".getBytes(StandardCharsets.UTF_8));

		BatchUpgradeReport report = upgrader().upgrade(in, out, "library");
		assertEquals("the good one upgraded", 1, report.successCount());
		assertEquals("the corrupt one failed", 1, report.getFailures().size());
		BatchFailure failure = report.getFailures().get(0);
		assertEquals("corrupt.library", failure.getFile());
		assertEquals("a corrupt/unreadable input is classified as LOAD", BatchFailure.Category.LOAD,
				failure.getCategory());
		assertNotNull("the failure carries a message", failure.getMessage());
	}

	public void testDeadLetterSinkCapturesFailedInputAndDiagnosis() throws Exception {
		File in = Files.createTempDirectory("dl-in-").toFile();
		File out = Files.createTempDirectory("dl-out-").toFile();
		File deadLetter = Files.createTempDirectory("dl-dead-").toFile();
		Files.write(new File(in, "corrupt.library").toPath(), "<not-valid-xml".getBytes(StandardCharsets.UTF_8));

		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.deadLetterDir = deadLetter;
		upgrader().upgrade(in, out, "library", opts);

		assertTrue("the failed input was copied to the dead-letter dir",
				new File(deadLetter, "corrupt.library").isFile());
		File sidecar = new File(deadLetter, "corrupt.library.error.txt");
		assertTrue("a diagnosis sidecar was written", sidecar.isFile());
		String detail = new String(Files.readAllBytes(sidecar.toPath()), StandardCharsets.UTF_8);
		assertTrue("the sidecar names the category", detail.contains("category:  LOAD"));
	}

	public void testAbortOnFailureStopsTheRun() throws Exception {
		File in = Files.createTempDirectory("abort-in-").toFile();
		File out = Files.createTempDirectory("abort-out-").toFile();
		// 'aaa-corrupt' sorts before 'zzz-good', so the run hits the failure first.
		Files.write(new File(in, "aaa-corrupt.library").toPath(), "<not-valid-xml".getBytes(StandardCharsets.UTF_8));
		writeGoodInstance(in, "zzz-good.library", 13);

		BatchUpgrader.Options opts = new BatchUpgrader.Options();
		opts.abortOnFailure = true;
		BatchUpgradeReport report = upgrader().upgrade(in, out, "library", opts);

		assertEquals("only the first (failing) file was processed", 1, report.total());
		assertEquals(1, report.getFailures().size());
		assertFalse("the later good file was not processed", new File(out, "zzz-good.library").exists());
	}
}
