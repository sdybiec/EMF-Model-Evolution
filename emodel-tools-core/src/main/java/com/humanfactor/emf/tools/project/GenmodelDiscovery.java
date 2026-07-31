package com.humanfactor.emf.tools.project;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Finds the {@code .genmodel} files a project's model code should be generated from — the JDK-only input
 * to the <b>Generate Model Code</b> action (the native-PDE / IDE equivalent of {@code mvn
 * emodel:generate-all}, which does not run without a pom). No EMF or Eclipse dependency: it only locates
 * the genmodels; the caller (the Eclipse UI bundle) runs the EMF generator on them.
 *
 * <p>It scans the model directories the project's {@link EModelSettings} declare: the living
 * {@code modelDirectory} (the tip's genmodel) and, for a living/legacy split, the sibling
 * {@code legacyModelDirectory} (the frozen versions' genmodels, whose own {@code modelDirectory} routes
 * their generated code into the legacy project). When settings are absent or name nothing, it falls back to
 * the conventional {@code model/} and {@code src/main/resources/model/} folders, and finally a whole-project
 * scan — so a hand-made or freshly-adopted project still works. Build output ({@code target/}, {@code bin/})
 * and IDE metadata are skipped.
 */
public final class GenmodelDiscovery {

	private static final String GENMODEL_SUFFIX = ".genmodel";

	private GenmodelDiscovery() {
	}

	/**
	 * The {@code .genmodel} files under {@code projectRoot} to generate from, resolved via {@code settings}
	 * (may be null/empty — conventional locations and then a whole-tree scan are used as fallbacks).
	 * Returns absolute, de-duplicated paths in a stable (sorted) order.
	 */
	public static List<Path> findGenmodels(Path projectRoot, EModelSettings settings) throws IOException {
		if (projectRoot == null || !Files.isDirectory(projectRoot)) {
			return new ArrayList<Path>();
		}
		Set<Path> dirs = new LinkedHashSet<Path>();
		if (settings != null) {
			addDir(dirs, projectRoot, settings.get(EModelSettings.MODEL_DIRECTORY));
			addDir(dirs, projectRoot, settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY));
		}
		if (dirs.isEmpty()) {
			addDir(dirs, projectRoot, "model");
			addDir(dirs, projectRoot, "src/main/resources/model");
		}

		Set<Path> genmodels = new LinkedHashSet<Path>();
		for (Path dir : dirs) {
			collect(dir, genmodels);
		}
		// Last resort: nothing found in the declared/conventional dirs — scan the whole project (a hand-made
		// layout, an odd model dir). Skips build output + IDE metadata so it stays fast and clean.
		if (genmodels.isEmpty()) {
			collect(projectRoot, genmodels);
		}

		List<Path> sorted = new ArrayList<Path>(genmodels);
		sorted.sort(null);
		return sorted;
	}

	private static void addDir(Set<Path> dirs, Path projectRoot, String relative) {
		if (relative == null || relative.trim().isEmpty()) {
			return;
		}
		Path dir = projectRoot.resolve(relative.trim()).normalize();
		if (Files.isDirectory(dir)) {
			dirs.add(dir);
		}
	}

	/** Walks {@code dir} for {@code *.genmodel}, skipping build output ({@code target}/{@code bin}) and metadata. */
	private static void collect(Path dir, Set<Path> into) throws IOException {
		if (!Files.isDirectory(dir)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(dir)) {
			for (Path p : (Iterable<Path>) walk::iterator) {
				if (Files.isRegularFile(p) && p.getFileName().toString().endsWith(GENMODEL_SUFFIX) && !isExcluded(p)) {
					into.add(p.toAbsolutePath().normalize());
				}
			}
		}
	}

	/** Whether any path segment is build output or IDE metadata (so generated/stale copies are not picked up). */
	private static boolean isExcluded(Path path) {
		for (Path segment : path) {
			String name = segment.toString();
			if (name.equals("target") || name.equals("bin") || name.equals(".git") || name.equals(".settings")
					|| name.equals(".metadata")) {
				return true;
			}
		}
		return false;
	}
}
