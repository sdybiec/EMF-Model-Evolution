package com.humanfactor.emf.emodel.ui;

import org.eclipse.osgi.util.NLS;

/**
 * Externalized, user-facing display strings for the plug-in — every title, label, description,
 * dialog message, and action name a user reads. The values live in {@code messages.properties}
 * (next to this class), so re-wording or re-branding the UI is a properties edit, never a Java edit.
 * Strings that vary at runtime carry {@code {0}} placeholders; fill them with {@link NLS#bind}.
 *
 * <p>Strings declared in {@code plugin.xml} / the bundle manifest (wizard, view, command, marker
 * names) are externalized the parallel way — {@code %key} references resolved from
 * {@code plugin.properties} — so no display string is hard-coded in Java or XML.
 */
public final class Messages extends NLS {

	private static final String BUNDLE_NAME = "com.humanfactor.emf.emodel.ui.messages";

	// Shared.
	/** Generic dialog title for the plug-in's information/error dialogs. */
	public static String dialogTitle;
	/** Project-label decorator suffix showing the lineage tip version; {@code {0}} is the version. */
	public static String decorator_tipSuffix;
	/** Project-label decorator suffix when the tip version is not (yet) resolvable — the badge without a version. */
	public static String decorator_suffix;
	/** Project-label decorator suffix for a split's legacy sibling — names the role, not a version. */
	public static String decorator_legacySuffix;
	/** Project-label decorator suffix for a split's migration sibling — names the role, not a version. */
	public static String decorator_migrationSuffix;
	/** Validation shown when an authoring wizard is opened without an EModel project selected. */
	public static String validate_selectEModelProject;
	/** Shown when an action needs an EModel project but the selected project has no {@code .settings}. */
	public static String error_noSettings;
	/** Label for the project-relative plugin.xml path field (Freeze-and-Bump, New Migrator). */
	public static String field_pluginXml;
	/** Opt-in checkbox to register the migrator in plugin.xml (Freeze-and-Bump, New Migrator). */
	public static String check_registerMigrator;
	/** "New version" field label (Add Version, Freeze-and-Bump). */
	public static String field_newVersion;
	/** Browse-for-.ecore dialog + scan strings, shared by the Adopt and Freeze-and-Bump pages. */
	public static String ecore_browse_button;
	public static String ecore_browse_title;
	public static String ecore_browse_message;
	public static String ecore_browse_selectEcore;
	public static String ecore_error_noneFound;

	// Generation results (shared by the Lineage view action and the command handler).
	public static String gen_info_noMissingTests;
	public static String gen_info_testsGenerated;

	// Progress-dialog task names for the long-running engine actions.
	public static String progress_newProject;
	public static String progress_adopt;
	public static String progress_addVersion;
	public static String progress_freeze;
	public static String progress_migrator;
	public static String progress_generateRuntimeAdapter;
	public static String progress_generateMigrationTests;
	public static String progress_split;
	public static String progress_exportMermaid;
	public static String progress_exportSvg;

	// Cambium preference page.
	public static String pref_description;
	public static String pref_nsUriBase;
	public static String pref_host;
	public static String pref_renameMatcher;
	public static String pref_wirePluginXml;
	public static String pref_pluginXmlPath;
	public static String pref_freezeBumpIncrement;
	public static String pref_increment_major;
	public static String pref_increment_minor;
	public static String pref_severity_default;
	public static String pref_severity_error;
	public static String pref_severity_warning;
	public static String pref_severity_info;
	public static String pref_severity_ignore;
	public static String pref_check_lineage;
	public static String pref_check_missingMigrator;
	public static String pref_check_coverage;
	public static String pref_check_stub;
	public static String pref_check_baseline;
	public static String pref_check_evolutionResource;
	public static String pref_check_missingTest;
	public static String pref_check_terminalUri;
	public static String pref_check_runtimeAdapter;
	public static String pref_check_artifactDrift;
	public static String pref_check_generatedCode;
	public static String pref_check_corpus;
	/** Label for the resource-options reconcile check on the check-severity preference page. */
	public static String pref_check_resourceOptions;
	/** Label for the frozen-customization check on the check-severity preference page. */
	public static String pref_check_frozenCustomization;

	// Per-project properties page + the shared re-check job.
	public static String projprop_description;
	public static String projprop_severity_inherit;
	public static String projprop_error_save;
	public static String job_recheck;

