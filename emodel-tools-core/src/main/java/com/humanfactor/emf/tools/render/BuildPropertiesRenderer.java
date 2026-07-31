package com.humanfactor.emf.tools.render;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Renders a bundle's {@code build.properties} from a {@link BuildPropertiesModel} — the build.properties
 * analogue of {@link PluginXmlRenderer}. {@link #render} produces a fresh file (the scaffold's green-field
 * generation); {@link #reconcile} folds the model's managed content into an existing file — <em>unioning</em>
 * the {@code bin.includes} entries (a trailing {@code /} is insignificant when comparing) and appending a
 * {@code jre.compilation.profile} when absent, while preserving every other line and any developer-added
 * {@code bin.includes} entry. Idempotent (re-reconciling the same model is a no-op) and JDK-only.
 *
 * <p>Unlike {@code plugin.xml} (whose managed extension points are stripped and re-emitted wholesale),
 * {@code build.properties} is reconciled additively: developers legitimately add their own {@code
 * bin.includes} entries (icons, {@code about.html}, schemas), so the framework ensures its entries are present
 * without ever removing the rest.
 */
public final class BuildPropertiesRenderer {

	private static final String KEY = "bin.includes";
	private static final String INDENT = "               "; // aligns entries under "bin.includes = "

	private BuildPropertiesRenderer() {
	}

	/** The outcome of a {@link #reconcile}: the new content plus what the model added. */
	public static final class Reconciliation {
		private final String content;
		private final List<String> addedBinIncludes;
		private final boolean jreProfileAdded;

		Reconciliation(String content, List<String> addedBinIncludes, boolean jreProfileAdded) {
			this.content = content;
			this.addedBinIncludes = addedBinIncludes;
			this.jreProfileAdded = jreProfileAdded;
		}

		/** The reconciled file content (equal to the input when nothing changed). */
		public String content() {
			return content;
		}

		/** The {@code bin.includes} entries newly added (empty when already complete). */
		public List<String> addedBinIncludes() {
			return addedBinIncludes;
		}

		/** Whether a {@code jre.compilation.profile} entry was appended. */
		public boolean jreProfileAdded() {
			return jreProfileAdded;
		}

		/** Whether the reconcile changed anything. */
		public boolean isChanged() {
			return !addedBinIncludes.isEmpty() || jreProfileAdded;
		}
	}

	/** Green-field render: {@code source..} / {@code output..} (when set), the {@code bin.includes} block, then the profile. */
	public static String render(BuildPropertiesModel model) {
		String nl = "\n";
		StringBuilder sb = new StringBuilder();
		if (model.source() != null) {
			sb.append("source.. = ").append(model.source()).append(nl);
		}
		if (model.output() != null) {
			sb.append("output.. = ").append(model.output()).append(nl);
		}
		if (!model.binIncludes().isEmpty()) {
			sb.append(renderBlock(model.binIncludes(), nl)).append(nl);
		}
		if (model.jreCompilationProfile() != null && !model.jreCompilationProfile().trim().isEmpty()) {
			sb.append("jre.compilation.profile = ").append(model.jreCompilationProfile().trim()).append(nl);
		}
		return sb.toString();
	}

	/**
	 * Folds the model's managed content into {@code content}: unions the {@code bin.includes} entries and appends
	 * a {@code jre.compilation.profile} when absent, preserving everything else. Returns the (possibly unchanged)
	 * content and what was added.
	 */
	public static Reconciliation reconcile(String content, BuildPropertiesModel model) {
		String nl = content.contains("\r\n") ? "\r\n" : "\n";
		String working = content;
		List<String> added = new ArrayList<String>();

		if (!model.binIncludes().isEmpty()) {
			working = mergeBinIncludes(working, model.binIncludes(), nl, added);
		}

		boolean jreAdded = false;
		String profile = model.jreCompilationProfile();
		if (profile != null && !profile.trim().isEmpty() && !hasJreProfile(working)) {
			StringBuilder sb = new StringBuilder(working);
			if (working.length() > 0 && !working.endsWith("\n")) {
				sb.append(nl);
			}
			sb.append("jre.compilation.profile = ").append(profile.trim()).append(nl);
			working = sb.toString();
			jreAdded = true;
		}
		return new Reconciliation(working, added, jreAdded);
	}

	/** Unions {@code entries} into {@code content}'s {@code bin.includes} (creating the key if absent), collecting the additions. */
	private static String mergeBinIncludes(String content, List<String> entries, String nl, List<String> added) {
		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}

		int start = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).replaceFirst("^\\s+", "").matches(Pattern.quote(KEY) + "\\s*[=:].*")) {
				start = i;
				break;
			}
		}

		List<String> existing = new ArrayList<String>();
		int end = start;
		if (start >= 0) {
			while (rtrim(lines.get(end)).endsWith("\\") && end + 1 < lines.size()) {
				end++;
			}
			StringBuilder value = new StringBuilder();
			for (int i = start; i <= end; i++) {
				String l = i == start ? lines.get(i).replaceFirst("^\\s*" + Pattern.quote(KEY) + "\\s*[=:]\\s*", "")
						: lines.get(i).replaceFirst("^\\s*", "");
				l = rtrim(l);
				if (l.endsWith("\\")) {
					l = l.substring(0, l.length() - 1);
				}
				value.append(l);
			}
			for (String part : value.toString().split(",")) {
				String e = part.trim();
				if (!e.isEmpty()) {
					existing.add(e);
				}
			}
		}

		Set<String> normalised = new LinkedHashSet<String>();
		for (String e : existing) {
			normalised.add(normalise(e));
		}
		List<String> all = new ArrayList<String>(existing);
		for (String entry : entries) {
			String e = entry == null ? "" : entry.trim();
			if (!e.isEmpty() && normalised.add(normalise(e))) {
				all.add(e);
				added.add(e);
			}
		}
		if (added.isEmpty()) {
			return content;
		}

		String block = renderBlock(all, nl);
		if (start >= 0) {
			List<String> out = new ArrayList<String>(lines.subList(0, start));
			out.add(block);
			out.addAll(lines.subList(end + 1, lines.size()));
			return String.join(nl, out);
		}
		String result = content;
		if (!result.isEmpty() && !result.endsWith("\n")) {
			result += nl;
		}
		return result + block + nl;
	}

	private static boolean hasJreProfile(String content) {
		for (String line : content.split("\n", -1)) {
			if (line.replaceFirst("^\\s+", "").matches("jre\\.compilation\\.profile\\s*[=:].*")) {
				return true;
			}
		}
		return false;
	}

	private static String renderBlock(List<String> entries, String nl) {
		StringBuilder block = new StringBuilder(KEY).append(" = ");
		for (int i = 0; i < entries.size(); i++) {
			if (i > 0) {
				block.append(",\\").append(nl).append(INDENT);
			}
			block.append(entries.get(i));
		}
		return block.toString();
	}

	/** A trailing slash is not significant for a folder entry ({@code model/} equals {@code model}). */
	private static String normalise(String entry) {
		String e = entry.trim();
		return e.endsWith("/") ? e.substring(0, e.length() - 1) : e;
	}

	private static String rtrim(String s) {
		int end = s.length();
		while (end > 0 && Character.isWhitespace(s.charAt(end - 1))) {
			end--;
		}
		return s.substring(0, end);
	}
}
