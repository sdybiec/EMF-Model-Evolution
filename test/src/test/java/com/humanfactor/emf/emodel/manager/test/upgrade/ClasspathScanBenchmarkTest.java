package com.humanfactor.emf.emodel.manager.test.upgrade;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.manager.test.util.TestModelUtil;
import com.humanfactor.emf.emodel.util.ResourceEvolutionSource;
import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;
import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectScanner;

import junit.framework.TestCase;

/**
 * Stage 3 — benchmark on a padded classpath. Demonstrates the payoff of the scan-free read-mode
 * added in stages 1–2: building the lineage by <b>reading</b> a {@code .evolution} file costs the
 * same no matter how many jars are on the classpath, whereas the default <b>scan</b>
 * ({@link StandaloneProjectScanner}) opens every jar to look for {@code plugin.xml} and so grows
 * with the classpath — O(number of bundles).
 * <p>
 * The test writes hundreds of synthetic OSGi-style bundle jars (each a manifest with a {@code
 * Bundle-SymbolicName} plus a {@code plugin.xml} — the shape the scanner pays full price for, SAX-
 * parsing the {@code plugin.xml} five times per bundle), then times a fresh classpath scan against a
 * {@code ResourceEvolutionSource.load(...)} at several bundle counts. The scan is the cost read-mode
 * avoids; the read is what replaces it. It reports a table and asserts the shape of the two curves:
 * scan climbs with the bundle count, read stays flat.
 * <p>
 * <b>Isolation.</b> The scan is timed over <em>only</em> the synthetic bundles — the timed {@code
 * java.class.path} is set to just those jars (restored in {@link #tearDown()}). This removes the
 * noisy, constant cost of re-scanning the real reactor classpath every run, leaving a clean O(bundle
 * count) signal; a real app pays that base cost too, so this if anything understates the scan's
 * disadvantage. The property is only a string — the live application class loader's real search path
 * is fixed at JVM start — so read-mode, which resolves everything through the class loader and never
 * consults that property, still fully resolves the lineage and is genuinely unaffected by the count.
 * That is precisely the asymmetry being measured.
 * <p>
 * Tunables (system properties): {@code emodel.benchmark.pad} (top bundle count, default 400),
 * {@code emodel.benchmark.jarEntries} (dummy entries per bundle, default 50),
 * {@code emodel.benchmark.runs} (timed runs per level, median taken, default 5).
 */
public class ClasspathScanBenchmarkTest extends TestCase {

	private static final Logger logger = LoggerFactory.getLogger(ClasspathScanBenchmarkTest.class);

	/** Synthetic OSGi-style bundles on the timed {@code java.class.path} at the top level. */
	private static final int MAX_PAD = Integer.getInteger("emodel.benchmark.pad", 400);

	/** Dummy entries per synthetic bundle — a bigger central directory makes each jar-open cost more. */
	private static final int ENTRIES_PER_JAR = Integer.getInteger("emodel.benchmark.jarEntries", 50);

	/** Median of this many timed runs is reported at each bundle count. */
	private static final int RUNS = Integer.getInteger("emodel.benchmark.runs", 5);

	/** Below this scan delta the signal is lost in host noise; the test reports but does not assert. */
	private static final long NOISE_FLOOR_NANOS = 10L * 1000 * 1000; // 10 ms

	private String originalClassPath;
	private File jarDir;
	private String evolutionURI;
	private ClassLoader classLoader;

	@Override
	protected void setUp() throws Exception {
		// Bootstrap the corpus the same way the upgrade tests do: one classpath scan populates the
		// package/migrator/evolution registries and writes a portable library.evolution to the cwd.
		EModelRegistrySetup.initialize(new ResourceSetImpl());
		TestModelUtil.createLibraryEModelEvolution();

		File evolutionFile = new File("library.evolution");
		assertTrue("corpus setUp should have written library.evolution", evolutionFile.isFile());
		evolutionURI = URI.createFileURI(evolutionFile.getAbsolutePath()).toString();
		classLoader = getClass().getClassLoader();

		originalClassPath = System.getProperty("java.class.path");
		jarDir = createTempDir("emodel-cp-pad-");
	}

