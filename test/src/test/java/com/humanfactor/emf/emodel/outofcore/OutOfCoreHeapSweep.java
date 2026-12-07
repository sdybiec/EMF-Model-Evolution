package com.humanfactor.emf.emodel.outofcore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/**
 * The scheduled large-model sweep (the design's §10.2, item 1), run by {@code .github/workflows/large-models.yml}
 * and by hand. Not part of the default build: its name does not match Surefire's test patterns.
 * <p>
 * For each scale it generates a model, then finds, by a search over a ladder of heap sizes, the smallest
 * {@code -Xmx} (serial GC) at which each of these completes, every one of {@code repeats} times:
 * <ul>
 * <li>the out-of-core migration, reading neighbours through Tessera's manager (the default reader);</li>
 * <li>the out-of-core migration, reading neighbours through a plain LRU resource set;</li>
 * <li>the full-DOM migration;</li>
 * <li>the partition-by-partition oracle, checking the out-of-core result.</li>
 * </ul>
 * The oracle's check is the sweep's correctness check at scale, where the full-DOM comparison is the thing that
 * does not fit: the migrated model must have no dangling link, unmirrored opposite or failed join, and its
 * fingerprint must equal the original's, less what the chain changes. The results go to
 * {@code target/outofcore-sweep/results.md} (a Markdown table) and {@code results.csv}.
 * <p>
 * {@code mvn -pl test test -Dtest=OutOfCoreHeapSweep -Dsurefire.failIfNoSpecifiedTests=false} with:
 * <ul>
 * <li>{@code -Dcambium.outofcore.sweep.scales=4000,10000} (branches, about 89 objects each);</li>
 * <li>{@code -Dcambium.outofcore.sweep.repeats=2};</li>
 * <li>{@code -Dcambium.outofcore.sweep.target=<nsURI>}, 2.0.0 by default (§10.1's chain), or 2.1.0 for the
 * two-pass chain;</li>
 * <li>{@code -Dcambium.outofcore.sweep.maxHeap=3072} (MB) and {@code -Dcambium.outofcore.sweep.timeout=900}
 * (seconds per run; a run that takes longer counts as not fitting).</li>
 * </ul>
 */
public class OutOfCoreHeapSweep {

	private static final int[] LADDER_MB = { 8, 12, 16, 20, 24, 28, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192,
			224, 256, 320, 384, 448, 512, 640, 768, 896, 1024, 1280, 1536, 1792, 2048, 2560, 3072, 4096, 5120, 6144 };

	private static final Pattern LOADS = Pattern.compile("neighbourLoads=(\\d+)");
	private static final Pattern SECONDS = Pattern.compile("seconds=([\\d.]+)");
	private static final Pattern PROBLEMS = Pattern.compile("problems=(\\d+)");

	private final int repeats = Integer.getInteger("cambium.outofcore.sweep.repeats", 2);
	private final int maxHeapMB = Integer.getInteger("cambium.outofcore.sweep.maxHeap", 3072);
	private final long timeoutSeconds = Long.getLong("cambium.outofcore.sweep.timeout", 900);
	private final String target = System.getProperty("cambium.outofcore.sweep.target", ExtLibraryEvolution.V2_0_0);
	private final Path out = Paths.get(System.getProperty("cambium.outofcore.sweep.out", "target/outofcore-sweep"));

	/** The smallest heap a mode completed in, and how that run went. */
	private static final class Found {
		int heapMB = -1;
		String result = "";
		int runs;

		String cell() {
			if (heapMB < 0) {
				return "did not fit in the largest heap tried";
			}
			Matcher seconds = SECONDS.matcher(result);
			return heapMB + " MB" + (seconds.find() ? " · " + Math.round(Double.parseDouble(seconds.group(1))) + " s" : "");
		}
	}

	private interface Attempt {
		ForkedProbe.Result run(String heap) throws Exception;
	}

	@Test
	public void sweep() throws Exception {
		List<Integer> scales = new ArrayList<Integer>();
		for (String scale : System.getProperty("cambium.outofcore.sweep.scales", "4000,10000").split(",")) {
			scales.add(Integer.valueOf(scale.trim()));
		}
		Files.createDirectories(out);
		Path scratch = Files.createTempDirectory(out, "scratch");
		List<String> rows = new ArrayList<String>();
		List<String> csv = new ArrayList<String>();
		csv.add("branches,objects,files_mb,largest_partition_kb,tessera_mb,tessera_s,lru_mb,lru_s,fulldom_mb,"
				+ "fulldom_s,oracle_mb,oracle_s,partition_loads,runs");
		try {
			for (int scale : scales) {
				String[] row = sweep(scale, scratch.resolve("scale-" + scale));
				rows.add(row[0]);
				csv.add(row[1]);
				write(rows, csv);
			}
		} finally {
			OutOfCoreAssertions.deleteRecursively(scratch);
		}
	}

