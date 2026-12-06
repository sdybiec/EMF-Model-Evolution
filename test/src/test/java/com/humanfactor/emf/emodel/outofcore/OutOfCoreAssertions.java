package com.humanfactor.emf.emodel.outofcore;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.eclipse.emf.ecore.EObject;
import com.humanfactor.emf.emodel.partitioning.PartitionVerifier;

/** Assertions and file helpers the out-of-core tests share. */
final class OutOfCoreAssertions {

	private OutOfCoreAssertions() {
	}

	/** The model under {@code base} is the one the full-DOM engine makes of {@code reference}: same IDs, values, links. */
	static void assertSameAsFullDom(Path reference, String targetNsURI, Path base) throws Exception {
		List<EObject> fullDom = ExtLibraryModels.allObjects(
				Collections.singletonList(ExtLibraryModels.migrateFullDom(reference, targetNsURI)));
		assertDumpsEqual(ExtLibraryModels.dump(fullDom),
				ExtLibraryModels.dump(ExtLibraryModels.allObjects(ExtLibraryModels.loadAll(base))));
	}

	static void assertDumpsEqual(List<String> expected, List<String> actual) {
		if (!expected.equals(actual)) {
			List<String> missing = new ArrayList<String>(expected);
			missing.removeAll(actual);
			List<String> extra = new ArrayList<String>(actual);
			extra.removeAll(expected);
			fail("The models differ. Only in the full-DOM result (first 5): "
					+ missing.subList(0, Math.min(5, missing.size())) + "\nOnly in the out-of-core result (first 5): "
					+ extra.subList(0, Math.min(5, extra.size())));
		}
	}

	static void assertSnapshotsEqual(Map<String, byte[]> expected, Map<String, byte[]> actual) {
		assertEquals(expected.keySet(), actual.keySet());
		for (String name : expected.keySet()) {
			assertArrayEquals(name, expected.get(name), actual.get(name));
		}
	}

	/** The oracle finds nothing wrong; returns its result. */
	static PartitionVerifier.Result assertOracleClean(Path base, Path spill) throws IOException {
		PartitionVerifier.Result result = ExtLibraryModels.oracle().check(base, spill);
		assertEquals("oracle: " + result + "\n" + result.problems, 0, result.problemCount);
		return result;
	}

	/** Copies a directory tree. */
	static Path copy(Path from, Path to) throws IOException {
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
		return to;
	}

	/** Deletes a directory tree, if it exists. */
	static void deleteRecursively(Path path) throws IOException {
		if (!Files.exists(path)) {
			return;
		}
		try (Stream<Path> files = Files.walk(path)) {
			List<Path> all = files.collect(java.util.stream.Collectors.toList());
			java.util.Collections.reverse(all);
			for (Path file : all) {
				Files.delete(file);
			}
		}
	}
}