	// Start Here front door (routes to the wizard below).
	public static String startHere_windowTitle;
	public static String startHere_pageTitle;
	public static String startHere_pageDescription;
	public static String startHere_example_label;
	public static String startHere_example_blurb;
	public static String startHere_new_label;
	public static String startHere_new_blurb;
	public static String startHere_adopt_label;
	public static String startHere_adopt_blurb;
	public static String startHere_evolve_label;
	public static String startHere_evolve_blurb;
	public static String startHere_info_separator;
	public static String startHere_info_message;
	public static String startHere_consume_label;
	public static String startHere_consume_blurb;
	public static String startHere_bulk_label;
	public static String startHere_bulk_blurb;

	// Extended Library example wizard.
	public static String extLibraryExample_windowTitle;
	public static String extLibraryExample_pageTitle;
	public static String extLibraryExample_pageDescription;
	public static String extLibraryExample_blurb;
	public static String extLibraryExample_error_create;
	public static String progress_extLibraryExample;

	// New EModel Project wizard.
	public static String newProject_windowTitle;
	public static String newProject_pageTitle;
	public static String newProject_pageDescription;
	public static String newProject_error_create;
	public static String newProject_field_projectName;
	public static String newProject_field_groupId;
	public static String newProject_field_artifactId;
	public static String newProject_field_basePackage;
	public static String newProject_field_modelName;
	public static String newProject_field_initialVersion;
	public static String newProject_field_nsUriBase;
	public static String newProject_field_host;
	public static String newProject_field_modelFileBaseName;
	public static String newProject_field_generatedModel;
	public static String newProject_check_genmodel;
	public static String newProject_field_example;
	public static String newProject_check_example;
	public static String newProject_field_split;
	public static String newProject_check_split;
	public static String newProject_validate_projectNameRequired;
	public static String newProject_validate_modelNameRequired;

	// Adopt (Add EModel Evolution) wizard.
	public static String adopt_windowTitle;
	public static String adopt_pageTitle;
	public static String adopt_pageDescription;
	public static String adopt_warn_reversioned;
	public static String adopt_error_failed;
	public static String adopt_validate_selectProject;
	public static String adopt_field_existingEcore;
	public static String adopt_field_baselineVersion;
	/** Label for the Adopt wizard's Base package field (the Java package generated copiers/builder live under). */
	public static String adopt_field_basePackage;
	public static String adopt_field_projectToScan;
	public static String adopt_field_baselineIdentity;
	public static String adopt_field_outputFolder;
	public static String adopt_field_modelFolder;
	public static String adopt_radio_keep;
	public static String adopt_radio_reversion;
	public static String adopt_radio_keep_tooltip;
	public static String adopt_radio_reversion_tooltip;
	/** Tooltip on the disabled Strategy B radio when the nsURI is already versioned (nothing to re-version). */
	public static String adopt_radio_reversion_tooltip_versioned;
	public static String adopt_baselineIdentity_help;
	public static String adopt_validate_required;

	// Add Version wizard.
	public static String addVersion_windowTitle;
	public static String addVersion_pageTitle;
	public static String addVersion_pageDescription;
	public static String addVersion_warn_exists;
	public static String addVersion_error_failed;
	public static String addVersion_field_model;
	public static String addVersion_field_generated;
	public static String addVersion_check_genmodel;
	public static String addVersion_validate_versionRequired;

	// Freeze-and-Bump wizard.
	public static String freeze_windowTitle;
	public static String freeze_pageTitle;
	public static String freeze_pageDescription;
	public static String freeze_error_failed;
	public static String freeze_field_livingEcore;
	public static String freeze_field_repoint;
	public static String freeze_field_generateCode;
	public static String freeze_field_writeEvolution;
	public static String freeze_writeEvolution_error;
	public static String freeze_validate_required;

	// New Migrator wizard.
	public static String migrator_windowTitle;
	public static String migrator_pageTitle;
	public static String migrator_pageDescription;
	public static String migrator_warn_nothing;
	public static String migrator_error_failed;
	public static String migrator_field_sourceVersion;
	public static String migrator_field_targetVersion;
	public static String migrator_field_schemaDelta;
	public static String migrator_field_renameMatcher;
	public static String migrator_check_detectRenames;
	public static String migrator_radio_heuristic;
	public static String migrator_radio_compare;
	public static String migrator_radio_all;
	public static String migrator_tooltip_compareAvailable;
	public static String migrator_tooltip_compareUnavailable;
	public static String migrator_tooltip_allAvailable;
	public static String migrator_tooltip_allUnavailable;
	public static String migrator_validate_distinct;
	public static String migrator_preview_ecoreNotFound;
	public static String migrator_preview_noChanges;
	public static String migrator_preview_unavailable;

