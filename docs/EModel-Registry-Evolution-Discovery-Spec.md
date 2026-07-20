# EModel Registry Evolution Discovery — Specification

Fully-automatic discovery of a model's **evolution** from the runtime scan, so a consumer reads the
whole lineage from the global `EModelEvolution.Registry` with **zero reference to the generated
`<Model>EvolutionBuilder`** — closing the asymmetry with the migrator and package registries, which
are already scan-populated.

## 1. Goal

After the standard bootstrap, `EModelEvolution.Registry.INSTANCE.getEModelEvolution(nsURI)` returns
the model's complete evolution (every version + the migrators between them), **assembled by the
framework from the classpath scan** — even for the first populate. The consumer needs only the model
bundle on the classpath and a namespace string it already knows.

## 2. Current state

- **Packages** → package registry and **migrators** → `IMigrator.Registry.INSTANCE`: populated by
  `StandaloneProjectMap` from `plugin.xml` (`org.eclipse.emf.ecore.dynamic_package`,
  `com.humanfactor.emf.emodel.emodel_migrator`). In Eclipse, the platform populates them from the same
  extension points.
- **Evolution** → `EModelEvolution.Registry.INSTANCE`:
  `StandaloneProjectDescriptor.initializeEvolutionRegistration` registers an entry **only when
  `packageDescriptor.getEvolutionPath() != null`** — i.e. only when the model declares an
  `com.humanfactor.emf.emodel.emodel_evolution` extension pointing at a committed `<model>.evolution`.
  A dynamic model does not ship one, so the registry stays empty and `getEModelEvolution(nsURI)`
  returns `null`.

Today's registry-discovery consumption style works only because `EModelUpgrades` **publishes** the
builder-built evolution into the registry when it wires the model (`install` / `installGlobally` /
`upgradingResourceSet` → `publishEvolution`). That references the generated builder once, at the first
wiring. This spec removes that last reference.

## 3. Why it is hard

1. **The generated `<Model>EvolutionBuilder` encodes model-specific config** the raw registries do not
   carry: the runtime bundle name (`getProjectNames()`), the nsURI-segment offsets
   (`URISegmentMetadataExtractor`), and the instance file extension.
2. **Layering / cycle.** The scan-and-assemble machinery
   (`PluginXMLScanningEPackageEvolutionBuilderFactory`, `AbstractEvolutionBuilder`) lives in
   `evolutionbuilder` / `evolutionbuilder.projectmap`, and `evolutionbuilder.projectmap` depends on
   `projectmap.standalone`. So `projectmap.standalone` — where `EModelRegistrySetup.initialize()` lives
   — cannot call up into it.

## 4. Enabling insight

Constraint #1 mostly dissolves: the framework **already standardizes** the namespace layout as
`http://host/…/packageId/version` (documented on `BaseEvolutionBuilder`, implemented by
`URISegmentMetadataExtractor`). Everything the assembler needs is derivable from data the scan already
holds:

| Builder input                | Source from the scan                                                        |
|------------------------------|-----------------------------------------------------------------------------|
| `getProjectNames()` (BSN)    | `IProjectDescriptor.getName()`                                              |
| `packageId`, `version`       | last two segments of each `IPackageDescriptor.getNsURI()`                    |
| nsURI regex pattern          | the common nsURI prefix (strip the trailing `/version`)                     |
| migrator chain               | `IMigrator.Registry.INSTANCE` (already scan-populated)                       |
| instance file extension      | not needed — the version content handler gates on nsURI, not extension      |

So the assembler is a **generic, parameterized version of the generated builder**, configured entirely
from the scan.

## 5. Design

Two variants. **Variant A is recommended** and is the one being built; **Variant B** is the optional
"fully transparent" upgrade.

### Variant A — explicit framework bootstrap (recommended)

A new entry point in `evolutionbuilder.projectmap` (which already depends on `projectmap.standalone` +
`evolutionbuilder` — **no new dependency, no cycle**):

```java
EModelUpgrades.registerScannedEvolutions();   // framework code, not generated code
```

It:

1. Ensures the scan (`EModelRegistrySetup.initialize()`) — packages + migrators + any declared
   `.evolution`s.
2. Enumerates `StandaloneProjectMap.getProjectDescriptors()`; for each project groups its
   `IPackageDescriptor`s by the `packageId` derived from their nsURIs.
3. For each `(BSN, packageId)` **not already** in `EModelEvolution.Registry.INSTANCE`, builds the
   evolution via a generic `ScanConfiguredEvolutionBuilder` and **publishes** it (reusing the existing
   `EModelUpgrades.publishEvolution`).
4. Idempotent; a declared `.evolution` (or a platform-registered entry) always wins.

Registry-discovery consumption then references no generated code:

```java
EModelUpgrades.registerScannedEvolutions();
EModelEvolution evo = EModelEvolution.Registry.INSTANCE.getEModelEvolution(nsURI);
UpgradingResourceSet rs = new UpgradingResourceSet(evo);
rs.init();
```

**Pros:** no cycle, no SPI, reuses the tested assembly path. **Con:** an explicit framework call, not
automatic on `initialize()`.

### Variant B — transparent, automatic on `initialize()`

Make `EModelRegistrySetup.initialize()` itself populate the evolution registry, via an SPI to cross the
layer boundary:

- `projectmap.standalone` defines `interface ScannedEvolutionContributor`.
- `evolutionbuilder.projectmap` provides the impl (the Variant-A logic), registered via
  `META-INF/services`.
- `StandaloneProjectMap.initializeEvolutionRegistry()` loads contributors with `ServiceLoader` and
  invokes them after the declared-`.evolution` pass.

**Pros:** consumers just call `EModelRegistrySetup.initialize()` and read the registry — fully
transparent. **Con:** SPI machinery + a service registration; `ServiceLoader` across the OSGi /
standalone split needs care (the contributor must no-op when `EMFPlugin.IS_ECLIPSE_RUNNING`, since the
platform already populates).

## 6. New / changed types (Variant A)

1. **`AbstractEvolutionBuilder.buildEModelsFromScan(String packageId)`** *(evolutionbuilder)* — a
   registry-sourced overload of the existing `buildEModelsFromScan(packageId, migratorPackage)`.
   Refactor the current body to `buildEModelsFromScan(packageId, List<IMigrator> migrators)`; the
   existing method passes `ClasspathMigratorScanner.scan(migratorPackage)`, the new one passes the
   migrators from `IMigrator.Registry.INSTANCE`.

2. **`ScanConfiguredEvolutionBuilder extends BaseEvolutionBuilder`** *(evolutionbuilder.projectmap)* —
   the generic twin of the generated builder, taking `(projectName, packageId, nsUriPrefix)` via
   constructor:
   - `getPackageEvolutionBuilderFactory()` → a `PluginXMLScanningEPackageEvolutionBuilderFactory` whose
     `getProjectNames()` returns `[projectName]` and whose `getMetadataExtractor` uses convention
     (last-two-segment) offsets.
   - `getNSURIRegExPattern()` → `nsUriPrefix + "/\\d+\\.\\d+\\.\\d+$"`.
   - `getPackageIds()` → `[packageId]`.
   - `buildEModels()` → `buildEModelsFromScan(packageId)` (registry migrators).

3. **`EModelUpgrades.registerScannedEvolutions()`** *(evolutionbuilder.projectmap)* — the orchestration
   from §5A. Reuses the existing `publishEvolution(evolution)`.

No new module dependencies for Variant A.

## 7. Edge cases & decisions

- **Declared `.evolution` precedence** — never overwrite an entry the platform or a declared
  `.evolution` registered (guard on `containsKey`; how `publishEvolution` already behaves).
- **Multi-package models** — a scan cannot derive cross-package dependencies (the existing
  single-package caveat on `buildEModelsFromScan`). Handle the single-package case; `log` and skip a
  model whose nsURIs resolve to multiple packageIds in one lineage, leaving it to the declared
  `.evolution`.
- **Generated vs dynamic** — `createEModelAutoDetect` already auto-detects per version; both work
  unchanged.
- **Initial version with no migrator** — already handled: it is created; migrators only supply the
  ordering.
- **Strategy-A versionless baseline** — `UpgradingResourceSet` detects versions via the evolution's own
  `PatternContentHandlerDescriptor` (from `buildContentHandler`), which is nsURI-pattern based; a
  version-free baseline nsURI will not match it. Registry-discovery + `UpgradingResourceSet` therefore
  covers the versioned (green-field) case; version-free baselines need the evolution to also carry an
  `EvolutionVersionExtractor` (a follow-on to `buildContentHandler`), or those consumers route through
  `EModelUpgrades.converter`, which already does nsURI-map detection.
- **Idempotency** — safe to call repeatedly; the second call is a no-op via `containsKey`.
- **Cost** — assembly re-runs the plugin.xml scan once per model; acceptable at bootstrap. Feeding
  `StandaloneProjectMap`'s already-parsed descriptors instead of re-scanning is a possible optimization
  but requires bridging scan descriptors to `EPackageEvolution` subtypes — deferred.

## 8. Testing

- **Unit** (evolutionbuilder): `buildEModelsFromScan(packageId)` builds the same chain from the
  registry as the migrator-package scan.
- **Unit** (evolutionbuilder.projectmap): `registerScannedEvolutions()` on the corpus classpath →
  `getEModelEvolution(nsURI)` returns a lineage equal to a builder-built one.
- **Corpus regression** (`ModelVersionUpgradeTest`): upgrade a v0.5.0 instance via a registry-discovered
  evolution (no builder reference), asserting parity with the existing pipeline.
- **Example E2E**: the generated consumer's registry-discovery style switches to
  `EModelUpgrades.registerScannedEvolutions()` (dropping the "bootstrapped by a prior style"
  dependency); the archetype IT proves it on a freshly generated reactor.
- **Eclipse no-op** (Variant B): the contributor does not double-register when `IS_ECLIPSE_RUNNING`.

## 9. Risks

- **Convention lock-in** — the generic extractor assumes `…/packageId/version`. A model with a
  non-standard nsURI layout falls back to the declared-`.evolution` path (acceptable; the framework
  already assumes this convention).
- **Re-scan cost** at bootstrap (mitigated: once per model, cached in the registry).
- **Variant B SPI** across OSGi — the main incremental risk; Variant A avoids it entirely.

## 10. Recommendation & rollout

- **Variant A first** — delivers the user-visible outcome (no generated-code reference in the read
  path) at low risk. Ships behind the existing seam: `publishEvolution` stays as the fallback, so
  nothing regresses on an unsupported model shape.
- **Variant B** only if "automatic on `initialize()`" becomes a hard requirement.
