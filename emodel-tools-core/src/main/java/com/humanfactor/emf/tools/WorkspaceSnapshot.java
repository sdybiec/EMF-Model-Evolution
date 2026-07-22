package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Captures a project's files as content snapshots and diffs two of them, so a command's effect can be
 * reversed — the basis for penalty-free undo/redo of the Cambium authoring commands. A learner runs a
 * command, sees what it did, and takes it back with Edit &gt; Undo.
 *
 * <p>Build output ({@code target}, {@code bin}) and VCS metadata ({@code .git}, {@code .metadata}) are
 * skipped, and a snapshot that would be too large to hold cheaply returns {@code null} (undo simply
 * becomes unavailable rather than expensive). JDK-only, so the snapshot/diff/restore logic is unit-tested
 * independently of the Eclipse operation-history wrapper that drives it.
 */
public final class WorkspaceSnapshot {

	/** Individual files larger than this are skipped (Cambium's outputs are small text files). */
	static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
	/** Above this total, a snapshot is abandoned (null) — undo is not worth the memory for a huge tree. */
	static final long MAX_TOTAL_BYTES = 64L * 1024 * 1024;

	private WorkspaceSnapshot() {
	}

	/**
	 * Every file under {@code root} (skipping build output and VCS metadata) as a project-relative path
	 * to its bytes, or {@code null} if {@code root} is not a directory or the tree exceeds
	 * {@link #MAX_TOTAL_BYTES} (so undo degrades to unavailable rather than costly).
	 */
	public static Map<String, byte[]> capture(Path root) throws IOException {
		if (root == null || !Files.isDirectory(root)) {
			return null;
		}
		Map<String, byte[]> files = new HashMap<String, byte[]>();
		long total = 0;
		try (Stream<Path> walk = Files.walk(root)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (!Files.isRegularFile(p)) {
					continue;
				}
				Path rel = root.relativize(p);
				if (excluded(rel)) {
					continue;
				}
				long size = Files.size(p);
				if (size > MAX_FILE_BYTES) {
					continue;
				}
				total += size;
				if (total > MAX_TOTAL_BYTES) {
					return null;
				}
				files.put(rel.toString().replace('\\', '/'), Files.readAllBytes(p));
			}
		}
		return files;
	}

	/** The changed files (created, modified, or deleted) between two {@link #capture} snapshots. */
	public static WorkspaceDelta diff(Map<String, byte[]> before, Map<String, byte[]> after) {
		Set<String> union = new TreeSet<String>();
		union.addAll(before.keySet());
		union.addAll(after.keySet());
		Set<String> changed = new TreeSet<String>();
		Map<String, byte[]> b = new HashMap<String, byte[]>();
		Map<String, byte[]> a = new HashMap<String, byte[]>();
		for (String path : union) {
			byte[] bv = before.get(path);
			byte[] av = after.get(path);
			if (!Arrays.equals(bv, av)) {
				changed.add(path);
				if (bv != null) {
					b.put(path, bv);
				}
				if (av != null) {
					a.put(path, av);
				}
			}
		}
		return new WorkspaceDelta(changed, b, a);
	}

	private static boolean excluded(Path rel) {
		for (Path seg : rel) {
			String s = seg.toString();
			if (s.equals("target") || s.equals("bin") || s.equals(".git") || s.equals(".metadata")) {
				return true;
			}
		}
		return false;
	}
}
