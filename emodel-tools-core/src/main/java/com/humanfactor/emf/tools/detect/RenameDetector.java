package com.humanfactor.emf.tools.detect;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Detects the classes and features renamed between two Ecore versions, so a migrator can
 * <em>declare</em> the renames instead of the developer hand-coding them (see
 * {@link MigratorSpec#addFeatureRename} and the copier's declared rename map).
 *
 * <p>Implementations are discovered by name via {@link ServiceLoader}, so a heavier strategy can be
 * dropped onto the classpath without a hard dependency:
 * <ul>
 *   <li><b>{@code heuristic}</b> — the built-in DOM diff's conservative, exact-signature 1:1
 *       pairing ({@link HeuristicRenameDetector}). Always available; no extra dependency.
 *   <li><b>{@code compare}</b> — an EMF Compare proximity matcher (in {@code emodel-tools-compare}),
 *       which pairs renamed-and-retyped members the exact heuristic misses. Available only when that
 *       module is on the classpath.
 *   <li><b>{@code all}</b> — runs every registered detector and unions the results
 *       ({@link MergingRenameDetector}); the most thorough option.
 * </ul>
 * The two strategies are complementary — each catches renames the other misses — so the selector
 * lets a developer pick one, or {@code all} to run both.
 */
public interface RenameDetector {

	/** The selector name, e.g. {@code "heuristic"} or {@code "compare"}. */
	String name();

	/** The class and feature renames between the two Ecores. */
	DetectedRenames detect(Path sourceEcore, Path targetEcore) throws ScaffoldException, IOException;

	/**
	 * Loads the detector whose {@link #name()} equals {@code name} (case-insensitive) from the
	 * classpath via {@link ServiceLoader}.
	 *
	 * @throws ScaffoldException if no registered detector matches, listing the available names.
	 */
	static RenameDetector forName(String name) throws ScaffoldException {
		String wanted = (name == null || name.trim().isEmpty()) ? "heuristic" : name.trim().toLowerCase();

		// "all" (aka merge/both): run every registered detector and union their results.
		if (wanted.equals("all") || wanted.equals("merge") || wanted.equals("both")) {
			List<RenameDetector> detectors = new ArrayList<RenameDetector>();
			for (RenameDetector detector : ServiceLoader.load(RenameDetector.class,
					RenameDetector.class.getClassLoader())) {
				detectors.add(detector);
			}
			if (detectors.isEmpty()) {
				throw new ScaffoldException("no rename detectors on the classpath to merge");
			}
			return new MergingRenameDetector(detectors);
		}

		StringBuilder available = new StringBuilder();
		for (RenameDetector detector : ServiceLoader.load(RenameDetector.class,
				RenameDetector.class.getClassLoader())) {
			if (detector.name().equalsIgnoreCase(wanted)) {
				return detector;
			}
			if (available.length() > 0) {
				available.append(", ");
			}
			available.append(detector.name());
		}
		throw new ScaffoldException("no rename detector named '" + wanted + "' on the classpath; available: "
				+ (available.length() == 0 ? "(none)" : available) + ", all"
				+ (wanted.equals("compare") ? " — the compare detector needs the emodel-tools-compare module "
						+ "(build with -Pemf-compare)" : ""));
	}

	/**
	 * The names of the rename detectors registered on the classpath (always includes
	 * {@code "heuristic"}; includes {@code "compare"} only when {@code emodel-tools-compare} — i.e.
	 * EMF Compare — is present). The Eclipse migrator wizard uses this to enable the {@code compare}
	 * option only when it can actually run.
	 */
	static List<String> availableNames() {
		List<String> names = new ArrayList<String>();
		for (RenameDetector detector : ServiceLoader.load(RenameDetector.class,
				RenameDetector.class.getClassLoader())) {
			names.add(detector.name());
		}
		return names;
	}
}
