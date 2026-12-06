package com.humanfactor.emf.emodel.outofcore;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/**
 * The bounded-memory check: the same Tessera-partitioned model, migrated 1.0.0 → 2.0.0 in forked JVMs with the
 * same fixed heap, completes out-of-core and runs out of memory full-DOM; and the partition-by-partition oracle
 * ({@link PartitionVerifier}) checks the out-of-core result in that same heap.
 * <p>
 * The default build uses a model of {@value #DEFAULT_SCALE} branches (about 44,500 objects; the full-DOM
 * migration needs about 48 MB, the out-of-core one about 12 MB) and a {@value #DEFAULT_HEAP} heap, which takes
 * a few seconds. Larger runs, on demand:
 * {@code mvn -pl test test -Dtest=OutOfCoreHeapTest -Dcambium.outofcore.scale=4000 -Dcambium.outofcore.heap=96m}.
 * Out-of-core memory is bounded by the largest partition, not the model, and in Tessera's generated models the root
 * partition grows with the model (it holds the system-wide writers, and with them an href to every book they
 * wrote), so a larger scale needs a somewhat larger heap; see the design page's spike results.
 */
public class OutOfCoreHeapTest {

	static final int DEFAULT_SCALE = 500;
	static final String DEFAULT_HEAP = "24m";

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	@Test
	public void outOfCoreFitsAHeapTheFullDomEngineDoesNot() throws Exception {
		int scale = Integer.getInteger("cambium.outofcore.scale", DEFAULT_SCALE);
		String heap = System.getProperty("cambium.outofcore.heap", DEFAULT_HEAP);
		Path model = temp.getRoot().toPath().resolve("model");
		Path reference = temp.getRoot().toPath().resolve("reference");

		ForkedProbe.Result generated = fork("1g", "generate", model.toString(), Integer.toString(scale));
		assertEquals(generated.output, 0, generated.exitCode);
		copy(model, reference);

		ForkedProbe.Result outOfCore = fork(heap, "outofcore", model.toString(),
				temp.getRoot().toPath().resolve("work").toString());
		ForkedProbe.Result fullDom = fork(heap, "fulldom", reference.toString());
		// The oracle checks the result one partition at a time, in the same heap the full-DOM run fails in.
		ForkedProbe.Result checked = fork(heap, "check", model.toString(), temp.getRoot().toPath().resolve("spill")
				.toString(), temp.getRoot().toPath().resolve("fingerprint").toString());
		System.out.println("[out-of-core] -Xmx" + heap + "\n  " + generated.result + "\n  " + outOfCore.result
				+ "\n  full-DOM: " + (fullDom.exitCode == 0 ? fullDom.result : "OutOfMemoryError") + "\n  "
				+ checked.result);

		assertEquals("out-of-core must complete in " + heap + ":\n" + outOfCore.output, 0, outOfCore.exitCode);
		assertTrue(outOfCore.output, outOfCore.result.contains("migrated=" + (scale + 1) + " "));
		assertNotEquals("full-DOM must not fit in " + heap + " (else the check proves nothing):\n" + fullDom.output,
				0, fullDom.exitCode);
		assertTrue(fullDom.output, fullDom.output.contains("OutOfMemoryError"));
		assertEquals("the oracle must complete in " + heap + ":\n" + checked.output, 0, checked.exitCode);
		assertTrue(checked.output, checked.result.contains(" problems=0"));
	}

	private static ForkedProbe.Result fork(String heap, String... args) throws IOException, InterruptedException {
		return ForkedProbe.run(heap, java.util.Collections.<String>emptyList(), args);
	}

	private static void copy(Path from, Path to) throws IOException {
		try (Stream<Path> files = Files.walk(from)) {
			for (Path file : (Iterable<Path>) files::iterator) {
				Path target = to.resolve(from.relativize(file).toString());
				if (Files.isDirectory(file)) {
					Files.createDirectories(target);
				} else {
					Files.copy(file, target);
				}
			}
		}
	}
}
