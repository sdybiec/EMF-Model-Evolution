package com.humanfactor.emf.tools.render;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Renders a bundle's {@code META-INF/MANIFEST.MF} managed headers from a {@link ManifestModel} — the manifest
 * analogue of {@link PluginXmlRenderer} / {@link BuildPropertiesRenderer}. All MANIFEST string manipulation
 * lives here; {@link ManifestEngine} is a thin file-I/O adapter over it.
 *
 * <p>{@link #reconcile} folds the model's managed headers into an existing manifest <em>additively</em> —
 * unioning {@code Require-Bundle} / {@code Export-Package} entries (matched by symbolic name / package name,
 * ignoring any version range or directive) and raising {@code Bundle-RequiredExecutionEnvironment} to a floor
 * — while preserving every developer-owned header and line. Continuation folding follows the manifest
 * convention (one entry per physical line, continued with a leading space). {@link #removeExports} clears
 * stale exports (and their sub-packages) after their code is deleted. Idempotent; JDK-only, no OSGi/PDE
 * dependency (which would reflow the whole file).
 */
public final class ManifestRenderer {

	private static final String REQUIRE_BUNDLE = "Require-Bundle";
	private static final String EXPORT_PACKAGE = "Export-Package";
	private static final String BREE = "Bundle-RequiredExecutionEnvironment";

	private ManifestRenderer() {
	}

	/** The outcome of a {@link #reconcile}: the new content plus what the model added / raised. */
	public static final class Reconciliation {
		private final String content;
		private final List<String> addedRequireBundle;
		private final List<String> addedExportPackage;
		private final boolean executionEnvironmentRaised;

		Reconciliation(String content, List<String> addedRequireBundle, List<String> addedExportPackage,
				boolean executionEnvironmentRaised) {
			this.content = content;
			this.addedRequireBundle = addedRequireBundle;
			this.addedExportPackage = addedExportPackage;
			this.executionEnvironmentRaised = executionEnvironmentRaised;
		}

		public String content() {
			return content;
		}

		public List<String> addedRequireBundle() {
			return addedRequireBundle;
		}

		public List<String> addedExportPackage() {
			return addedExportPackage;
		}

		public boolean executionEnvironmentRaised() {
			return executionEnvironmentRaised;
		}

		public boolean isChanged() {
			return !addedRequireBundle.isEmpty() || !addedExportPackage.isEmpty() || executionEnvironmentRaised;
		}
	}

	/** The outcome of a {@link #removeExports}: the new content plus the package names removed. */
	public static final class Removal {
		private final String content;
		private final List<String> removed;

		Removal(String content, List<String> removed) {
			this.content = content;
			this.removed = removed;
		}

		public String content() {
			return content;
		}

		public List<String> removed() {
			return removed;
		}

		public boolean isChanged() {
			return !removed.isEmpty();
		}
	}

	/**
	 * Folds the model's managed headers into {@code content}: unions {@code Require-Bundle} / {@code
	 * Export-Package} and raises the execution-environment floor, preserving everything else. Returns the
	 * (possibly unchanged) content and what was added / raised.
	 */
	public static Reconciliation reconcile(String content, ManifestModel model) {
		String working = content;
		List<String> addedRb = new ArrayList<String>();
		List<String> addedEp = new ArrayList<String>();
		if (!model.requireBundle().isEmpty()) {
			working = mergeListHeader(working, REQUIRE_BUNDLE, model.requireBundle(), addedRb);
		}
		if (!model.exportPackage().isEmpty()) {
			working = mergeListHeader(working, EXPORT_PACKAGE, model.exportPackage(), addedEp);
		}
		boolean raised = false;
		String floor = model.minimumExecutionEnvironment();
		if (floor != null && !floor.trim().isEmpty()) {
			String next = raiseExecutionEnvironment(working, floor.trim());
			if (next != null) {
				working = next;
				raised = true;
			}
		}
		return new Reconciliation(working, addedRb, addedEp, raised);
	}

	/** The value of a manifest {@code header} (continuation lines unfolded, value trimmed), or {@code null} when absent. */
	public static String header(String content, String name) {
		if (content == null || name == null || name.isEmpty()) {
			return null;
		}
		List<String> lines = splitLines(content);
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).regionMatches(true, 0, name + ":", 0, name.length() + 1)) {
				StringBuilder value = new StringBuilder(lines.get(i).substring(lines.get(i).indexOf(':') + 1));
				int end = i + 1;
				while (end < lines.size() && lines.get(end).startsWith(" ")) {
					value.append(lines.get(end).substring(1));
					end++;
				}
				return value.toString().trim();
			}
		}
		return null;
	}

	/**
	 * Removes {@code packages} and their sub-packages from {@code content}'s {@code Export-Package} (matched by
	 * name, ignoring version attributes/directives), dropping the header when it becomes empty and preserving the
	 * rest. Returns the (possibly unchanged) content and the package names removed.
	 */
	public static Removal removeExports(String content, List<String> packages) {
		List<String> removed = new ArrayList<String>();
		if (packages == null || packages.isEmpty()) {
			return new Removal(content, removed);
		}
		String nl = newline(content);
		List<String> lines = splitLines(content);
		int start = headerStart(lines, EXPORT_PACKAGE);
		if (start < 0) {
			return new Removal(content, removed);
		}
		StringBuilder value = new StringBuilder(lines.get(start).substring(lines.get(start).indexOf(':') + 1));
		int end = start + 1;
		while (end < lines.size() && lines.get(end).startsWith(" ")) {
			value.append(lines.get(end).substring(1));
			end++;
		}
		Set<String> toRemove = new LinkedHashSet<String>(packages);
		List<String> kept = new ArrayList<String>();
		for (String entry : parseEntries(value.toString())) {
			String name = symbolicName(entry);
			if (matchesOrIsSubpackage(name, toRemove)) {
				removed.add(name);
			} else {
				kept.add(entry);
			}
		}
		if (removed.isEmpty()) {
			return new Removal(content, removed);
		}
		List<String> out = new ArrayList<String>(lines.subList(0, start));
		if (!kept.isEmpty()) {
			out.addAll(foldHeader(EXPORT_PACKAGE, kept));
		}
		out.addAll(lines.subList(end, lines.size()));
		return new Removal(String.join(nl, out), removed);
	}

	// --- header operations -----------------------------------------------------------------------------

	/** Unions {@code entries} into {@code content}'s {@code header} (creating it if absent), collecting the additions. */
	private static String mergeListHeader(String content, String header, List<String> entries, List<String> added) {
		String nl = newline(content);
		List<String> lines = splitLines(content);
		int start = headerStart(lines, header);

		List<String> existing = new ArrayList<String>();
		int end = start;
		if (start >= 0) {
			StringBuilder value = new StringBuilder(lines.get(start).substring(lines.get(start).indexOf(':') + 1));
			end = start + 1;
			while (end < lines.size() && lines.get(end).startsWith(" ")) {
				value.append(lines.get(end).substring(1));
				end++;
			}
			existing.addAll(parseEntries(value.toString()));
		}

		Set<String> present = new LinkedHashSet<String>();
		for (String entry : existing) {
			present.add(symbolicName(entry));
		}
		for (String candidate : entries) {
			String name = candidate == null ? "" : candidate.trim();
			if (!name.isEmpty() && present.add(name)) {
				existing.add(name);
				added.add(name);
			}
		}
		if (added.isEmpty()) {
			return content;
		}

		List<String> folded = foldHeader(header, existing);
		List<String> out = new ArrayList<String>();
		if (start >= 0) {
			out.addAll(lines.subList(0, start));
			out.addAll(folded);
			out.addAll(lines.subList(end, lines.size()));
		} else {
			// Append into the main section: drop trailing blank lines, add the header, keep one final newline.
			int last = lines.size();
			while (last > 0 && lines.get(last - 1).isEmpty()) {
				last--;
			}
			out.addAll(lines.subList(0, last));
			out.addAll(folded);
			out.add("");
		}
		return String.join(nl, out);
	}

	/**
	 * Raises the {@code Bundle-RequiredExecutionEnvironment} to at least {@code floor}, adding the header when
	 * absent. Returns the new content, or {@code null} when the current EE already meets the floor (no change).
	 */
	private static String raiseExecutionEnvironment(String content, String floor) {
		int floorFeature = eeFeatureVersion(floor);
		String current = header(content, BREE);
		if (current != null && !current.isEmpty()) {
			int currentMax = -1;
			for (String ee : current.split(",")) {
				currentMax = Math.max(currentMax, eeFeatureVersion(ee.trim()));
			}
			if (floorFeature >= 0 && currentMax >= floorFeature) {
				return null; // already at or above the floor
			}
		}
		return setSingleLineHeader(content, BREE, floor);
	}

	/** Sets {@code name: value} as a single physical line, replacing any existing header (+ continuations). */
	private static String setSingleLineHeader(String content, String name, String value) {
		String nl = newline(content);
		List<String> lines = splitLines(content);
		int start = headerStart(lines, name);
		List<String> out = new ArrayList<String>();
		if (start >= 0) {
			int end = start + 1;
			while (end < lines.size() && lines.get(end).startsWith(" ")) {
				end++;
			}
			out.addAll(lines.subList(0, start));
			out.add(name + ": " + value);
			out.addAll(lines.subList(end, lines.size()));
		} else {
			int last = lines.size();
			while (last > 0 && lines.get(last - 1).isEmpty()) {
				last--;
			}
			out.addAll(lines.subList(0, last));
			out.add(name + ": " + value);
			out.add("");
		}
		return String.join(nl, out);
	}

	// --- parsing / rendering helpers -------------------------------------------------------------------

	private static List<String> splitLines(String content) {
		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}
		return lines;
	}

	private static String newline(String content) {
		return content.contains("\r\n") ? "\r\n" : "\n";
	}

	private static int headerStart(List<String> lines, String name) {
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).regionMatches(true, 0, name + ":", 0, name.length() + 1)) {
				return i;
			}
		}
		return -1;
	}

	/** Splits a header value into entries on commas that are not inside a quoted version range. */
	private static List<String> parseEntries(String value) {
		List<String> entries = new ArrayList<String>();
		StringBuilder current = new StringBuilder();
		boolean inQuote = false;
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if (c == '"') {
				inQuote = !inQuote;
			}
			if (c == ',' && !inQuote) {
				addTrimmed(entries, current);
			} else {
				current.append(c);
			}
		}
		addTrimmed(entries, current);
		return entries;
	}

	private static void addTrimmed(List<String> entries, StringBuilder current) {
		String entry = current.toString().trim();
		if (!entry.isEmpty()) {
			entries.add(entry);
		}
		current.setLength(0);
	}

	/** True when {@code name} equals one of {@code targets} or is a sub-package of one ({@code target.}…). */
	private static boolean matchesOrIsSubpackage(String name, Set<String> targets) {
		if (targets.contains(name)) {
			return true;
		}
		for (String target : targets) {
			if (name.startsWith(target + ".")) {
				return true;
			}
		}
		return false;
	}

	/** The bundle symbolic name / package name of an entry — the text before the first {@code ;}. */
	private static String symbolicName(String entry) {
		int semi = entry.indexOf(';');
		return (semi < 0 ? entry : entry.substring(0, semi)).trim();
	}

	/** Renders {@code header} with one entry per line, per the manifest continuation convention. */
	private static List<String> foldHeader(String header, List<String> entries) {
		List<String> lines = new ArrayList<String>();
		for (int i = 0; i < entries.size(); i++) {
			String comma = i < entries.size() - 1 ? "," : "";
			lines.add((i == 0 ? header + ": " : " ") + entries.get(i) + comma);
		}
		return lines;
	}

	/**
	 * The feature version of an execution-environment name — {@code JavaSE-17}=17, {@code JavaSE-1.8}=8, {@code
	 * J2SE-1.5}=5, {@code OSGi/Minimum-1.2}=2 — reading the number after the last {@code -} and folding a {@code
	 * 1.x} form to {@code x}. {@code -1} when unparseable.
	 */
	private static int eeFeatureVersion(String ee) {
		if (ee == null) {
			return -1;
		}
		int dash = ee.lastIndexOf('-');
		String v = (dash < 0 ? ee : ee.substring(dash + 1)).trim();
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d+)(?:\\.(\\d+))?").matcher(v);
		if (!m.find()) {
			return -1;
		}
		int major = Integer.parseInt(m.group(1));
		if (major == 1 && m.group(2) != null) {
			return Integer.parseInt(m.group(2)); // 1.8 -> 8, 1.5 -> 5
		}
		return major; // 17 -> 17, 11 -> 11, 9 -> 9
	}
}
