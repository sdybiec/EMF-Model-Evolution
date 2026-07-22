package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The set of files a command changed, with their content <i>before</i> and <i>after</i>, so the change
 * can be reversed ({@link #restoreBefore}) or re-applied ({@link #restoreAfter}). Only the changed files
 * are held — never the whole project — so undo touches exactly what the command touched and nothing else.
 * A file absent from the {@code before}/{@code after} map for a changed path means it did not exist in
 * that state (so restoring that state deletes it).
 *
 * @see WorkspaceSnapshot#diff
 */
public final class WorkspaceDelta {

	private final Set<String> paths;
	private final Map<String, byte[]> before;
	private final Map<String, byte[]> after;

	WorkspaceDelta(Set<String> paths, Map<String, byte[]> before, Map<String, byte[]> after) {
		this.paths = paths;
		this.before = before;
		this.after = after;
	}

	public boolean isEmpty() {
		return paths.isEmpty();
	}

	/** The number of files changed. */
	public int size() {
		return paths.size();
	}

	/** Reverse the change: put every changed file back to its pre-command content (deleting the ones the
	 *  command created). */
	public void restoreBefore(Path root) throws IOException {
		apply(root, before);
	}

	/** Re-apply the change: put every changed file back to its post-command content (deleting the ones the
	 *  command had removed). */
	public void restoreAfter(Path root) throws IOException {
		apply(root, after);
	}

	private void apply(Path root, Map<String, byte[]> state) throws IOException {
		for (String path : paths) {
			Path file = root.resolve(path);
			byte[] content = state.get(path);
			if (content == null) {
				Files.deleteIfExists(file);
				pruneEmptyParents(root, file.getParent());
			} else {
				if (file.getParent() != null) {
					Files.createDirectories(file.getParent());
				}
				Files.write(file, content);
			}
		}
	}

	/** Remove now-empty directories the delete left behind, up to (but not including) the project root. */
	private static void pruneEmptyParents(Path root, Path dir) throws IOException {
		while (dir != null && dir.startsWith(root) && !dir.equals(root) && Files.isDirectory(dir)) {
			try (Stream<Path> children = Files.list(dir)) {
				if (children.findAny().isPresent()) {
					return;
				}
			}
			Files.delete(dir);
			dir = dir.getParent();
		}
	}
}
