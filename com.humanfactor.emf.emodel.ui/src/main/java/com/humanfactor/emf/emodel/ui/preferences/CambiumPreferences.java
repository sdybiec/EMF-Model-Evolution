package com.humanfactor.emf.emodel.ui.preferences;

import org.eclipse.core.runtime.Platform;

import com.humanfactor.emf.emodel.ui.nature.EModelBuilder;

/**
 * Central, read-side access to the plug-in's workspace preferences — the defaults the authoring
 * wizards seed their fields from, so a developer sets {@code nsURI base}, host, the rename matcher, and
 * the plugin.xml-wiring policy once (in the Cambium preference page) instead of retyping them per
 * wizard. Reads go through the platform preference service, so an {@code InstanceScope} value overrides
 * the {@code DefaultScope} value set by {@link CambiumPreferenceInitializer}; the literal fallbacks
 * here keep the getters correct even before the initializer has run.
 */
public final class CambiumPreferences {

	/** The preference node id (the bundle symbolic name). */
	public static final String NODE = "com.humanfactor.emf.emodel.ui";

	public static final String NS_URI_BASE = "nsUriBase";
	public static final String HOST = "host";
	public static final String RENAME_MATCHER = "renameMatcher";
	public static final String WIRE_PLUGIN_XML = "wirePluginXml";
	public static final String PLUGIN_XML_PATH = "pluginXmlPath";
	/** Which segment Freeze-and-Bump advances when it seeds the new version: {@code major} or {@code minor}. */
	public static final String FREEZE_BUMP_INCREMENT = "freezeBumpIncrement";

	/** Prefix for the per-check severity keys — {@code severity.<category>}, matching the settings key. */
	public static final String SEVERITY_PREFIX = "severity.";
	/** The "inherit the built-in / project severity" sentinel value for a check-severity preference. */
	public static final String SEV_DEFAULT = "default";

	static final String DEF_NS_URI_BASE = "http://www.example.com";
	static final String DEF_HOST = "www.example.com";
	static final String DEF_RENAME_MATCHER = "heuristic";
	static final boolean DEF_WIRE_PLUGIN_XML = true;
	static final String DEF_PLUGIN_XML_PATH = "plugin.xml";
	/** {@code major} matches EMF-style breaking evolution — the conservative default for a schema change. */
	public static final String INCREMENT_MAJOR = "major";
	public static final String INCREMENT_MINOR = "minor";
	static final String DEF_FREEZE_BUMP_INCREMENT = INCREMENT_MAJOR;

	private CambiumPreferences() {
	}

	public static String nsUriBase() {
		return Platform.getPreferencesService().getString(NODE, NS_URI_BASE, DEF_NS_URI_BASE, null);
	}

	public static String host() {
		return Platform.getPreferencesService().getString(NODE, HOST, DEF_HOST, null);
	}

	/** The default rename matcher: {@code heuristic}, {@code compare}, or {@code all}. */
	public static String renameMatcher() {
		return Platform.getPreferencesService().getString(NODE, RENAME_MATCHER, DEF_RENAME_MATCHER, null);
	}

	public static boolean wirePluginXml() {
		return Platform.getPreferencesService().getBoolean(NODE, WIRE_PLUGIN_XML, DEF_WIRE_PLUGIN_XML, null);
	}

	public static String pluginXmlPath() {
		String p = Platform.getPreferencesService().getString(NODE, PLUGIN_XML_PATH, DEF_PLUGIN_XML_PATH, null);
		return p == null || p.trim().isEmpty() ? DEF_PLUGIN_XML_PATH : p.trim();
	}

	/** Which segment Freeze-and-Bump advances for its seeded new version: {@link #INCREMENT_MAJOR} (default) or
	 *  {@link #INCREMENT_MINOR}. */
	public static String freezeBumpIncrement() {
		String v = Platform.getPreferencesService().getString(NODE, FREEZE_BUMP_INCREMENT, DEF_FREEZE_BUMP_INCREMENT,
				null);
		return INCREMENT_MINOR.equals(v) ? INCREMENT_MINOR : INCREMENT_MAJOR;
	}

	/**
	 * The workspace-default severity for a check {@code category}: {@code "default"} (inherit the
	 * built-in / project-level severity), {@code "error"}, {@code "warning"}, {@code "info"}, or
	 * {@code "ignore"} (disable). The {@code EModelBuilder} applies these under the project's own
	 * {@code severity.<category>} settings, which take precedence.
	 */
	public static String checkSeverity(String category) {
		return Platform.getPreferencesService().getString(NODE, SEVERITY_PREFIX + category, SEV_DEFAULT, null);
	}
}
