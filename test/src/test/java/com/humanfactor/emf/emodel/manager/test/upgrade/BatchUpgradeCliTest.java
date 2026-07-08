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
import com.humanfactor.emf.upgrade.BatchUpgradeCli;

import junit.framework.TestCase;

/**
 * Drives the thin batch-upgrade entry point end-to-end: {@link BatchUpgradeCli} loads the corpus's
 * {@link LibraryBatchUpgradeConfigurer} by name, builds the fully-wired pipeline, and upgrades a
 * directory of generated 2.3.0 instances (plus a deliberately-corrupt file) to 2.4.0. It asserts
 * the entry point wires the app's evolution to {@code BatchUpgrader} correctly, isolates the corrupt
 * file, and returns the right exit code — the same guarantees {@code main} gives a shell caller,
 * without spawning a process.
 */
public class BatchUpgradeCliTest extends TestCase {

	private static final String CONFIGURER = LibraryBatchUpgradeConfigurer.class.getName();

	private File inputDir;
	private File outputDir;

	@Override
	protected void setUp() throws Exception {
		super.setUp();
		inputDir = Files.createTempDirectory("cli-batch-in-").toFile();
		outputDir = Files.createTempDirectory("cli-batch-out-").toFile();

		// A resource set that already knows the 2.3.0 factory, so we can serialize source instances
		// exactly as an application would have written them.
		ResourceSet sourceResourceSet = new LibraryBatchUpgradeConfigurer().getResourceSet();

		int goodCount = 5;
		for (int seed = 0; seed < goodCount; seed++) {
			EObject library = GeneratedLibraryFactory.generate(new Random(200 + seed));
			File file = new File(inputDir, "library-" + seed + ".library");
			Resource resource = sourceResourceSet.createResource(
					URI.createFileURI(file.getAbsolutePath()), GeneratedLibraryFactory.currentNsUri());
			resource.getContents().add(library);
			resource.save(null);
			resource.unload();
			sourceResourceSet.getResources().remove(resource);
		}
		// A corrupt instance (isolated as a failure) and a non-matching file (ignored by extension).
		Files.write(new File(inputDir, "corrupt.library").toPath(),
				"<not-valid-xml".getBytes(StandardCharsets.UTF_8));
		Files.write(new File(inputDir, "notes.txt").toPath(),
				"ignore me".getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * The happy path: five good instances upgrade, the corrupt one is isolated, the {@code .txt} is
	 * ignored, an output is written per good input, and the exit code signals the partial failure.
	 */
	public void testRunUpgradesDirectoryAndIsolatesFailure() throws Exception {
		BatchUpgradeCli.Args args = new BatchUpgradeCli.Args();
		args.configurerClassName = CONFIGURER;
		args.inputDir = inputDir;
		args.outputDir = outputDir;

		ByteArrayOutputStream captured = new ByteArrayOutputStream();
		BatchUpgradeCli.Result result = BatchUpgradeCli.run(args, new PrintStream(captured, true, "UTF-8"));

		assertNotNull("a run that reached BatchUpgrader has a report", result.report);
		assertEquals("5 good + 1 corrupt (.txt ignored)", 6, result.report.total());
		assertEquals("all good instances upgraded", 5, result.report.successCount());
		assertEquals("only the corrupt instance failed", 1, result.report.failureCount());
		assertTrue("the corrupt file is isolated with a reason",
				result.report.getFailed().containsKey("corrupt.library"));
		assertEquals("non-zero exit when any file failed", BatchUpgradeCli.EXIT_FAILURES, result.exitCode);

		File[] outputs = outputDir.listFiles(new java.io.FilenameFilter() {
			public boolean accept(File dir, String name) {
				return name.endsWith(".library");
			}
		});
		assertEquals("one upgraded output per good input", 5, outputs.length);
		for (File output : outputs) {
			assertTrue("upgraded output " + output.getName() + " is non-empty", output.length() > 0);
		}
		assertTrue("the report is printed", captured.toString("UTF-8").contains("succeeded"));
	}

	/**
	 * The {@code execute(String[], PrintStream)} entry point — the one a Maven mojo invokes
	 * reflectively — parses argv, runs, and returns the exit code without {@code System.exit}.
	 */
	public void testExecuteEntryPointReturnsExitCode() throws Exception {
		String[] argv = {
				"--configurer", CONFIGURER,
				"--input", inputDir.getAbsolutePath(),
				"--output", outputDir.getAbsolutePath() };
		int exitCode = BatchUpgradeCli.execute(argv, quietStream());
		assertEquals("partial failure (the corrupt file) -> exit 1", BatchUpgradeCli.EXIT_FAILURES, exitCode);

		// A parse error routes through the same entry point as a usage exit, not an exception.
		int usage = BatchUpgradeCli.execute(new String[] { "--input", "x" }, quietStream());
		assertEquals("missing --configurer -> usage exit", BatchUpgradeCli.EXIT_USAGE, usage);
	}

	/** A clean run (only good instances) exits zero. */
	public void testCleanRunExitsZero() throws Exception {
		new File(inputDir, "corrupt.library").delete();

		BatchUpgradeCli.Args args = new BatchUpgradeCli.Args();
		args.configurerClassName = CONFIGURER;
		args.inputDir = inputDir;
		args.outputDir = outputDir;

		BatchUpgradeCli.Result result = BatchUpgradeCli.run(args, quietStream());
		assertEquals("no failures once the corrupt file is gone", 0, result.report.failureCount());
		assertEquals("zero exit on a clean run", BatchUpgradeCli.EXIT_OK, result.exitCode);
	}

	/** A bad configurer name is a usage error, not a crash: exit code 2, no report. */
	public void testUnknownConfigurerIsUsageError() throws Exception {
		BatchUpgradeCli.Args args = new BatchUpgradeCli.Args();
		args.configurerClassName = "com.acme.NoSuchConfigurer";
		args.inputDir = inputDir;
		args.outputDir = outputDir;

		BatchUpgradeCli.Result result = BatchUpgradeCli.run(args, quietStream());
		assertNull("no report when the configurer can't be loaded", result.report);
		assertEquals("usage exit code", BatchUpgradeCli.EXIT_USAGE, result.exitCode);
	}

	/** Argument parsing: required flags, the strict flag, and the extension override. */
	public void testArgParsing() throws Exception {
		BatchUpgradeCli.Args args = BatchUpgradeCli.parse(new String[] {
				"--configurer", CONFIGURER, "--input", "in", "--output", "out", "--ext", "lib", "--strict" });
		assertEquals(CONFIGURER, args.configurerClassName);
		assertEquals("in", args.inputDir.getPath());
		assertEquals("out", args.outputDir.getPath());
		assertEquals("lib", args.extension);
		assertTrue(args.strict);

		try {
			BatchUpgradeCli.parse(new String[] { "--input", "in", "--output", "out" });
			fail("--configurer is required");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().contains("--configurer"));
		}
	}

	private static PrintStream quietStream() throws Exception {
		return new PrintStream(new ByteArrayOutputStream(), true, "UTF-8");
	}
}
