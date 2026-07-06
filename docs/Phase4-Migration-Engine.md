# Phase 4 — Migration Engine (VersionCopier)

Implements the copier-based migration engine: a modified `EcoreUtil.Copier` that
migrates a model instance from one version's EPackage(s) to the next, so a
migration developer writes only the *delta* between adjacent versions.

## Pieces (in `emodel`, package `…upgrade.copier`)

| Type | Role |
|------|------|
| `VersionCopier` | Abstract `EcoreUtil.Copier`. Resolves each source `EClass`/feature to the **target package with the same package ID** by navigating the `EModelEvolution` (package evolutions → descriptors), then delegates class/feature matching to subclass hooks. Handles references (skips container uplinks), FeatureMaps, `copyXMIIDs()`, and accumulates `Problem`s instead of failing fast. |
| `AbstractMigrator<C>` | `IMigrator` base driving the `prepare → upgrade → finalize → cleanup` lifecycle. |
| `CopierMigrator` | `AbstractMigrator<VersionCopier>`: `prepare` checks the source nsURI and builds the copier; `upgrade` runs `copy` + `copyReferences` + re-serializes into a target-content-type resource + `copyXMIIDs`; `finalize` delegates to the copier. |
| `NameMatchingVersionCopier` | Abstract name-matcher: maps target classes/features to their source counterparts **by name**, with a rich `copyAttribute` (EEnum literal translation across packages, datatype-compatibility checks) and `mapToDifferentEClass` / `mapToDifferentFeature` fallback hooks for renames. Migration developers subclass it and override only where versions differ. (A test-only concrete `NameMatchingCopierMigrator` wires it for the engine tests.) |

Support types: `MetadataExtractor` (+ `BaseMetadataExtractor` and the concrete
`URISegmentMetadataExtractor`, which reads package ID / version / scheme+host from
fixed nsURI segment offsets), `EMFModelUtil` (recursive EPackage lookup by nsURI
or package ID), `Problem` / `UpgradeProblem`, `ReflectiveException`.

## How target resolution works

```mermaid
flowchart LR
    SRC["source EClass<br/>(nsURI = .../RML/1.4.0)"] --> PD["find source descriptor<br/>by EPackage nsURI"]
    PD --> PID["packageId of its<br/>EPackageEvolution (RML)"]
    PID --> TROOT["target EModel's dependent<br/>descriptor with same packageId"]
    TROOT --> TPKG["target EPackage whose<br/>extracted packageId == RML"]
    TPKG --> HOOK["subclass: getMatchingTargetEClass / …Feature"]
```

Because each version has a distinct **nsURI** but a shared **package ID**, the
copier can find the corresponding target class even across renamed namespaces and
into sub-packages.

## Developer workflow

1. Subclass `NameMatchingVersionCopier` (or `VersionCopier` directly) and override
   only where the two versions differ: `copyAttribute` / `mapToDifferentEClass` /
   `mapToDifferentFeature`, plus `getMetadataExtractor` and `finalize`.
2. Wrap it in a `CopierMigrator` whose `createCopier(targetEModel)` returns your
   copier.
3. Register the migrator via the `emodel_migrator` extension point (Phase 2), keyed
   by source nsURI — then it is discoverable in RCP and standalone.

## Verified

`MigrationCopierTest` builds two dynamic packages (v1 → v2, v2 adding a feature),
wires an `EModelEvolution`, and migrates a `Container[items=[a(peer→b), b]]`
instance with `NameMatchingCopierMigrator`. It confirms: the instance is re-typed
into the v2 package; containment and attribute values copy; the `peer`
cross-reference is copied and **re-targeted** to the migrated object; and the
feature added in v2 defaults. 23 emodel tests pass; reactor green.

## Deferred

- `VersionCopier.createEObject` uses `EModelPlugin.INSTANCE.getString(...)`; the
  message keys are in `plugin.properties`. It is only invoked by copiers that
  create objects reflectively by class name.
- Phase 5 wires `CopierMigrator`/the registry into `UpgradingResourceSet` and the
  streaming upgrade pipeline (chain walk across multiple versions).
