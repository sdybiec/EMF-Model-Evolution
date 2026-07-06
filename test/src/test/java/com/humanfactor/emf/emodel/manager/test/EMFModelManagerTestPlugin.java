package com.humanfactor.emf.emodel.manager.test;

import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.ResourceLocator;

/**
 * The activator class controls the plug-in life cycle
 */
public class EMFModelManagerTestPlugin extends EMFPlugin {

	// The plug-in ID
	public static final String PLUGIN_ID = "com.humanfactor.emf.emodel.manager.test";
	
	/**
	 * Keep track of the singleton.
	 * 
	 */
	public static final EMFModelManagerTestPlugin INSTANCE = new EMFModelManagerTestPlugin();

	/**
	 * Keep track of the singleton.
	 * 
	 */
	private static Implementation plugin;

	/**
	 * Create the instance.
	 * 
	 */
	public EMFModelManagerTestPlugin() {
		super(new ResourceLocator[] {});
	}
	
	/**
	 * Obtains my plug-in identifier.
	 * 
	 * @return my plug-in unique ID
	 */
	public static String getPluginId() {
		if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
			return PLUGIN_ID;
		} else {
			return getPlugin().getBundle().getSymbolicName();
		}
	}

	/**
	 * Returns the singleton instance of the Eclipse plugin.
	 * 
	 * @return the singleton instance.
	 */
	public ResourceLocator getPluginResourceLocator() {
		return plugin;
	}

	/**
	 * Returns the singleton instance of the Eclipse plugin.
	 * 
	 * @return the singleton instance.
	 */
	public static Implementation getPlugin() {
		return plugin;
	}

	/**
	 * The actual implementation of the Eclipse <b>Plugin</b>.
	 */
	public static class Implementation extends EclipsePlugin {
		/**
		 * Creates an instance.
		 */
		public Implementation() {
			super();

			// Remember the static instance.
			//
			plugin = this;
		}
	}
}
