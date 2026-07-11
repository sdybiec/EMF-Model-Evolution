# evolutionbuilder.projectmap — plugin.xml-driven package evolutions

`com.humanfactor.emf.emodel.evolutionbuilder.projectmap` — bridges the
[evolution-builder SPI](../evolutionbuilder/README.md) to the
[project-map bootstrap](../projectmap/README.md), so an `EPackageEvolution` can be built from the
package descriptors discovered on the classpath via `plugin.xml` rather than hand-listed.

- `PluginXMLScanningEPackageEvolutionBuilderFactory` — produces per-package evolution builders from
  the scanned project map.
- `PluginEPackageEvolutionBuilder` — builds one package's `EPackageEvolution` from those descriptors.

Depends on `emodel`, `projectmap`, `projectmap.standalone`; packaged as an OSGi bundle. See the
[Architecture map](../docs/EModel-Architecture.md).
