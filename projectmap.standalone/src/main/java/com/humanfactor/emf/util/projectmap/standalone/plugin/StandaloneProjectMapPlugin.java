package com.humanfactor.emf.util.projectmap.standalone.plugin;

import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.ResourceLocator;

/**
 * The standalone project map's EMF plugin singleton, for its resource locator and log. It has no Eclipse
 * {@code Plugin} behind it, and the bundle no activator, so the bundle runs in any OSGi framework, not only Eclipse:
 * since 2.0, it needs neither Eclipse's runtime nor its workspace.
 */
public final class StandaloneProjectMapPlugin extends EMFPlugin {

	/** The singleton. */
	public static final StandaloneProjectMapPlugin INSTANCE = new StandaloneProjectMapPlugin();

	/** Creates the instance. */
	public StandaloneProjectMapPlugin() {
		super(new ResourceLocator[] {});
	}

	/** {@code null}: there is no Eclipse plugin; EMF then locates resources from this class's own location. */
	@Override
	public ResourceLocator getPluginResourceLocator() {
		return null;
	}
}
