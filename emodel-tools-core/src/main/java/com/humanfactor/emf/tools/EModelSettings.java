package com.humanfactor.emf.tools;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * The IDE settings for an EModel project — the {@code .settings/<QUALIFIER>.prefs} key/value store
 * that is the IDE's source of truth (the Eclipse tooling spec §3.2). A small, JDK-only model with a
 * deterministic Eclipse-{@code .prefs}-compatible {@link #render()} and a tolerant {@link #parse}, so
 * the same reader/writer backs the wizards headlessly and in the IDE.
 */
public final class EModelSettings {

	/** The preference qualifier; the file is {@code .settings/<QUALIFIER>.prefs}. */
	public static final String QUALIFIER = "com.humanfactor.emf.emodel.ui";

	/** The conventional path of the settings file within a project. */
	public static final String SETTINGS_PATH = ".settings/" + QUALIFIER + ".prefs";

	public static final String MODEL_NAME = "modelName";
	public static final String BASE_PACKAGE = "basePackage";
	public static final String NS_URI_BASE = "nsUriBase";
	public static final String HOST = "host";
	public static final String MODEL_FILE_BASE_NAME = "modelFileBaseName";
	public static final String MODEL_DIRECTORY = "modelDirectory";
	public static final String OUTPUT_DIRECTORY = "outputDirectory";
	public static final String TEST_OUTPUT_DIRECTORY = "testOutputDirectory";
	public static final String TEST_RESOURCE_DIRECTORY = "testResourceDirectory";
	public static final String NS_URI_STRATEGY = "nsUriStrategy";
	public static final String BASELINE_VERSION = "baselineVersion";
	public static final String LEGACY_NS_URI = "legacyNsUri";
	public static final String PROJECT_NAME = "projectName";

	private final Map<String, String> values = new LinkedHashMap<String, String>();

	public String get(String key) {
		return values.get(key);
	}

	public EModelSettings set(String key, String value) {
		if (value != null) {
			values.put(key, value);
		}
		return this;
	}

	/** Removes {@code key} if present (e.g. clearing a per-project severity override so the default applies). */
	public EModelSettings remove(String key) {
		values.remove(key);
		return this;
	}

	public Map<String, String> asMap() {
		return new LinkedHashMap<String, String>(values);
	}

	/** Renders the Eclipse {@code .prefs} content: {@code eclipse.preferences.version=1} + sorted keys. */
	public String render() {
		StringBuilder sb = new StringBuilder("eclipse.preferences.version=1\n");
		for (Map.Entry<String, String> e : new TreeMap<String, String>(values).entrySet()) {
			sb.append(escape(e.getKey())).append('=').append(escape(e.getValue())).append('\n');
		}
		return sb.toString();
	}

	/** Parses {@code .prefs} content, ignoring blanks, comments, and the {@code eclipse.preferences.*} keys. */
	public static EModelSettings parse(String content) {
		EModelSettings settings = new EModelSettings();
		if (content == null) {
			return settings;
		}
		for (String raw : content.split("\n")) {
			String line = raw.trim();
			if (line.isEmpty() || line.charAt(0) == '#' || line.charAt(0) == '!') {
				continue;
			}
			int eq = line.indexOf('=');
			if (eq <= 0) {
				continue;
			}
			String key = unescape(line.substring(0, eq));
			if (key.startsWith("eclipse.preferences.")) {
				continue;
			}
			settings.set(key, unescape(line.substring(eq + 1)));
		}
		return settings;
	}

	private static String escape(String s) {
		return s.replace("\\", "\\\\");
	}

	private static String unescape(String s) {
		return s.replace("\\\\", "\\");
	}
}
