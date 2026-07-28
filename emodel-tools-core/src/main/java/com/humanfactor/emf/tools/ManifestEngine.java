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

		List<String> header = foldHeader(entries);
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
	 * Restores a PDE bundle's <b>identity</b> headers after an external tool (EMF's model-code generator)
	 * has rewritten its {@code MANIFEST.MF} from a genmodel — which stamps the genmodel's {@code
	 * modelPluginID} and compliance into the manifest, so a <b>frozen legacy</b> bundle whose genmodel was
	 * copied from the living model ends up with the <i>living</i> bundle's {@code Bundle-SymbolicName} /
	 * {@code Automatic-Module-Name} and a stale {@code Bundle-RequiredExecutionEnvironment} (e.g. {@code
	 * J2SE-1.5} from an old EMF sample). This rewrites those headers back to the bundle's real identity,
	 * preserving everything else the generator added (notably the generated packages' {@code Export-Package}
	 * and the EMF {@code Require-Bundle}). Idempotent; no-op when {@code manifest} does not exist.
	 *
	 * @param bsn the bundle's true symbolic name (also its {@code Automatic-Module-Name} and {@code Bundle-Name});
	 *            {@code ;singleton:=true} is applied to the symbolic name, matching the scaffolded manifests.
	 * @param executionEnvironment the {@code Bundle-RequiredExecutionEnvironment} to set (e.g. {@code JavaSE-17});
	 *            skipped when null/blank.
	 */
	public static void reconcileBundleIdentity(Path manifest, String bsn, String executionEnvironment)
			throws IOException {
		if (manifest == null || !Files.isRegularFile(manifest) || bsn == null || bsn.trim().isEmpty()) {
			return;
		}
		String name = bsn.trim();
		String content = new String(Files.readAllBytes(manifest), StandardCharsets.UTF_8);
		content = setSingleHeader(content, "Bundle-SymbolicName", name + ";singleton:=true");
		content = setSingleHeader(content, "Bundle-Name", name);
		content = setSingleHeader(content, "Automatic-Module-Name", name);
		if (executionEnvironment != null && !executionEnvironment.trim().isEmpty()) {
			content = setSingleHeader(content, "Bundle-RequiredExecutionEnvironment", executionEnvironment.trim());
		}
		Files.write(manifest, content.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Replaces the value of a single-value manifest header (folding away any continuation lines), or appends
	 * the header when absent. Case-insensitive on the header name; preserves the file's newline style.
	 */
	private static String setSingleHeader(String content, String header, String value) {
		String nl = content.contains("\r\n") ? "\r\n" : "\n";
		String replacement = header + ": " + value;
		// The header line plus any continuation lines (a physical line beginning with a space or tab).
		java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
				"(?im)^" + java.util.regex.Pattern.quote(header) + ":.*(?:\\r?\\n[ \\t].*)*");
		java.util.regex.Matcher matcher = pattern.matcher(content);
		if (matcher.find()) {
			return matcher.replaceFirst(java.util.regex.Matcher.quoteReplacement(replacement));
		}
		String base = content.endsWith("\n") ? content : content + nl;
		return base + replacement + nl;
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

	/** The bundle symbolic name of an entry — the text before the first {@code ;} directive/attribute. */
	private static String symbolicName(String entry) {
		int semi = entry.indexOf(';');
		return (semi < 0 ? entry : entry.substring(0, semi)).trim();
	}

	/** Renders {@code Require-Bundle} one entry per line, per the manifest continuation convention. */
	private static List<String> foldHeader(List<String> entries) {
		List<String> lines = new ArrayList<String>();
		for (int i = 0; i < entries.size(); i++) {
			String comma = i < entries.size() - 1 ? "," : "";
			lines.add((i == 0 ? HEADER + ": " : " ") + entries.get(i) + comma);
		}
		return lines;
	}
}
