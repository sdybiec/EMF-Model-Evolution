/**
 * The <b>standalone (non-Eclipse) bootstrap</b>: outside the Eclipse platform there is no plugin
 * registry, so this package reconstructs the equivalent state by scanning the classpath.
 * <p>
 * {@link com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectMap} (driven by
 * {@link com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectScanner}) walks every entry
 * on {@code java.class.path}, reads each project folder / jar's {@code plugin.xml}, and populates a
 * resource set's package and resource-factory registries, the {@code platform:/plugin}↔{@code
 * platform:/resource} URI maps, the genmodel-location map, and the global migrator/evolution
 * registries — exactly what Eclipse would have contributed.
 * {@link com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup#initialize(org.eclipse.emf.ecore.resource.ResourceSet)}
 * is the one call a standalone app makes to get all of that.
 * <p>
 * The scan is O(number of jars) and can dominate startup on a large classpath; the {@code emodel}
 * module's {@code ResourceEvolutionSource} is the scan-free alternative that reads a serialized
 * {@code .evolution} instead (see {@code ClasspathScanBenchmarkTest} for the measured contrast).
 */
package com.humanfactor.emf.util.projectmap.standalone;