	private String[] sweep(int scale, Path dir) throws Exception {
		Path model = dir.resolve("model");
		ForkedProbe.Result generated = ForkedProbe.run(System.getProperty("cambium.outofcore.sweep.generateHeap", "4g"),
				Collections.<String>emptyList(), "generate", model.toString(), Integer.toString(scale));
		assertEquals(generated.output, 0, generated.exitCode);
		long bytes = 0;
		long largest = 0;
		for (Path partition : PartitionedMigrationDriver.listPartitions(model)) {
			long size = Files.size(partition);
			bytes += size;
			largest = Math.max(largest, size);
		}
		Path beforeFingerprint = dir.resolve("before.fingerprint");
		ForkedProbe.Result before = ForkedProbe.run("1g", Collections.<String>emptyList(), line -> false,
				timeoutSeconds, "check", model.toString(), dir.resolve("spill").toString(), beforeFingerprint.toString());
		assertEquals(before.output, 0, before.exitCode);
		assertProblems(0, before);
		log(scale, "generated: " + generated.result + "; " + before.result);

		Map<String, Found> found = new LinkedHashMap<String, Found>();
		Path run = dir.resolve("run");
		Path migrated = dir.resolve("migrated");
		for (String reader : Arrays.asList("tessera", "lru")) {
			found.put(reader, search(scale, reader, heap -> {
				OutOfCoreAssertions.deleteRecursively(run);
				copy(model, run);
				ForkedProbe.Result result = ForkedProbe.run(heap,
						Collections.singletonList("cambium.outofcore.reader=" + reader), line -> false, timeoutSeconds,
						"outofcore", run.toString(), dir.resolve("work").toString(), target);
				OutOfCoreAssertions.deleteRecursively(dir.resolve("work"));
				if (result.exitCode == 0 && "tessera".equals(reader) && !Files.exists(migrated)) {
					copy(run, migrated); // keep one result for the oracle
				}
				return result;
			}));
		}
		OutOfCoreAssertions.deleteRecursively(run);
		found.put("fulldom", search(scale, "fulldom", heap -> ForkedProbe.run(heap, Collections.<String>emptyList(),
				line -> false, timeoutSeconds, "fulldom", model.toString(), target)));

		Path afterFingerprint = dir.resolve("after.fingerprint");
		assertTrue("no out-of-core run completed at scale " + scale, Files.exists(migrated));
		found.put("oracle", search(scale, "oracle", heap -> {
			ForkedProbe.Result result = ForkedProbe.run(heap, Collections.<String>emptyList(), line -> false,
					timeoutSeconds, "check", migrated.toString(), dir.resolve("spill").toString(),
					afterFingerprint.toString());
			if (result.exitCode == 0) {
				assertProblems(0, result); // a completed check must also be a clean one
			}
			return result;
		}));
		List<String> changed = ExtLibraryModels.versionIndependent(PartitionVerifier.Fingerprint.read(beforeFingerprint))
				.differences(ExtLibraryModels.versionIndependent(PartitionVerifier.Fingerprint.read(afterFingerprint)));
		assertEquals("at scale " + scale + ", only what the chain changes may change", Collections.emptyList(),
				changed);
		OutOfCoreAssertions.deleteRecursively(dir);

		Found tessera = found.get("tessera");
		Found fullDom = found.get("fulldom");
		if (tessera.heapMB > 0 && fullDom.heapMB > 0) {
			assertTrue("out-of-core (" + tessera.heapMB + " MB) must need less heap than full-DOM (" + fullDom.heapMB
					+ " MB) at scale " + scale, tessera.heapMB < fullDom.heapMB);
		}
		Matcher loads = LOADS.matcher(tessera.result);
		String partitionLoads = loads.find() ? loads.group(1) : "";
		Matcher objects = Pattern.compile("objects=(\\d+)").matcher(generated.result);
		String objectCount = objects.find() ? objects.group(1) : "";
		int runs = 0;
		for (Found f : found.values()) {
			runs += f.runs;
		}
		String row = "| " + String.format("%,d", scale) + " | " + String.format("%,d", Long.parseLong(objectCount))
				+ " | " + mb(bytes) + " | " + kb(largest) + " | " + tessera.cell() + " | " + found.get("lru").cell()
				+ " | " + fullDom.cell() + " | " + found.get("oracle").cell() + " | "
				+ (partitionLoads.isEmpty() ? "" : String.format("%,d", Long.parseLong(partitionLoads))) + " |";
		StringBuilder line = new StringBuilder().append(scale).append(',').append(objectCount).append(',')
				.append(bytes / (1024 * 1024)).append(',').append(largest / 1024);
		for (Found f : found.values()) {
			Matcher seconds = SECONDS.matcher(f.result);
			line.append(',').append(f.heapMB).append(',').append(seconds.find() ? seconds.group(1) : "");
		}
		line.append(',').append(partitionLoads).append(',').append(runs);
		return new String[] { row, line.toString() };
	}

