package com.humanfactor.emf.tools.identity;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parses and formats the Strategy-B <b>legacy nsURI bridge</b> spec — a comma-separated list of {@code
 * legacyNsUri=version} pairs mapping each pre-reversion nsURI to the version it now resolves to. One shared,
 * strict parser so every surface (the {@code generate-runtime} mojo and the Generate Runtime Adapter UI) agrees
 * on the grammar and the error behaviour, instead of the mojo throwing while the UI silently dropped malformed
 * or extra entries.
 */
public final class LegacyAliases {

	private LegacyAliases() {
	}

	/**
	 * Parses {@code spec} into an ordered {legacyNsUri -&gt; version} map. Blank/{@code null} yields an empty map;
	 * a malformed entry (no {@code =}, or an empty side) throws {@link IllegalArgumentException}. Uses {@code
	 * lastIndexOf('=')} so a legacy nsURI may itself contain {@code =}.
	 */
	public static Map<String, String> parse(String spec) {
		Map<String, String> aliases = new LinkedHashMap<String, String>();
		if (spec == null || spec.trim().isEmpty()) {
			return aliases;
		}
		for (String pair : spec.split(",")) {
			String trimmed = pair.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			int eq = trimmed.lastIndexOf('=');
			if (eq <= 0 || eq == trimmed.length() - 1) {
				throw new IllegalArgumentException("Malformed legacyNsUri entry '" + trimmed
						+ "'; expected legacyNsUri=version (e.g. http://acme.com/foo=1.0.0).");
			}
			aliases.put(trimmed.substring(0, eq).trim(), trimmed.substring(eq + 1).trim());
		}
		return aliases;
	}

	/** Formats one legacy alias pair as {@code legacyNsUri=version} — the inverse of a single {@link #parse} entry. */
	public static String format(String legacyNsUri, String version) {
		return legacyNsUri + "=" + version;
	}
}
