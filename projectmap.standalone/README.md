# projectmap.standalone — the standalone bootstrap

`com.humanfactor.emf.util.projectmap.standalone` — outside Eclipse there is no plugin registry, so
this module reconstructs the equivalent state by **scanning the classpath**.

- `StandaloneProjectMap` / `StandaloneProjectScanner` — walk every entry on `java.class.path`, read
  each project/jar's `plugin.xml`, and populate a resource set's package and resource-factory
  registries, the `platform:` URI maps, the genmodel-location map, and the global migrator/evolution
  registries — matching what Eclipse would contribute.
- `EModelRegistrySetup.initialize(resourceSet)` — the one call a standalone app makes to get all of
  that.

The scan is **O(number of jars)** and can dominate startup on a large classpath. The scan-free
alternative — reading a serialized `.evolution` file — lives in `emodel`'s `ResourceEvolutionSource`;
the trade-off is measured by `ClasspathScanBenchmarkTest` in the `test` module and documented in the
[SE Runtime Integration tutorial](../docs/EModel-Runtime-Integration-SE-Tutorial.md).

Depends on `emodel`; packaged as an OSGi bundle. Since 2.0 the bundle has no activator and imports nothing of
Eclipse's, so it resolves and starts in any OSGi framework; it logs through SLF4J. See the [Architecture map](../docs/EModel-Architecture.md).