	// Lineage view.
	public static String lineage_partName;
	/** Getting-started text on the view's empty state; contains a {@code <a>} link opening Start Here. */
	public static String lineage_empty_hint;
	public static String lineage_action_generateModelCode;
	public static String lineage_action_writeEvolutionResource;
	public static String lineage_action_split;
	public static String lineage_partName_project;
	public static String lineage_action_refresh;
	public static String lineage_action_addVersion;
	public static String lineage_action_newMigrator;
	public static String lineage_action_freezeAndBump;
	public static String lineage_action_adopt;
	public static String lineage_action_generateRuntimeAdapter;
	public static String lineage_action_generateMigrationTests;
	public static String lineage_action_batchUpgrade;
	public static String lineage_action_exportMermaid;
	public static String lineage_error_generateRuntimeAdapter;
	public static String lineage_error_generateMigrationTests;
	public static String lineage_error_batchUpgrade;
	public static String lineage_error_mermaid;
	public static String lineage_integrity_ok;
	public static String lineage_integrity_violations;
	public static String lineage_overview_label;
	public static String lineage_step_label;
	public static String lineage_col_step;
	public static String lineage_col_nsUri;
	public static String lineage_col_status;
	public static String lineage_col_tests;
	public static String lineage_filter_message;
	public static String lineage_overview_versions;
	public static String lineage_tests_summary;
	public static String lineage_tests_yes;
	public static String lineage_tests_no;
	public static String lineage_action_openCopier;
	public static String lineage_action_openMigrator;
	public static String lineage_action_reveal;
	public static String lineage_action_linkWithEditor;
	public static String lineage_action_workspaceWide;
	public static String lineage_action_exportSvg;
	public static String lineage_error_svg;
	public static String lineage_open_notFound;

	// Batch-upgrade dialog.
	public static String batch_dialogTitle;
	public static String batch_field_configurer;
	public static String batch_field_input;
	public static String batch_field_output;
	public static String batch_field_ext;
	public static String batch_field_strict;
	public static String batch_check_failIsolate;

	// Marker quick-fix resolutions.
	public static String resolution_openMigrator_label;
	public static String resolution_reversion_label;
	public static String resolution_openCopier_label;
	public static String resolution_openCopier_description;
	public static String resolution_openCopier_notFound;
	public static String resolution_openCopier_openError;
	public static String resolution_generateTest_label;
	public static String resolution_generateTest_description;
	public static String resolution_generateTest_noStep;
	public static String resolution_generateTest_error;
	public static String resolution_generateAllTests_label;
	public static String resolution_generateAllTests_description;
	public static String resolution_generateAllTests_error;
	public static String resolution_generateRuntimeAdapter_label;
	public static String resolution_generateRuntimeAdapter_description;
	public static String resolution_generateRuntimeAdapter_error;
	public static String resolution_writeEvolution_label;
	public static String resolution_writeEvolution_description;
	public static String resolution_writeEvolution_error;
	public static String resolution_reconcile_label;
	public static String resolution_reconcile_description;
	public static String resolution_reconcile_error;
	public static String resolution_generateModelCode_label;
	public static String resolution_generateModelCode_description;
	public static String resolution_generateModelCode_error;
	public static String resolution_migrateCustomizations_label;
	public static String resolution_migrateCustomizations_description;
	/** Result dialog: {@code {0}} migrated count, {@code {1}} frozen root, {@code {2}} unplaced count. */
	public static String resolution_migrateCustomizations_done;
	public static String resolution_migrateCustomizations_none;
	public static String resolution_migrateCustomizations_error;
	public static String resolution_moveOperationBodies_label;
	public static String resolution_moveOperationBodies_description;
	/** Result dialog: {@code {0}} moved count, {@code {1}} skipped count, {@code {2}} skipped detail (or empty). */
	public static String resolution_moveOperationBodies_done;
	public static String resolution_moveOperationBodies_none;
	public static String resolution_moveOperationBodies_error;
	public static String resolution_explain_label;
	public static String resolution_explain_description;
	public static String resolution_explain_dialogTitle;

	static {
		NLS.initializeMessages(BUNDLE_NAME, Messages.class);
	}

	private Messages() {
	}
}