	@Override
	protected void tearDown() {
		if (originalClassPath != null) {
			System.setProperty("java.class.path", originalClassPath);
		}
		deleteRecursively(jarDir);
	}

	/**
	 * Scan cost climbs as jars are added to the classpath; read cost does not. Also confirms
	 * read-mode still resolves the whole lineage scan-free while the classpath is padded.
	 */
	public void testReadModeCostIsFlatWhileScanGrowsWithClasspath() throws Exception {
		List<String> bundleJars = generateSyntheticBundleJars(MAX_PAD, ENTRIES_PER_JAR, jarDir);
		// All levels are non-zero: an empty java.class.path makes the scanner fall back to walking the
		// working directory, which is both irrelevant and noisy.
		int[] levels = { MAX_PAD / 8, MAX_PAD / 4, MAX_PAD / 2, MAX_PAD };

		// Warm up both paths (JIT + filesystem cache) at the top level so no single level is penalized.
		setSyntheticClassPath(bundleJars, MAX_PAD);
		timeScanOnce();
		timeReadOnce();

		long[] scanNanos = new long[levels.length];
		long[] readNanos = new long[levels.length];
		for (int i = 0; i < levels.length; i++) {
			setSyntheticClassPath(bundleJars, levels[i]);
			scanNanos[i] = medianScan(RUNS);
			readNanos[i] = medianRead(RUNS);
		}

		// Prove correctness under padding before restoring: read-mode resolves the lineage with the
		// padded classpath in place, and (stage 2) needs no migrator scan to do it.
		EModelEvolution paddedRead = ResourceEvolutionSource.load(evolutionURI, classLoader);
		System.setProperty("java.class.path", originalClassPath);
		assertFalse("read-mode resolves the lineage without a classpath scan", paddedRead.getModels().isEmpty());
		assertFalse("stage-2 read-mode needs no migrator scan", ResourceEvolutionSource.needsMigratorScan(paddedRead));

		report(levels, scanNanos, readNanos);

		int last = levels.length - 1;
		long scanGrowth = scanNanos[last] - scanNanos[0];
		long readGrowth = readNanos[last] - readNanos[0];

		assertTrue("scan-mode cost should climb as bundles are added to the classpath (" + levels[0]
				+ " bundles " + ms(scanNanos[0]) + "ms, " + levels[last] + " bundles " + ms(scanNanos[last])
				+ "ms)", scanGrowth > 0);

		if (scanGrowth >= NOISE_FLOOR_NANOS) {
			// read-mode never reads java.class.path, so its cost must not track the bundle count.
			assertTrue("read-mode cost must not scale with classpath size: it grew " + ms(readGrowth)
					+ "ms while scan-mode grew " + ms(scanGrowth) + "ms over " + (levels[last] - levels[0])
					+ " more bundles", readGrowth * 2 < scanGrowth);
			assertTrue("reading the .evolution should beat scanning " + levels[last] + " bundles: read "
					+ ms(readNanos[last]) + "ms vs scan " + ms(scanNanos[last]) + "ms",
					readNanos[last] < scanNanos[last]);
		} else {
			logger.warn("Classpath-scan delta over " + (levels[last] - levels[0]) + " more bundles was "
					+ ms(scanGrowth) + "ms, within this host's measurement noise; reporting the table only and"
					+ " skipping the ratio assertions. Re-run with -Demodel.benchmark.pad=<larger> for signal.");
		}
	}

	// ---- timing ---------------------------------------------------------------------------------

	/** One fresh classpath scan (the cost read-mode avoids). A fresh scanner re-reads the classpath. */
	private long timeScanOnce() {
		long start = System.nanoTime();
		new StandaloneProjectScanner().getProjectDescriptors();
		return System.nanoTime() - start;
	}

	/** One read of the .evolution (the O(1) replacement for the scan). */
	private long timeReadOnce() throws IOException {
		long start = System.nanoTime();
		ResourceEvolutionSource.load(evolutionURI, classLoader);
		return System.nanoTime() - start;
	}

	private long medianScan(int runs) {
		long[] samples = new long[runs];
		for (int i = 0; i < runs; i++) {
			samples[i] = timeScanOnce();
		}
		Arrays.sort(samples);
		return samples[runs / 2];
	}

