package com.humanfactor.emf.tools.engine;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Checks a model lineage's structural integrity from the files alone — the same invariants the
 * corpus's {@code LibraryLineageInvariantsTest} asserts at runtime, but usable in any project as a
 * build gate:
 * <ul>
 *   <li>every version carries a unique nsURI, and that nsURI ends in the version it declares;
 *   <li>every migrator joins two <em>present</em>, <em>distinct</em> lineage versions and increases
 *       the version (source &lt; target);
 *   <li>the step graph has exactly one terminal (a version with no outgoing migrator), no cycles,
 *       and every version reaches that terminal.
 * </ul>
 * Migrator edges are read from the migrator package by {@link MigratorFileRefs}. JDK-only.
 */
public final class LineageIntegrityEngine {

	private LineageIntegrityEngine() {
	}

	/** One integrity problem: a category slug and a human-readable message. */
	public static final class Violation {
		private final String category;
		private final String message;

		Violation(String category, String message) {
			this.category = category;
			this.message = message;
		}

		public String getCategory() {
			return category;
		}

		public String getMessage() {
			return message;
		}
	}

	public static final class Report {
		private final List<Violation> violations;
		private final int versionCount;
		private final int stepCount;

		Report(List<Violation> violations, int versionCount, int stepCount) {
			this.violations = violations;
			this.versionCount = versionCount;
			this.stepCount = stepCount;
		}

		public List<Violation> getViolations() {
			return violations;
		}

		public int getVersionCount() {
			return versionCount;
		}

		public int getStepCount() {
			return stepCount;
		}

		public boolean isClean() {
			return violations.isEmpty();
		}
	}

	/** As {@link #analyze(List, List, String, Path, String)} with no baseline exemption. */
	public static Report analyze(List<Version> versions, List<Path> orderedEcores, String basePackage,
			Path outputDirectory) throws ScaffoldException, IOException {
		return analyze(versions, orderedEcores, basePackage, outputDirectory, null);
	}

