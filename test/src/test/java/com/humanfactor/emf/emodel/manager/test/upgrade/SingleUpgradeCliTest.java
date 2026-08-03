package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.manager.test.GeneratedLibraryFactory;
import com.humanfactor.emf.upgrade.SingleUpgradeCli;

import junit.framework.TestCase;

/**
 * Drives the single-instance entry point end-to-end: {@link SingleUpgradeCli} loads the corpus's
 * {@link LibraryBatchUpgradeConfigurer} by name, upgrades one generated 2.3.0 instance to 2.4.0, writes the
 * output, and prints the per-instance {@link com.humanfactor.emf.upgrade.MigrationMetrics} + validation
 * summary. Asserts the exit code, the report content, and that a corrupt input is reported (not thrown).
 */
public class SingleUpgradeCliTest extends TestCase {

	private static final String CONFIGURER = LibraryBatchUpgradeConfigurer.class.getName();

	private File input;
	private File output;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		File dir = Files.createTempDirectory("cli-single-").toFile();
		input = new File(dir, "library-instance.library");
		output = new File(dir, "library-upgraded.library");

		// Serialize a generated 2.3.0 instance exactly as an application would have written it.
		ResourceSet sourceResourceSet = new LibraryBatchUpgradeConfigurer().getResourceSet();
		EObject library = GeneratedLibraryFactory.generate(new Random(7));
		Resource resource = sourceResourceSet.createResource(
				URI.createFileURI(input.getAbsolutePath()), GeneratedLibraryFactory.currentNsUri());
		resource.getContents().add(library);
		resource.save(null);
	}

	/** The happy path: the instance upgrades to the tip, an output is written, and the report is printed. */
	public void testRunUpgradesSingleInstanceAndReports() throws Exception {
		SingleUpgradeCli.Args args = new SingleUpgradeCli.Args();
		args.configurerClassName = CONFIGURER;
		args.inputFile = input;
		args.outputFile = output;

		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		PrintStream out = new PrintStream(buffer, true, "UTF-8");
		SingleUpgradeCli.Result result = SingleUpgradeCli.run(args, out);

		String report = buffer.toString("UTF-8");
		assertEquals("upgrade succeeded (report: " + report + ")", SingleUpgradeCli.EXIT_OK, result.exitCode);
		assertTrue("an output instance was written", output.isFile() && output.length() > 0);
		assertNotNull("per-instance metrics were captured", result.metrics);
		assertTrue("the report names the upgraded file", report.contains("library-instance.library"));
		assertTrue("the report includes a validation line", report.contains("Validation:"));
	}

	/** A corrupt input is reported (exit code), never thrown. */
	public void testCorruptInputIsReported() throws Exception {
		File corrupt = new File(input.getParentFile(), "corrupt.library");
		Files.write(corrupt.toPath(), "<not-valid-xml".getBytes(StandardCharsets.UTF_8));

		SingleUpgradeCli.Args args = new SingleUpgradeCli.Args();
		args.configurerClassName = CONFIGURER;
		args.inputFile = corrupt;

		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		PrintStream out = new PrintStream(buffer, true, "UTF-8");
		SingleUpgradeCli.Result result = SingleUpgradeCli.run(args, out);

		assertEquals("a corrupt input yields a non-OK exit code", SingleUpgradeCli.EXIT_USAGE, result.exitCode);
	}
}