	/**
	 * The smallest heap on the ladder at which {@code attempt} completes {@link #repeats} times in a row. A binary
	 * search, which assumes that a run that completes in one heap completes in any larger one: true of the
	 * workload, if not of every single run near the threshold, which is why each step is repeated.
	 */
	private Found search(int scale, String mode, Attempt attempt) throws Exception {
		List<Integer> ladder = new ArrayList<Integer>();
		for (int mb : LADDER_MB) {
			if (mb <= maxHeapMB) {
				ladder.add(mb);
			}
		}
		Found found = new Found();
		int lo = 0;
		int hi = ladder.size() - 1;
		String atHi = fits(scale, mode, attempt, ladder.get(hi), found);
		if (atHi == null) {
			return found;
		}
		String best = atHi;
		while (lo < hi) {
			int mid = (lo + hi) / 2;
			String result = fits(scale, mode, attempt, ladder.get(mid), found);
			if (result != null) {
				hi = mid;
				best = result;
			} else {
				lo = mid + 1;
			}
		}
		found.heapMB = ladder.get(hi);
		found.result = best;
		log(scale, mode + ": " + found.cell() + " (" + found.runs + " runs)");
		return found;
	}

	/** The last run's result if all {@link #repeats} runs complete in {@code heapMB}; {@code null} otherwise. */
	private String fits(int scale, String mode, Attempt attempt, int heapMB, Found found) throws Exception {
		String result = null;
		for (int i = 0; i < repeats; i++) {
			ForkedProbe.Result run = attempt.run(heapMB + "m");
			found.runs++;
			if (run.exitCode != 0) {
				log(scale, mode + " " + heapMB + " MB: "
						+ (run.timedOut ? "timed out" : run.outOfMemory() ? "out of memory" : "failed"));
				if (!run.timedOut && !run.outOfMemory()) {
					throw new AssertionError(mode + " failed at " + heapMB + " MB, not for lack of memory:\n"
							+ run.output);
				}
				return null;
			}
			result = run.result;
			log(scale, mode + " " + heapMB + " MB: " + run.result);
		}
		return result;
	}

	private static void assertProblems(int expected, ForkedProbe.Result check) {
		Matcher problems = PROBLEMS.matcher(check.result);
		assertTrue(check.output, problems.find());
		assertEquals(check.output, expected, Integer.parseInt(problems.group(1)));
	}

	private void write(List<String> rows, List<String> csv) throws IOException {
		List<String> md = new ArrayList<String>();
		md.add("Smallest `-Xmx` (serial GC) at which each run completed " + repeats + " time" + (repeats == 1 ? "" : "s")
				+ " in a row, and the time of the last such run; migrating ExtLibrary 1.0.0 → "
				+ target.substring(target.lastIndexOf('/') + 1) + ". Java " + System.getProperty("java.version")
				+ ", " + System.getProperty("os.name") + " " + System.getProperty("os.arch") + ", "
				+ Runtime.getRuntime().availableProcessors() + " processors.");
		md.add("");
		md.add("| Branches | Objects | Files | Largest partition | Out-of-core, Tessera reader | "
				+ "Out-of-core, LRU reader | Full-DOM | Oracle (out-of-core result) | Partition loads |");
		md.add("|---:|---:|---:|---:|---:|---:|---:|---:|---:|");
		md.addAll(rows);
		Files.write(out.resolve("results.md"), md, StandardCharsets.UTF_8);
		Files.write(out.resolve("results.csv"), csv, StandardCharsets.UTF_8);
		System.out.println(String.join("\n", md));
	}

	private static void log(int scale, String message) {
		System.out.println("[out-of-core sweep] " + scale + " branches: " + message);
	}

	private static String mb(long bytes) {
		return Math.round(bytes / (1024.0 * 1024.0)) + " MB";
	}

	private static String kb(long bytes) {
		return bytes >= 1024 * 1024 ? String.format("%.1f MB", bytes / (1024.0 * 1024.0)) : (bytes / 1024) + " KB";
	}

	private static void copy(Path from, Path to) throws IOException {
		OutOfCoreAssertions.copy(from, to);
	}
}
