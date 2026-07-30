package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps a PDE plug-in's {@code META-INF/MANIFEST.MF} {@code Require-Bundle} in step with the framework
 * bundles the generated code needs. Cambium's generated copier and evolution builder import framework
 * packages ({@code com.humanfactor.emf.emodel}, {@code …evolutionbuilder}, {@code …evolutionbuilder
 * .projectmap}); in a PDE bundle those are resolved through {@code Require-Bundle}, so without them the
 * generated classes do not compile.
 *
 * <p>No-op when there is no {@code MANIFEST.MF} (a Maven project declares dependencies in its pom). Edits
 * are textual, idempotent (matched by bundle symbolic name, ignoring any version range / directives), and
 * minimal — only the {@code Require-Bundle} header is rewritten, folded per the manifest continuation
 * rules; the rest of the file is preserved. JDK-only, no OSGi/PDE dependency.
 */
public final class ManifestEngine {

	private static final String HEADER = "Require-Bundle";

	private ManifestEngine() {
	}

	/** What {@link #ensureRequireBundle} did — for reporting. */
	public static final class Result {
		private final boolean present;
		private final List<String> added;

		Result(boolean present, List<String> added) {
			this.present = present;
			this.added = added;
		}

		/** True when a {@code MANIFEST.MF} existed (i.e. a PDE project). */
		public boolean isPresent() {
			return present;
		}

		/** The bundle symbolic names newly added to {@code Require-Bundle}. */
		public List<String> getAdded() {
			return added;
		}

		public boolean isChanged() {
			return !added.isEmpty();
		}
	}

