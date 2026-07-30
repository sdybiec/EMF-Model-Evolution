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
 * Keeps a PDE plug-in's {@code build.properties} {@code bin.includes} in step with what Cambium adds to
 * the bundle — the model folder (so the {@code .ecore}s ship and the runtime scan can find them), the
 * {@code plugin.xml}, and any committed {@code .evolution}. Without this, a freshly evolved version is on
 * disk but absent from the built bundle, so the model silently fails to resolve at runtime.
 *
 * <p>No-op for a Maven project: it has no {@code build.properties} (m2e ships {@code src/main/resources}
 * automatically), so {@link #ensureBinIncludes} does nothing when the file is absent — it never creates
 * one. Edits are textual, idempotent (a trailing {@code /} is normalised away when comparing), and
 * minimal: the rest of the file is preserved, only the {@code bin.includes} value is re-rendered.
 * JDK-only, no EMF/PDE dependency.
 */
public final class BuildPropertiesEngine {

	private static final String KEY = "bin.includes";
	private static final String INDENT = "               "; // aligns entries under "bin.includes = "

	private BuildPropertiesEngine() {
	}

	/** What {@link #ensureBinIncludes} did — for reporting. */
	public static final class Result {
		private final boolean present;
		private final List<String> added;

		Result(boolean present, List<String> added) {
			this.present = present;
			this.added = added;
		}

		/** True when a {@code build.properties} existed (i.e. a PDE project). */
		public boolean isPresent() {
			return present;
		}

		/** The entries newly added to {@code bin.includes} (empty when already complete or absent). */
		public List<String> getAdded() {
			return added;
		}

		public boolean isChanged() {
			return !added.isEmpty();
		}
	}

	/**
	 * Ensures each of {@code entries} appears in the {@code bin.includes} of {@code buildProperties},
	 * adding only the missing ones (idempotent; a trailing {@code /} is ignored when comparing). Returns
	 * {@code present=false} without writing when {@code buildProperties} does not exist.
	 */
	/**
	 * Adds a {@code jre.compilation.profile = <profile>} entry when absent, so a bundle with Java compliance
	 * preferences and a {@code Bundle-RequiredExecutionEnvironment} does not draw PDE's "no
	 * jre.compilation.profile build entry" warning. No-op when the file is absent, the profile is blank, or
	 * such an entry is already present. Returns {@code true} when it added the entry.
	 */
	public static boolean ensureJreCompilationProfile(Path buildProperties, String profile) throws IOException {
		if (buildProperties == null || !Files.isRegularFile(buildProperties) || profile == null
				|| profile.trim().isEmpty()) {
			return false;
		}
		String content = new String(Files.readAllBytes(buildProperties), StandardCharsets.UTF_8);
		for (String line : content.split("\n", -1)) {
			if (line.replaceFirst("^\\s+", "").matches("jre\\.compilation\\.profile\\s*[=:].*")) {
				return false; // already present
			}
		}
		String nl = content.contains("\r\n") ? "\r\n" : "\n";
		StringBuilder sb = new StringBuilder(content);
		if (content.length() > 0 && !content.endsWith("\n")) {
			sb.append(nl);
		}
		sb.append("jre.compilation.profile = ").append(profile.trim()).append(nl);
		Files.write(buildProperties, sb.toString().getBytes(StandardCharsets.UTF_8));
		return true;
	}

	public static Result ensureBinIncludes(Path buildProperties, List<String> entries) throws IOException {
		if (buildProperties == null || !Files.isRegularFile(buildProperties)) {
			return new Result(false, new ArrayList<String>());
		}
		String content = new String(Files.readAllBytes(buildProperties), StandardCharsets.UTF_8);
		String nl = content.contains("\r\n") ? "\r\n" : "\n";

		List<String> lines = new ArrayList<String>();
		for (String line : content.split("\n", -1)) {
			lines.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
		}

		int start = -1;
		for (int i = 0; i < lines.size(); i++) {
			if (lines.get(i).replaceFirst("^\\s+", "").matches(java.util.regex.Pattern.quote(KEY) + "\\s*[=:].*")) {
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
				String l = i == start ? lines.get(i).replaceFirst("^\\s*" + java.util.regex.Pattern.quote(KEY)
						+ "\\s*[=:]\\s*", "") : lines.get(i).replaceFirst("^\\s*", "");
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
		List<String> added = new ArrayList<String>();
		List<String> all = new ArrayList<String>(existing);
		for (String entry : entries) {
			String e = entry == null ? "" : entry.trim();
			if (!e.isEmpty() && normalised.add(normalise(e))) {
				all.add(e);
				added.add(e);
			}
		}
		if (added.isEmpty()) {
			return new Result(true, added);
		}

		String block = renderBlock(all, nl);
		String result;
		if (start >= 0) {
			List<String> out = new ArrayList<String>(lines.subList(0, start));
			out.add(block);
			out.addAll(lines.subList(end + 1, lines.size()));
			result = String.join(nl, out);
		} else {
			result = content;
			if (!result.isEmpty() && !result.endsWith("\n")) {
				result += nl;
			}
			result += block + nl;
		}
		Files.write(buildProperties, result.getBytes(StandardCharsets.UTF_8));
		return new Result(true, added);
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
