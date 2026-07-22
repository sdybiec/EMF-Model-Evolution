package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceSnapshotTest {

	private static void write(Path file, String content) throws Exception {
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
	}

	private static String read(Path file) throws Exception {
		return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
	}

	@Test
	void undoRestoresACreatedModifiedAndDeletedFileAndRedoReappliesThem(@TempDir Path root) throws Exception {
		write(root.resolve("keep.txt"), "unchanged");
		write(root.resolve("model/widget.ecore"), "v1");   // will be modified
		write(root.resolve("old.txt"), "to be removed");    // will be deleted

		Map<String, byte[]> before = WorkspaceSnapshot.capture(root);

		// Simulate a command: create a copier, edit the ecore, delete an old file.
		write(root.resolve("src/gen/Copier.java"), "class Copier {}");
		write(root.resolve("model/widget.ecore"), "v2");
		Files.delete(root.resolve("old.txt"));

		Map<String, byte[]> after = WorkspaceSnapshot.capture(root);
		WorkspaceDelta delta = WorkspaceSnapshot.diff(before, after);
		assertEquals(3, delta.size(), "created + modified + deleted");

		// Undo: back to the pre-command state exactly.
		delta.restoreBefore(root);
		assertFalse(Files.exists(root.resolve("src/gen/Copier.java")), "created file removed on undo");
		assertEquals("v1", read(root.resolve("model/widget.ecore")), "modified file reverted");
		assertEquals("to be removed", read(root.resolve("old.txt")), "deleted file restored");
		assertEquals("unchanged", read(root.resolve("keep.txt")), "untouched file never moved");

		// Redo: forward to the post-command state.
		delta.restoreAfter(root);
		assertEquals("class Copier {}", read(root.resolve("src/gen/Copier.java")), "created file back");
		assertEquals("v2", read(root.resolve("model/widget.ecore")), "modified file re-applied");
		assertFalse(Files.exists(root.resolve("old.txt")), "deleted file removed again");
	}

	@Test
	void undoPrunesTheEmptyDirectoriesACreatedFileLeftBehind(@TempDir Path root) throws Exception {
		write(root.resolve("existing.txt"), "x");
		Map<String, byte[]> before = WorkspaceSnapshot.capture(root);
		write(root.resolve("model/acme/Widget/2.0.0/widget.ecore"), "new version");
		Map<String, byte[]> after = WorkspaceSnapshot.capture(root);

		WorkspaceSnapshot.diff(before, after).restoreBefore(root);
		assertFalse(Files.exists(root.resolve("model/acme/Widget/2.0.0")), "the new version dir is pruned");
		assertFalse(Files.exists(root.resolve("model")), "empty ancestor dirs are pruned up to the project root");
		assertTrue(Files.isDirectory(root), "the project root itself is never removed");
	}

	@Test
	void noChangeYieldsAnEmptyDelta(@TempDir Path root) throws Exception {
		write(root.resolve("a.txt"), "a");
		Map<String, byte[]> before = WorkspaceSnapshot.capture(root);
		WorkspaceDelta delta = WorkspaceSnapshot.diff(before, WorkspaceSnapshot.capture(root));
		assertTrue(delta.isEmpty(), "identical snapshots -> nothing to undo");
	}

	@Test
	void buildOutputAndVcsMetadataAreNotSnapshotted(@TempDir Path root) throws Exception {
		write(root.resolve("src/Main.java"), "class Main {}");
		write(root.resolve("target/classes/Main.class"), "bytecode");
		write(root.resolve(".git/HEAD"), "ref: refs/heads/main");

		Map<String, byte[]> snap = WorkspaceSnapshot.capture(root);
		assertTrue(snap.containsKey("src/Main.java"), "source is captured");
		assertFalse(snap.containsKey("target/classes/Main.class"), "build output is skipped");
		assertFalse(snap.containsKey(".git/HEAD"), "VCS metadata is skipped");
	}

	@Test
	void aTreeOverTheSizeCapIsNotSnapshotted(@TempDir Path root) throws Exception {
		byte[] big = new byte[(int) WorkspaceSnapshot.MAX_FILE_BYTES / 2];
		for (int i = 0; i < (WorkspaceSnapshot.MAX_TOTAL_BYTES / big.length) + 2; i++) {
			Files.createDirectories(root.resolve("data"));
			Files.write(root.resolve("data/f" + i + ".bin"), big);
		}
		assertNull(WorkspaceSnapshot.capture(root), "a too-large tree returns null so undo is skipped, not costly");
	}

	@Test
	void aChangedBinaryIsCapturedAndRestoredByteForByte(@TempDir Path root) throws Exception {
		Files.createDirectories(root.resolve("m"));
		Files.write(root.resolve("m/a.bin"), new byte[] { 1, 2, 3 });
		Map<String, byte[]> before = WorkspaceSnapshot.capture(root);
		Files.write(root.resolve("m/a.bin"), new byte[] { 9, 8, 7, 6 });
		WorkspaceSnapshot.diff(before, WorkspaceSnapshot.capture(root)).restoreBefore(root);
		assertArrayEquals(new byte[] { 1, 2, 3 }, Files.readAllBytes(root.resolve("m/a.bin")), "bytes restored exactly");
	}
}
