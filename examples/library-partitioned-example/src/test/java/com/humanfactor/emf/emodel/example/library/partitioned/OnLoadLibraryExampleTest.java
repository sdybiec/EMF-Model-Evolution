package com.humanfactor.emf.emodel.example.library.partitioned;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The upgrade-on-load example, end to end: the application sees 2.0.0 while the files are at 1.0.0, a drain
 * stopped part way carries on after a restart, the drained model verifies, and an install for the L2 step to 2.1.0
 * runs the driver; on disk, and in an object store.
 */
class OnLoadLibraryExampleTest {

	private static final int BRANCHES = 8;

	@Test
	void onDisk(@TempDir Path temp) throws Exception {
		OnLoadLibraryExample.Result result = OnLoadLibraryExample.run(temp, BRANCHES);

		assertEquals(BRANCHES + 1, result.partitions);
		assertTrue(result.upgradedByTheApplication > 0 && result.upgradedByTheApplication < result.partitions,
				"the application's work upgraded what it loaded, not the whole model: " + result);
		assertTrue(result.drainedBeforeTheRestart > 0, result.toString());
		assertEquals(result.partitions, result.drainedBeforeTheRestart + result.drainedAfterTheRestart);
		assertTrue(result.status.isComplete(), result.status.toString());
		assertEquals(0, result.verification.problemCount, result.verification.problems.toString());
		assertTrue(result.verification.joinsChecked > 0, "every loan's title checked against its book");
		assertTrue(result.movesAtInstall.objectsMoved > 0, "the install to 2.1.0 moved loans with the driver");
		assertTrue(!Files.exists(temp.resolve("library").resolve(".cambium").resolve("originals")),
				"the drain that completed the model removed the originals");
	}

	@Test
	void inAnObjectStore(@TempDir Path temp) throws Exception {
		OnLoadLibraryExample.Result result = OnLoadLibraryExample.runInStore(temp, BRANCHES);

		assertEquals(BRANCHES + 1, result.partitions);
		assertTrue(result.upgradedByTheApplication > 0, result.toString());
		assertEquals(result.partitions, result.drainedBeforeTheRestart + result.drainedAfterTheRestart);
		assertTrue(result.status.isComplete(), result.status.toString());
		assertEquals(0, result.verification.problemCount, result.verification.problems.toString());
		assertNull(result.movesAtInstall);
		try (java.util.stream.Stream<Path> state = Files.list(temp.resolve("upgrade-state"))) {
			assertEquals(0, state.count(), "nothing of the model, nor of its originals, on the local disk");
		}
	}
}
