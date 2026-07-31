package com.humanfactor.emf.emodel.ui.preferences;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IncrementalProjectBuilder;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.resources.WorkspaceJob;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.ComboFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.jface.preference.RadioGroupFieldEditor;
import org.eclipse.jface.preference.StringFieldEditor;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

import com.humanfactor.emf.tools.engine.ProjectCheckEngine;

import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.nature.EModelBuilder;
import com.humanfactor.emf.emodel.ui.nature.EModelNature;

/**
 * The <b>Cambium</b> workspace preference page: the defaults the authoring wizards seed from (the
 * {@code nsURI} base + host, the rename matcher, and the {@code plugin.xml}-wiring policy), plus the
 * <b>per-check severity</b> for the builder — one combo per check category
 * ({@code Default / Error / Warning / Info / Ignore}). Backed by a {@link ScopedPreferenceStore} over
 * {@link CambiumPreferences#NODE}; the {@code EModelBuilder} reads these under any project-level
 * {@code severity.<category>} override. On apply it re-runs the checks on the EModel projects so a
 * severity change is reflected immediately.
 */
public class CambiumPreferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

	public CambiumPreferencePage() {
		super(GRID);
	}

	@Override
	public void init(IWorkbench workbench) {
		setPreferenceStore(new ScopedPreferenceStore(InstanceScope.INSTANCE, CambiumPreferences.NODE));
		setDescription(Messages.pref_description);
	}

	@Override
	protected void createFieldEditors() {
		addField(new StringFieldEditor(CambiumPreferences.NS_URI_BASE, Messages.pref_nsUriBase, getFieldEditorParent()));
		addField(new StringFieldEditor(CambiumPreferences.HOST, Messages.pref_host, getFieldEditorParent()));
		addField(new RadioGroupFieldEditor(CambiumPreferences.RENAME_MATCHER, Messages.pref_renameMatcher, 3,
				new String[][] { { Messages.migrator_radio_heuristic, "heuristic" },
						{ Messages.migrator_radio_compare, "compare" }, { Messages.migrator_radio_all, "all" } },
				getFieldEditorParent(), true));
		addField(new BooleanFieldEditor(CambiumPreferences.WIRE_PLUGIN_XML, Messages.pref_wirePluginXml,
				getFieldEditorParent()));
		addField(new StringFieldEditor(CambiumPreferences.PLUGIN_XML_PATH, Messages.pref_pluginXmlPath,
				getFieldEditorParent()));
		addField(new RadioGroupFieldEditor(CambiumPreferences.FREEZE_BUMP_INCREMENT, Messages.pref_freezeBumpIncrement,
				2, new String[][] { { Messages.pref_increment_major, CambiumPreferences.INCREMENT_MAJOR },
						{ Messages.pref_increment_minor, CambiumPreferences.INCREMENT_MINOR } },
				getFieldEditorParent(), true));

		String[][] severities = {
				{ Messages.pref_severity_default, CambiumPreferences.SEV_DEFAULT },
				{ Messages.pref_severity_error, "error" },
				{ Messages.pref_severity_warning, "warning" },
				{ Messages.pref_severity_info, "info" },
				{ Messages.pref_severity_ignore, "ignore" } };
		for (String category : ProjectCheckEngine.CATEGORIES) {
			addField(new ComboFieldEditor(CambiumPreferences.SEVERITY_PREFIX + category, checkLabel(category),
					severities, getFieldEditorParent()));
		}
	}

	@Override
	public boolean performOk() {
		boolean ok = super.performOk();
		if (ok) {
			recheckEModelProjects();
		}
		return ok;
	}

	/** Re-runs the EModel builder on every EModel-natured project so severity changes take effect now. */
	private static void recheckEModelProjects() {
		IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
		WorkspaceJob job = new WorkspaceJob(Messages.job_recheck) {
			@Override
			public IStatus runInWorkspace(IProgressMonitor monitor) throws CoreException {
				for (IProject project : projects) {
					if (project.isAccessible() && project.hasNature(EModelNature.NATURE_ID)) {
						project.build(IncrementalProjectBuilder.FULL_BUILD, EModelBuilder.BUILDER_ID, null, monitor);
					}
				}
				return Status.OK_STATUS;
			}
		};
		job.setUser(false);
		job.schedule();
	}

	/** The display label for a check category — shared with the project properties page. */
	static String checkLabel(String category) {
		switch (category) {
		case ProjectCheckEngine.CAT_LINEAGE:
			return Messages.pref_check_lineage;
		case ProjectCheckEngine.CAT_MISSING_MIGRATOR:
			return Messages.pref_check_missingMigrator;
		case ProjectCheckEngine.CAT_COVERAGE:
			return Messages.pref_check_coverage;
		case ProjectCheckEngine.CAT_STUB:
			return Messages.pref_check_stub;
		case ProjectCheckEngine.CAT_BASELINE:
			return Messages.pref_check_baseline;
		case ProjectCheckEngine.CAT_EVOLUTION:
			return Messages.pref_check_evolutionResource;
		case ProjectCheckEngine.CAT_MISSING_TEST:
			return Messages.pref_check_missingTest;
		case ProjectCheckEngine.CAT_TERMINAL_URI:
			return Messages.pref_check_terminalUri;
		case ProjectCheckEngine.CAT_RUNTIME_ADAPTER:
			return Messages.pref_check_runtimeAdapter;
		case ProjectCheckEngine.CAT_ARTIFACT_DRIFT:
			return Messages.pref_check_artifactDrift;
		case ProjectCheckEngine.CAT_GENERATED_CODE:
			return Messages.pref_check_generatedCode;
		case ProjectCheckEngine.CAT_CORPUS:
			return Messages.pref_check_corpus;
		case ProjectCheckEngine.CAT_RESOURCE_OPTIONS:
			return Messages.pref_check_resourceOptions;
		case ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION:
			return Messages.pref_check_frozenCustomization;
		default:
			return category;
		}
	}
}