	/**
	 * @param versions        the lineage versions, oldest-first, parallel to {@code orderedEcores}.
	 * @param orderedEcores   each version's {@code .ecore} (its root nsURI is read).
	 * @param basePackage     the Java base package (locates the {@code .migrator} package).
	 * @param outputDirectory the Java source root the migrators live under.
	 * @param baselineNsUri   a nsURI exempt from the "ends in its version" rule — a brown-field
	 *                        baseline (Strategy A) keeps its original, possibly version-free nsURI
	 *                        while being declared as a version; {@code null} exempts nothing.
	 */
	public static Report analyze(List<Version> versions, List<Path> orderedEcores, String basePackage,
			Path outputDirectory, String baselineNsUri) throws ScaffoldException, IOException {
		if (versions == null || orderedEcores == null || versions.size() != orderedEcores.size()) {
			throw new ScaffoldException("versions and ecores must be non-null and the same length");
		}
		List<Violation> violations = new ArrayList<Violation>();

		// version <-> nsURI, checking uniqueness and version-consistency.
		Map<String, Version> versionByNsUri = new LinkedHashMap<String, Version>();
		Map<String, String> nsUriByVersion = new LinkedHashMap<String, String>();
		for (int i = 0; i < versions.size(); i++) {
			Version version = versions.get(i);
			String nsUri = readNsUri(orderedEcores.get(i));
			if (nsUri == null || nsUri.isEmpty()) {
				violations.add(new Violation("missing-nsuri", "version " + version + " has no nsURI in "
						+ orderedEcores.get(i)));
				continue;
			}
			if (!lastSegment(nsUri).equals(version.toString()) && !nsUri.equals(baselineNsUri)) {
				violations.add(new Violation("nsuri-version-mismatch",
						"nsURI '" + nsUri + "' does not end in the version it declares (" + version + ")"));
			}
			if (versionByNsUri.containsKey(nsUri)) {
				violations.add(new Violation("duplicate-nsuri", "two versions share nsURI '" + nsUri + "': "
						+ versionByNsUri.get(nsUri) + " and " + version));
			} else {
				versionByNsUri.put(nsUri, version);
			}
			nsUriByVersion.put(version.toString(), nsUri);
		}

		// migrator edges: source nsURI -> target nsURI.
		Map<String, String> edges = new LinkedHashMap<String, String>();
		Path migratorDir = outputDirectory.resolve((basePackage + ".migrator").replace('.', '/'));
		int stepCount = 0;
		if (Files.isDirectory(migratorDir)) {
			try (DirectoryStream<Path> migrators = Files.newDirectoryStream(migratorDir, "*.java")) {
				for (Path migrator : migrators) {
					String src = new String(Files.readAllBytes(migrator), StandardCharsets.UTF_8);
					String source = MigratorFileRefs.sourceNsUri(src);
					String target = MigratorFileRefs.targetNsUri(src);
					if (source == null || target == null) {
						continue;
					}
					stepCount++;
					Version sourceVersion = versionByNsUri.get(source);
					Version targetVersion = versionByNsUri.get(target);
					if (sourceVersion == null) {
						violations.add(new Violation("orphan-migrator",
								migrator.getFileName() + ": source nsURI is not a lineage version: " + source));
					}
					if (targetVersion == null) {
						violations.add(new Violation("orphan-migrator",
								migrator.getFileName() + ": target nsURI is not a lineage version: " + target));
					}
					if (source.equals(target)) {
						violations.add(new Violation("self-migrator",
								migrator.getFileName() + ": maps a version to itself (" + source + ")"));
					} else if (sourceVersion != null && targetVersion != null
							&& targetVersion.compareTo(sourceVersion) <= 0) {
						violations.add(new Violation("non-increasing-step", migrator.getFileName()
								+ ": does not increase the version (" + sourceVersion + " -> " + targetVersion + ")"));
					}
					if (sourceVersion != null && targetVersion != null && !source.equals(target)) {
						edges.put(source, target);
					}
				}
			}
		}

		// Terminal(s): version nsURIs that are never a migrator source.
		Set<String> terminals = new HashSet<String>(versionByNsUri.keySet());
		terminals.removeAll(edges.keySet());
		if (versionByNsUri.size() >= 2) {
			if (terminals.isEmpty()) {
				violations.add(new Violation("no-terminal",
						"no terminal version — every version has an outgoing migrator (a cycle?)"));
			} else if (terminals.size() > 1) {
				List<String> labels = new ArrayList<String>();
				for (String t : terminals) {
					labels.add(versionByNsUri.get(t).toString());
				}
				java.util.Collections.sort(labels);
				violations.add(new Violation("multiple-terminals",
						"expected exactly one terminal version; found " + labels));
			} else {
				// Exactly one terminal — every version must reach it without cycling.
				String terminal = terminals.iterator().next();
				for (String start : versionByNsUri.keySet()) {
					String reason = pathToTerminal(start, terminal, edges);
					if (reason != null) {
						violations.add(new Violation("unreachable-terminal",
								"version " + versionByNsUri.get(start) + " " + reason));
					}
				}
			}
		}

		return new Report(violations, versionByNsUri.size(), stepCount);
	}

	/** Follows outgoing edges from {@code start} to {@code terminal}; returns a problem message or null. */
	private static String pathToTerminal(String start, String terminal, Map<String, String> edges) {
		Set<String> visited = new HashSet<String>();
		String current = start;
		while (!current.equals(terminal)) {
			if (!visited.add(current)) {
				return "is in a migrator cycle";
			}
			String next = edges.get(current);
			if (next == null) {
				return "has no path to the terminal";
			}
			current = next;
		}
		return null;
	}

	private static String readNsUri(Path ecore) throws ScaffoldException, IOException {
		if (ecore == null || !Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			return factory.newDocumentBuilder()
					.parse(new ByteArrayInputStream(Files.readAllBytes(ecore)))
					.getDocumentElement().getAttribute("nsURI");
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new ScaffoldException("could not parse Ecore " + ecore + ": " + e.getMessage());
		}
	}

	private static String lastSegment(String nsUri) {
		String trimmed = nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
		int slash = trimmed.lastIndexOf('/');
		return slash >= 0 ? trimmed.substring(slash + 1) : trimmed;
	}
}
