# Phase 2 — Registry Population (migrators & evolutions)

Implements the "declare once, run in both Eclipse RCP and standalone" story for
the registries the migration process depends on, and adds a **migrator registry**
so developers contribute migrators by extension.

## Module layout

The build is now a Maven reactor:

| Module | Bundle | Role |
|--------|--------|------|
| `emodel` | `com.humanfactor.emf.emodel` | Metamodel + the registries (`IMigrator.Registry`, `EModelEvolution.Registry`), migrator base classes, `EModelExtensionReader` |
| `projectmap.standalone` | `com.humanfactor.emf.util.projectmap.standalone` | Classpath scan that populates the registries standalone; `EModelRegistrySetup` facade |
| `projectmap` | `com.humanfactor.emf.util.projectmap` | Eclipse-workspace-aware `ProjectMap` (extends `StandaloneProjectMap`) |

## Registries (in `emodel`)

- `com.humanfactor.emf.emodel.registry.IMigrator` — a light, plain-Java migrator
  (not an `EObject`), instantiable with a no-arg constructor; with nested
  `Registry` (global `INSTANCE`, keyed by **source** nsURI — one migrator per
  source, matching the linear lineage) and `Descriptor` (lazy).
- `AbstractMigrator` / (Phase 4) `CopierMigrator` — base classes; `AbstractMigrator`
  drives the `prepare → upgrade → finalize → cleanup` lifecycle.
- `EModelEvolution.Registry` / `Descriptor` — nsURI → `EModelEvolution`, resolved
  lazily; lets the pipeline find the evolution graph for a loaded instance.

Both registries are global singletons that resolve `Descriptor` wrappers to values
on demand and cache the result.

## Single-source population

```mermaid
flowchart TD
    PX["plugin.xml (per bundle)<br/>emodel_migrator / emodel_evolution<br/>generated_package / content_parser"]
    PX --> ECL["Eclipse: EModelExtensionReader<br/>(IExtensionRegistry)"]
    PX --> STD["Standalone: StandaloneProjectMap<br/>(classpath scan)"]
    ECL --> RM[IMigrator.Registry.INSTANCE]
    ECL --> RE[EModelEvolution.Registry.INSTANCE]
    STD --> RM
    STD --> RE
    STD --> RP[EPackage.Registry]
    STD --> RF[Resource.Factory.Registry]
```

`EModelRegistrySetup.initialize()` (in `projectmap.standalone`) picks the path by
`EModelPlugin.IS_ECLIPSE_RUNNING`.

## Extension points (declared in the `emodel` bundle)

- `com.humanfactor.emf.emodel.emodel_migrator` — `schema/emodel_migrator.exsd`
- `com.humanfactor.emf.emodel.emodel_evolution` — `schema/emodel_evolution.exsd`

A contributing bundle's `plugin.xml`:

```xml
<extension point="com.humanfactor.emf.emodel.emodel_migrator">
   <migrator
         migrator="com.example.rml.Rml140To150Migrator"
         source-package-uri="http://humanfactor.com/RML/1.4.0"
         target-package-uri="http://humanfactor.com/RML/1.5.0"/>
</extension>

<extension point="com.humanfactor.emf.emodel.emodel_evolution">
   <resource uri="http://humanfactor.com/RML/1.5.0" location="model/rml.emodel"/>
</extension>
```

The standalone project-map scan reads the **same** `plugin.xml` off the classpath,
so no separate registration is needed outside Eclipse.

## Developer workflow

1. Write a migrator: implement `IMigrator` (or extend `AbstractMigrator` /
   Phase 4's `CopierMigrator`) with a public no-arg constructor.
2. Declare it via the `emodel_migrator` extension point (source/target nsURI).
3. Look it up: `IMigrator.Registry.INSTANCE.getMigrator(sourceNsURI)` — available
   identically in RCP and standalone.

## Verified

- Reactor builds green; 22 `emodel` tests pass, including `MigratorRegistryTest`
  (descriptor resolution/caching, delegation, `AbstractMigrator` lifecycle).
- The vendored `StandaloneProjectMap` + all handlers compile against the emodel
  API and populate the registries; the emodel bundle packages the two `.exsd`
  schemas and declares both extension points.

## Deferred (next steps)

- `CopierMigrator` + `VersionCopier` (Phase 4 migrator base) — `CopierMigrator`
  depends on `VersionCopier`, which brings the Phase 4 copier infrastructure.
- Wiring `IMigrator.Registry` / `EModelEvolution.Registry` into
  `UpgradingResourceSet` and the upgrade pipeline (Phase 5), replacing/augmenting
  the `EModel.migrator` containment reference.
- An end-to-end standalone scan test (temp `plugin.xml` on the classpath →
  registries), and OSGi bundle-version alignment across the vendored modules.
