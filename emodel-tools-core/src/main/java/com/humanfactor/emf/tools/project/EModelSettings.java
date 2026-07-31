package com.humanfactor.emf.tools.project;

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
	/**
	 * The nsURI path segment (the framework's {@code packageId}) between {@link #NS_URI_BASE} and the
	 * version — e.g. {@code extlibrary.ecore} in
	 * {@code http:///org/eclipse/emf/examples/library/extlibrary.ecore/<version>}. Recorded only for a
	 * brown-field model whose adopted nsURI keeps a segment that is not the model name; absent (defaulting
	 * to {@link #MODEL_NAME}) for the green-field convention where the segment IS the model name.
	 */
	public static final String NS_URI_SEGMENT = "nsUriSegment";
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

	/**
	 * The project's role in a Cambium-managed group — {@code living} / {@code legacy} / {@code migration}
	 * (the {@link Role#wire() wire forms}). Written into every module of a split so a legacy or migration
	 * project is self-describing as framework-managed even though it does not {@link #namesAModel() name the
	 * model} itself. Absent on a plain single project, where {@link #role()} infers {@link Role#LIVING} from
	 * the model-naming settings — so pre-split and pre-marker projects still read as managed.
	 */
	public static final String ROLE = "cambiumRole";

	/**
	 * On a <b>legacy</b> or <b>migration</b> project, the Eclipse project name of the living project it
	 * belongs to — the reverse of {@link #LEGACY_PROJECT_NAME} / {@link #MIGRATION_PROJECT_NAME}, so a
	 * sibling can name its group's owner without a workspace-wide reverse lookup. Absent on the living
	 * project (it is the owner).
	 */
	public static final String LIVING_PROJECT_NAME = "livingProjectName";

	// --- Option B: living/legacy/migration split (docs/EModel-Living-Legacy-Split-Design.md) ---
	// Present only on a split project; absent for the single-project layout, where the living project
	// holds every version and its own MODEL_DIRECTORY/OUTPUT_DIRECTORY describe the whole corpus.

	/**
	 * The Eclipse project name of the <b>legacy</b> project — the module holding the frozen versions'
	 * Ecores and (optionally) their generated code. The evolution builder lists it among its project
	 * names so the runtime scan aggregates the legacy packages.
	 */
	public static final String LEGACY_PROJECT_NAME = "legacyProjectName";

	/**
	 * The legacy project's corpus (model) directory, relative to <b>this</b> (the living) project's root so
	 * it is directly resolvable from the living project's settings — the frozen
	 * {@code <host>/<Model>/<version>/} snapshots live under it (e.g. {@code ../legacy/src/main/resources/model}
	 * in the scaffolded reactor).
	 */
	public static final String LEGACY_MODEL_DIRECTORY = "legacyModelDirectory";

	/**
	 * The Eclipse project name of the <b>migration</b> project — the module holding the copiers,
	 * migrators, evolution builder and runtime adapter, which depends on both the living and legacy
	 * projects (the one place the terminal type-safe copier's cross-version edge is allowed to live).
	 */
	public static final String MIGRATION_PROJECT_NAME = "migrationProjectName";

	/**
	 * The Eclipse project name of the dedicated <b>runtime</b> project (native-PDE split) — the plug-in holding
	 * the generated {@code <Model>Upgrade} facade + {@code <Model>BatchUpgradeConfigurer}, which requires the
	 * migration bundle. Recorded by Generate Runtime Adapter the first time it creates the runtime bundle, so a
	 * later regeneration finds and reuses it. Absent until then (and for Maven/Tycho splits, whose adapter lives
	 * in the migration module).
	 */
	public static final String RUNTIME_PROJECT_NAME = "runtimeProjectName";

	/**
	 * The migration project's Java source root, relative to <b>this</b> (the living) project's root so it is
	 * directly resolvable from the living project's settings — the copier / migrator packages live under it
	 * (e.g. {@code ../migration/src/main/java} in the scaffolded reactor). When absent on a split project,
	 * the copier/migrator scaffolding falls back to the living project's {@link #OUTPUT_DIRECTORY}.
	 */
	public static final String MIGRATION_OUTPUT_DIRECTORY = "migrationOutputDirectory";

	/**
	 * The Java base package for the migration project's <b>scaffold code</b> (the base copier, evolution
	 * builder/overlay, and the copiers/migrators {@code freeze-and-bump} adds) — distinct from
	 * {@link #BASE_PACKAGE} (the living model's package) when a native-PDE split gives each project its own
	 * package = its Bundle-SymbolicName (e.g. {@code org.eclipse.emf.examples.library.migration}). Absent
	 * (Maven/Tycho splits) means the migration code shares {@link #BASE_PACKAGE}.
	 */
	public static final String MIGRATION_BASE_PACKAGE = "migrationBasePackage";

	/**
	 * A project's role in a Cambium-managed group. The <b>living</b> project owns the model (its settings
	 * {@link EModelSettings#namesAModel() name it}); a split adds sibling <b>legacy</b> (frozen versions) and
	 * <b>migration</b> (copiers/migrators) projects, which are managed but do not own the model. The
	 * {@link #wire() wire form} is the lowercase name recorded in {@link EModelSettings#ROLE}.
	 */
	public enum Role {
		LIVING, LEGACY, MIGRATION;

		/** The lowercase token stored in the {@code .prefs} (e.g. {@code legacy}). */
		public String wire() {
			return name().toLowerCase();
		}

		/** The role for a {@code .prefs} token, or {@code null} when {@code token} is null/blank/unknown. */
		public static Role fromWire(String token) {
			if (token == null) {
				return null;
			}
			for (Role role : values()) {
				if (role.wire().equals(token.trim().toLowerCase())) {
					return role;
				}
			}
			return null;
		}
	}

	private final Map<String, String> values = new LinkedHashMap<String, String>();

	public String get(String key) {
		return values.get(key);
	}

	/**
	 * True iff these settings name a model — a {@link #MODEL_NAME} and {@link #BASE_PACKAGE} are both
	 * recorded — i.e. the project has been created or adopted as an EModel project. This is the single,
	 * shared definition of "is an EModel project": the IDE's menu-gating property tester and its
	 * project-label decorator both answer through here, so the visible mark and the available actions
	 * never disagree.
	 */
	public boolean namesAModel() {
		return isSet(get(MODEL_NAME)) && isSet(get(BASE_PACKAGE));
	}

	/**
	 * The project's {@link Role} in a Cambium-managed group: the explicit {@link #ROLE} when recorded, else
	 * {@link Role#LIVING} inferred from {@link #namesAModel() model-naming} settings (so a plain single
	 * project, or a split generated before role markers existed, still reads as the living project), else
	 * {@code null} for a project the framework does not manage.
	 */
	public Role role() {
		Role explicit = Role.fromWire(get(ROLE));
		if (explicit != null) {
			return explicit;
		}
		return namesAModel() ? Role.LIVING : null;
	}

	/**
	 * True iff the project belongs to a Cambium-managed group — it {@link #role() has a role} (living, legacy
	 * or migration). Broader than {@link #namesAModel()}, which is true only for the living project that owns
	 * the model: the label decorator and group-membership checks answer through here, while model-authoring
	 * actions (freeze-and-bump, add-version, write-evolution) stay gated on {@link #namesAModel()}.
	 */
	public boolean isManaged() {
		return role() != null;
	}

	private static boolean isSet(String s) {
		return s != null && !s.trim().isEmpty();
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
