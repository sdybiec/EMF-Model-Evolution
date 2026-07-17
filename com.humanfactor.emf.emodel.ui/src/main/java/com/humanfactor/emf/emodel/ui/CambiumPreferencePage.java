package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.jface.preference.RadioGroupFieldEditor;
import org.eclipse.jface.preference.StringFieldEditor;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

/**
 * The <b>Cambium</b> workspace preference page: the one place to set the defaults the authoring wizards
 * seed from — the {@code nsURI} base and host for new projects, the rename matcher for New Migrator,
 * and whether (and where) migrators are wired into {@code plugin.xml}. Backed by a
 * {@link ScopedPreferenceStore} over {@link CambiumPreferences#NODE}, so values land in the same
 * {@code InstanceScope} node {@link CambiumPreferences} reads.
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
	}
}