	/**
	 * Ensures each of {@code bundleSymbolicNames} appears in the {@code Require-Bundle} of {@code manifest},
	 * adding only the missing ones (idempotent — an existing entry with a version range or directives
	 * still counts). Returns {@code present=false} without writing when {@code manifest} does not exist.
	 */
	/**
	 * The value of a manifest {@code header} (continuation lines unfolded, value trimmed), or {@code null}
	 * when the manifest or header is absent. JDK-only; no {@code java.util.jar.Manifest} (which would reflow
	 * the whole file).
	 */
	public static String header(Path manifest, String name) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest) || name == null || name.isEmpty()) {
			return null;
		}
		List<String> lines = new ArrayList<String>();
		for (String line : new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8).split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}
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

	private static final String BREE_HEADER = "Bundle-RequiredExecutionEnvironment";

	/**
	 * Raises a bundle's {@code Bundle-RequiredExecutionEnvironment} to at least {@code minimumEe} (e.g. {@code
	 * JavaSE-17}), so a plug-in that requires a JavaSE-17 framework bundle does not draw PDE's "execution
	 * environment is lower than one of the plug-in's dependencies". Adds the header when absent. Compares by
	 * feature version — {@code J2SE-1.5}=5, {@code JavaSE-1.8}=8, {@code JavaSE-17}=17 — and takes the highest
	 * of a comma-separated alternatives list; a no-op when the current EE already meets the floor. No-op when
	 * the manifest is absent (a Maven project) or {@code minimumEe} is blank. Returns {@code true} if it wrote.
	 */
	public static boolean ensureMinimumExecutionEnvironment(Path manifest, String minimumEe) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest) || minimumEe == null || minimumEe.trim().isEmpty()) {
			return false;
		}
		String floor = minimumEe.trim();
		int floorFeature = eeFeatureVersion(floor);
		String current = header(manifest, BREE_HEADER);
		if (current != null && !current.isEmpty()) {
			int currentMax = -1;
			for (String ee : current.split(",")) {
				currentMax = Math.max(currentMax, eeFeatureVersion(ee.trim()));
			}
			if (floorFeature >= 0 && currentMax >= floorFeature) {
				return false; // already at or above the floor
			}
		}
		return setSingleLineHeader(manifest, BREE_HEADER, floor);
	}

	/**
	 * The feature version of an execution-environment name — {@code JavaSE-17}=17, {@code JavaSE-1.8}=8,
	 * {@code J2SE-1.5}=5, {@code OSGi/Minimum-1.2}=2 — reading the number after the last {@code -} and folding
	 * a {@code 1.x} form to {@code x}. {@code -1} when unparseable (so an unknown EE is treated as below any floor).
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

	/** Sets {@code name: value} as a single physical line, replacing any existing header (+ continuations). */
	private static boolean setSingleLineHeader(Path manifest, String name, String value) throws IOException {
		String content = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
		String nl = content.contains("\r\n") ? "\r\n" : "\n";
		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}
		int start = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).regionMatches(true, 0, name + ":", 0, name.length() + 1)) {
				start = i;
				break;
			}
		}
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
		Files.write(manifest, String.join(nl, out).getBytes(StandardCharsets.UTF_8));
		return true;
	}

	public static Result ensureRequireBundle(Path manifest, List<String> bundleSymbolicNames) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest)) {
			return new Result(false, new ArrayList<String>());
		}
		String content = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
		String nl = content.contains("\r\n") ? "\r\n" : "\n";

		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}

		int start = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).regionMatches(true, 0, HEADER + ":", 0, HEADER.length() + 1)) {
				start = i;
				break;
			}
		}

		List<String> entries = new ArrayList<String>();
		int end = start; // exclusive upper bound of the header's physical lines, set below
		if (start >= 0) {
			StringBuilder value = new StringBuilder(lines.get(start).substring(lines.get(start).indexOf(':') + 1));
			end = start + 1;
			while (end < lines.size() && lines.get(end).startsWith(" ")) {
				value.append(lines.get(end).substring(1));
				end++;
			}
			entries.addAll(parseEntries(value.toString()));
		}

		Set<String> present = new LinkedHashSet<String>();
		for (String entry : entries) {
			present.add(symbolicName(entry));
		}
		List<String> added = new ArrayList<String>();
		for (String bsn : bundleSymbolicNames) {
			String name = bsn == null ? "" : bsn.trim();
			if (!name.isEmpty() && present.add(name)) {
				entries.add(name);
				added.add(name);
			}
		}
		if (added.isEmpty()) {
			return new Result(true, added);
		}

		List<String> header = foldHeader(HEADER, entries);
		List<String> out = new ArrayList<String>();
		if (start >= 0) {
			out.addAll(lines.subList(0, start));
			out.addAll(header);
			out.addAll(lines.subList(end, lines.size()));
		} else {
			// Append into the main section: drop trailing blank lines, add the header, keep one final newline.
			int last = lines.size();
			while (last > 0 && lines.get(last - 1).isEmpty()) {
				last--;
			}
			out.addAll(lines.subList(0, last));
			out.addAll(header);
			out.add("");
		}
		Files.write(manifest, String.join(nl, out).getBytes(StandardCharsets.UTF_8));
		return new Result(true, added);
	}

	/**
	 * Ensures each of {@code packages} appears in the {@code Export-Package} of {@code manifest}, adding only
	 * the missing ones (idempotent — matched by package name, ignoring any version attributes/directives).
	 * Returns {@code present=false} without writing when {@code manifest} does not exist. Used after a split
	 * fills a module with generated code, so a dependent bundle (e.g. the migration copier requiring the
	 * legacy bundle) sees the frozen types as API rather than drawing an access restriction.
	 */
	public static Result ensureExportPackage(Path manifest, List<String> packages) throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest)) {
			return new Result(false, new ArrayList<String>());
		}
		if (packages == null || packages.isEmpty()) {
			return new Result(true, new ArrayList<String>());
		}
		String content = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
		String nl = content.contains("\r\n") ? "\r\n" : "\n";

		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}

		int start = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).regionMatches(true, 0, EXPORT_HEADER + ":", 0, EXPORT_HEADER.length() + 1)) {
				start = i;
				break;
			}
		}

		List<String> entries = new ArrayList<String>();
		int end = start;
		if (start >= 0) {
			StringBuilder value = new StringBuilder(lines.get(start).substring(lines.get(start).indexOf(':') + 1));
			end = start + 1;
			while (end < lines.size() && lines.get(end).startsWith(" ")) {
				value.append(lines.get(end).substring(1));
				end++;
			}
			entries.addAll(parseEntries(value.toString()));
		}

		Set<String> present = new LinkedHashSet<String>();
		for (String entry : entries) {
			present.add(symbolicName(entry));
		}
		List<String> added = new ArrayList<String>();
		for (String pkg : packages) {
			String name = pkg == null ? "" : pkg.trim();
			if (!name.isEmpty() && present.add(name)) {
				entries.add(name);
				added.add(name);
			}
		}
		if (added.isEmpty()) {
			return new Result(true, added);
		}

		List<String> header = foldHeader(EXPORT_HEADER, entries);
		List<String> out = new ArrayList<String>();
		if (start >= 0) {
			out.addAll(lines.subList(0, start));
			out.addAll(header);
			out.addAll(lines.subList(end, lines.size()));
		} else {
			int last = lines.size();
			while (last > 0 && lines.get(last - 1).isEmpty()) {
				last--;
			}
			out.addAll(lines.subList(0, last));
			out.addAll(header);
			out.add("");
		}
		Files.write(manifest, String.join(nl, out).getBytes(StandardCharsets.UTF_8));
		return new Result(true, added);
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

	/** The bundle symbolic name of an entry — the text before the first {@code ;} directive/attribute. */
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

	private static final String EXPORT_HEADER = "Export-Package";

	/**
	 * Removes {@code packages} <em>and their sub-packages</em> from a manifest's {@code Export-Package} (matched
	 * by package name, ignoring any version attributes/directives), dropping the header entirely when it becomes
	 * empty and preserving every other exported package + the rest of the file. Returns the package names
	 * actually removed. No-op (empty list, no write) when the manifest or the header is absent — clears stale
	 * exports after the exported packages' code has been deleted (e.g. a preserve split moving a generated
	 * package subtree out of the living bundle: deleting {@code foo.bar} deletes {@code foo.bar.impl} /
	 * {@code foo.bar.util} too, so their exports must go with it).
	 */
	public static List<String> removeExportedPackages(Path manifest, List<String> packages) throws IOException {
		List<String> removed = new ArrayList<String>();
		if (manifest == null || !Files.isRegularFile(manifest) || packages == null || packages.isEmpty()) {
			return removed;
		}
		String content = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
		String nl = content.contains("\r\n") ? "\r\n" : "\n";
		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}
		int start = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).regionMatches(true, 0, EXPORT_HEADER + ":", 0, EXPORT_HEADER.length() + 1)) {
				start = i;
				break;
			}
		}
		if (start < 0) {
			return removed;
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
			return removed;
		}
		List<String> out = new ArrayList<String>();
		out.addAll(lines.subList(0, start));
		if (!kept.isEmpty()) {
			out.addAll(foldHeader(EXPORT_HEADER, kept));
		}
		out.addAll(lines.subList(end, lines.size()));
		Files.write(manifest, String.join(nl, out).getBytes(StandardCharsets.UTF_8));
		return removed;
	}
}