	private long medianRead(int runs) throws IOException {
		long[] samples = new long[runs];
		for (int i = 0; i < runs; i++) {
			samples[i] = timeReadOnce();
		}
		Arrays.sort(samples);
		return samples[runs / 2];
	}

	// ---- classpath padding ----------------------------------------------------------------------

	/** Points the timed {@code java.class.path} at just the first {@code count} synthetic bundles. */
	private void setSyntheticClassPath(List<String> bundleJars, int count) {
		String separator = System.getProperty("path.separator");
		StringBuilder classPath = new StringBuilder();
		for (int i = 0; i < count; i++) {
			if (i > 0) {
				classPath.append(separator);
			}
			classPath.append(bundleJars.get(i));
		}
		System.setProperty("java.class.path", classPath.toString());
	}

	/**
	 * Writes {@code count} minimal OSGi-style bundle jars — each a manifest carrying a distinct {@code
	 * Bundle-SymbolicName} plus a (declaration-free) {@code plugin.xml}, which is exactly the shape the
	 * scanner pays full price for: it opens the jar, reads the manifest, and SAX-parses the {@code
	 * plugin.xml} five times (generated-package, dynamic-package, content-type, migrator, evolution
	 * handlers). The empty {@code plugin.xml} declares nothing, so no global registry is polluted. The
	 * {@code entriesPerJar} dummy entries enlarge the central directory so the jar-open cost is real.
	 */
	private static List<String> generateSyntheticBundleJars(int count, int entriesPerJar, File dir)
			throws IOException {
		List<String> paths = new ArrayList<String>(count);
		byte[] payload = new byte[200];
		Arrays.fill(payload, (byte) 'x');
		byte[] pluginXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n</plugin>\n"
				.getBytes(StandardCharsets.UTF_8);
		for (int i = 0; i < count; i++) {
			Manifest manifest = new Manifest();
			manifest.getMainAttributes().putValue("Manifest-Version", "1.0");
			manifest.getMainAttributes().putValue("Bundle-SymbolicName", "com.example.pad" + i);
			File jar = new File(dir, "pad-" + i + ".jar");
			JarOutputStream out = new JarOutputStream(new FileOutputStream(jar), manifest);
			try {
				out.putNextEntry(new JarEntry("plugin.xml"));
				out.write(pluginXml);
				out.closeEntry();
				for (int e = 0; e < entriesPerJar; e++) {
					out.putNextEntry(new JarEntry("com/example/pad" + i + "/Class" + e + ".class"));
					out.write(payload);
					out.closeEntry();
				}
			} finally {
				out.close();
			}
			paths.add(jar.getAbsolutePath());
		}
		return paths;
	}

	// ---- reporting & fs helpers -----------------------------------------------------------------

	private void report(int[] levels, long[] scan, long[] read) {
		StringBuilder sb = new StringBuilder();
		sb.append("\n=== Classpath-scan vs .evolution-read benchmark (median of ").append(RUNS)
				.append(" runs) ===\n");
		sb.append(String.format("%-12s %-14s %-14s%n", "bundles", "scan (ms)", "read (ms)"));
		for (int i = 0; i < levels.length; i++) {
			sb.append(String.format("%-12d %-14s %-14s%n", levels[i], ms(scan[i]), ms(read[i])));
		}
		int last = levels.length - 1;
		sb.append(String.format("growth over +%d bundles:  scan +%sms   read +%sms%n", levels[last] - levels[0],
				ms(scan[last] - scan[0]), ms(read[last] - read[0])));
		logger.info(sb.toString());
		System.out.println(sb.toString());
	}

	private static String ms(long nanos) {
		return String.format("%.1f", nanos / 1_000_000.0);
	}

	private static File createTempDir(String prefix) throws IOException {
		File dir = File.createTempFile(prefix, "");
		if (!dir.delete() || !dir.mkdirs()) {
			throw new IOException("Could not create temp dir " + dir);
		}
		return dir;
	}

	private static void deleteRecursively(File file) {
		if (file == null) {
			return;
		}
		File[] children = file.listFiles();
		if (children != null) {
			for (File child : children) {
				deleteRecursively(child);
			}
		}
		file.delete();
	}
}
