package com.humanfactor.emf.util.projectmap.standalone;

import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.registry.EModelExtensionReader;

/**
 * Single entry point that populates the EModel registries the migration process
 * relies on, in either environment:
 * <ul>
 * <li><b>Eclipse/OSGi</b> &mdash; delegates to {@link EModelExtensionReader},
 * which reads the {@code emodel_migrator} and {@code emodel_evolution} extension
 * points from the platform registry.</li>
 * <li><b>Standalone Java SE</b> &mdash; runs a {@link StandaloneProjectMap}
 * classpath scan that reads the same {@code plugin.xml} contributions.</li>
 * </ul>
 * Either way a migrator or evolution is declared once (in {@code plugin.xml}) and
 * becomes available through {@code IMigrator.Registry.INSTANCE} /
 * {@code EModelEvolution.Registry.INSTANCE}.
 */
public final class EModelRegistrySetup {

	private EModelRegistrySetup() {
	}

	/**
	 * Populates the global migrator and evolution registries.
	 */
	public static void initialize() {
		if (EModelPlugin.IS_ECLIPSE_RUNNING) {
			EModelExtensionReader.readAll();
		} else {
			StandaloneProjectMap projectMap = new StandaloneProjectMap();
			projectMap.initializeMigratorRegistry();
			projectMap.initializeEvolutionRegistry();
		}
	}

	/**
	 * Populates the global migrator and evolution registries and, when running
	 * standalone, also configures {@code resourceSet}'s package/resource-factory
	 * registries and URI maps from the classpath scan. In Eclipse those are already
	 * populated by the platform, so only the custom registries are read.
	 */
	public static void initialize(ResourceSet resourceSet) {
		if (EModelPlugin.IS_ECLIPSE_RUNNING) {
			EModelExtensionReader.readAll();
		} else {
			// findOrCreateProjectMap installs the map as a reusable adapter on the
			// resourceSet and runs initializeResourceSet, which already populates the
			// package, resource-factory, genmodel-location, migrator and evolution
			// registries in one classpath scan. (Calling the migrator/evolution inits
			// again here would be redundant, and a fresh, unattached map would re-scan
			// the classpath and be invisible to StandaloneProjectMap.findProjectMap.)
			StandaloneProjectMap.findOrCreateProjectMap(resourceSet);
		}
	}
}
