# projectmap — project map for Eclipse + standalone

`com.humanfactor.emf.util.projectmap` — a `ProjectMap` usable in **both** the Eclipse platform and
standalone. It extends the standalone bootstrap so `platform:/plugin`, `platform:/resource`, and
registered nsURIs resolve consistently in either environment.

- `ProjectMap` / `ProjectScanner` / `ProjectDescriptor` — the platform-aware map and its scanner.

For the pure-standalone (no Eclipse) variant that reconstructs registries by scanning
`java.class.path`, see [projectmap.standalone](../projectmap.standalone/README.md). Depends on
`emodel` and `projectmap.standalone`; packaged as an OSGi bundle. See the
[Architecture map](../docs/EModel-Architecture.md).
