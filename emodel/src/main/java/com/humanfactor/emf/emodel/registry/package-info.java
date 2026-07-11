/**
 * The <b>global registries and discovery</b> that let the runtime find a step's migrator (and a
 * lineage's evolution) by nsURI, in both Eclipse and standalone.
 * <ul>
 * <li>{@link com.humanfactor.emf.emodel.registry.IMigrator} and its {@code Registry} — the SPI every
 * migrator implements and the map ({@code IMigrator.Registry.INSTANCE}) the upgrade path looks
 * migrators up in, keyed by source-package nsURI. {@link com.humanfactor.emf.emodel.registry.IMigratorRegistry}
 * is the class-loader-aware implementation.</li>
 * <li>{@link com.humanfactor.emf.emodel.registry.EModelEvolutionRegistry} — the analogous registry
 * of whole evolutions.</li>
 * <li>{@link com.humanfactor.emf.emodel.registry.ClasspathMigratorScanner} — standalone discovery:
 * finds {@code CopierMigrator} subclasses in a given package so a builder can register the chain
 * without a hand-listed set of {@code new XMigrator()} calls.</li>
 * <li>{@link com.humanfactor.emf.emodel.registry.EModelExtensionReader} — the Eclipse counterpart,
 * reading the same declarations from {@code plugin.xml} extension points.</li>
 * </ul>
 * In standalone mode these are populated by the classpath scan in
 * {@link com.humanfactor.emf.util.projectmap.standalone}; in Eclipse, by the platform.
 */
package com.humanfactor.emf.emodel.registry;
