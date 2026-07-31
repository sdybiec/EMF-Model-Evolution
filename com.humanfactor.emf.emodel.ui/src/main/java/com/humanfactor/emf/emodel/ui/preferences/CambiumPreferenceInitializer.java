package com.humanfactor.emf.emodel.ui.preferences;

import org.eclipse.core.runtime.preferences.AbstractPreferenceInitializer;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;

import com.humanfactor.emf.tools.engine.ProjectCheckEngine;

/**
 * Seeds the {@code DefaultScope} values for the Cambium preferences. Registered via the
 * {@code org.eclipse.core.runtime.preferences} extension so the platform runs it when the node's
 * defaults are first needed; the values mirror {@link CambiumPreferences}' literal fallbacks.
 */
public class CambiumPreferenceInitializer extends AbstractPreferenceInitializer {

	@Override
	public void initializeDefaultPreferences() {
		IEclipsePreferences d = DefaultScope.INSTANCE.getNode(CambiumPreferences.NODE);
		d.put(CambiumPreferences.NS_URI_BASE, CambiumPreferences.DEF_NS_URI_BASE);
		d.put(CambiumPreferences.HOST, CambiumPreferences.DEF_HOST);
		d.put(CambiumPreferences.RENAME_MATCHER, CambiumPreferences.DEF_RENAME_MATCHER);
		d.putBoolean(CambiumPreferences.WIRE_PLUGIN_XML, CambiumPreferences.DEF_WIRE_PLUGIN_XML);
		d.put(CambiumPreferences.PLUGIN_XML_PATH, CambiumPreferences.DEF_PLUGIN_XML_PATH);
		d.put(CambiumPreferences.FREEZE_BUMP_INCREMENT, CambiumPreferences.DEF_FREEZE_BUMP_INCREMENT);
		for (String category : ProjectCheckEngine.CATEGORIES) {
			d.put(CambiumPreferences.SEVERITY_PREFIX + category, CambiumPreferences.SEV_DEFAULT);
		}
	}
}
