package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.ResourceLocator;

/**
 * The central singleton for the EModel framework. Follows the standard EMF
 * plugin pattern: a plain {@link EMFPlugin} usable standalone, with a nested
 * {@link Implementation} that activates as an Eclipse plugin when running in
 * OSGi. {@code EModelPlugin.IS_ECLIPSE_RUNNING} (inherited) discriminates the
 * two environments.
 */
public final class EModelPlugin extends EMFPlugin {

	public static final EModelPlugin INSTANCE = new EModelPlugin();

	private static Implementation plugin;

	public EModelPlugin() {
		super(new ResourceLocator[] {});
	}

	@Override
	public ResourceLocator getPluginResourceLocator() {
		return plugin;
	}

	/**
	 * @return the Eclipse plugin singleton, or {@code null} when running
	 *         standalone (outside OSGi).
	 */
	public static Implementation getPlugin() {
		return plugin;
	}

	/**
	 * The class loader used to resolve generated EPackage / resource-factory
	 * implementation classes by name (see
	 * {@code GeneratedEPackageDescriptorImpl#loadEPackageClass}). Prefers the
	 * thread context class loader — which callers may set to an isolated loader —
	 * falling back to the loader that loaded this plugin.
	 *
	 * @return a non-{@code null} class loader.
	 */
	public ClassLoader getClassLoader() {
		ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
		return contextLoader != null ? contextLoader : getClass().getClassLoader();
	}

	/**
	 * The actual Eclipse <b>Plugin</b> implementation, instantiated only when the
	 * bundle is activated in an OSGi runtime.
	 */
	public static class Implementation extends EclipsePlugin {
		public Implementation() {
			super();
			plugin = this;
		}
	}
}
