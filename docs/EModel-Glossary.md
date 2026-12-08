# EModel Glossary & Object Model

The vocabulary below is used throughout the code and docs. It is defined once here; the
[Architecture map](EModel-Architecture.md) shows where each type lives, and the package-level
Javadoc (`package-info.java`) covers each package.

## Terms

| Term | What it means |
|---|---|
| **EModelEvolution** | The root object: a model's entire version **lineage**. Contains every `EModel`, the `EPackageEvolution`s, resource descriptors, content handlers, and serialization option keys. This is what an `IEvolutionBuilder` produces and the runtime drives. It holds **one** lineage, that of one root package: two independent models need two evolutions, and two upgraders (or one upgrader, whose `PER_LINEAGE` policy, the default since 2.0, answers per lineage). |
| **EModel** | One **version node** in the lineage: its `versionId`, the package descriptors it depends on, its `ResourceDescriptor`, and its `Migrator` (the edge to the next version). "The 2.1.0 EModel" = the model as it was at 2.1.0. |
| **Migrator** (metamodel) | The **edge** from one `EModel` to the next. Carries `sourceEModelPackageURI`, `targetEModelPackageURI`, a `nextEModel` reference, and `migratorClassName` (the implementation to wire, scan-free). Its `migrate()` delegates to the registered runtime migrator. |
| **IMigrator** (runtime) | The runtime **step implementation** looked up in `IMigrator.Registry` by source nsURI. `CopierMigrator` is the base a hand-written step extends; it drives a `VersionCopier`. (`CopierMigratorOrig`, the earlier directly-set variant, was removed in 2.0.) |
| **VersionCopier** | The **structural transform** of one step: an `EcoreUtil.Copier` that copies a source instance into the *target version's* EPackages, resolving each source type/feature to its counterpart. `NameMatchingVersionCopier` matches by name with rename/move overrides. |
| **EPackageEvolution** | The **per-package** history: every version of one Ecore package, as `VersionedEPackageDescriptor`s (generated and/or dynamic). A single-package model has one; a multi-package model has several. |
| **VersionedEPackageDescriptor** | How a version's Ecore **package is located and loaded**. `GeneratedEPackageDescriptor` → compiled Java classes (resolve by class name); `DynamicEPackageDescriptor` → a bare `.ecore` loaded at runtime. |
| **ResourceDescriptor** | The **serialization format** for a version: content type, resource factory, and load/save options. `Generated…` vs `Dynamic…` mirror the package descriptor kinds. |
| **IEvolutionBuilder** | The **SPI you implement** to declare a lineage. `AbstractEvolutionBuilder` supplies the boilerplate; a subclass fills in `buildPackageEvolutions()`/`buildEModels()`. |
| **UpgradingURIConverter** | The `URIConverter` that makes `getResource(oldUri, true)` **upgrade transparently** — it detects a resource's version and routes it through the upgrader. |
| **EModelEvolutionModelUpgrader** | The **engine** that walks the migrator chain source→target, one step at a time. |
| **`.evolution` file** | A **serialized** `EModelEvolution` (an EMF resource). Lets the runtime read the lineage instead of scanning the classpath; see the [SE Runtime tutorial](EModel-Runtime-Integration-SE-Tutorial.md). |
| **VersionIdentifier** | A comparable semantic version; the ordering that defines the lineage. |
| **GENERATED vs DYNAMIC** | Whether a version's package is available as compiled Java (**generated**) or only as an `.ecore` (**dynamic**). Builders auto-detect from what's on the classpath. |
| **StandaloneProjectMap** | The **standalone bootstrap**: reconstructs the package/migrator registries by scanning the classpath for `plugin.xml`, matching what Eclipse would contribute. |

## Object model

Containment (`◆`→) and key references (`- ->`) among the metamodel types. `EModelEvolution` is the
root you serialize as a `.evolution` file.

```
EModelEvolution
 ├─◆ models          : EModel [1..*]
 │      ├─  versionId : VersionIdentifier
 │      ├─◆ migrator          : Migrator [0..1]   ── nextEModel ──> EModel (the next version)
 │      ├─◆ resourceDescriptor: ResourceDescriptor   (content type + factory + options)
 │      └─  dependentEPackages -─> VersionedEPackageDescriptor [*]
 ├─◆ packageEvolutions : EPackageEvolution [1..*]
 │      ├─◆ generatedEPackageDescriptors : GeneratedEPackageDescriptor [*]  ┐ both are
 │      └─◆ dynamicEPackageDescriptors   : DynamicEPackageDescriptor   [*]  ┘ VersionedEPackageDescriptor
 ├─◆ resourceDescriptors, contentHandlers, optionKeys …
 └   (lineage order is defined by versionId + the migrator edges)
```

The two axes are independent: **`models`** is the version chain (linked by migrators), while
**`packageEvolutions`** is the per-package descriptor history each `EModel` draws its packages from.

## Runtime request lifecycle (load → upgrade)

What happens when an app loads an old-version instance through an upgrading resource set:

```
app: resourceSet.getResource(oldInstance.library, true)
      │
      ▼
UpgradingURIConverter            detect version by nsURI (evolution content handlers)
      │  sourceContentType, targetContentType (most recent)
      ▼
EModelEvolutionModelUpgrader.upgradeModel(...)
      │  load instance under the source version's packages
      │
      │  while (targetVersion > currentVersion):          ← N-step chain, not one transform
      │     migrator = sourceEModel.getMigrator()
      │     nextEModel = migrator.getNextEModel()
      │     migrator.migrate(obj)  ──> IMigrator.Registry.getMigrator(nsURI)   (CopierMigrator)
      │            └─ VersionCopier.copy + copyReferences + copyXMIIDs → finalize
      │     obj = migrated; currentVersion = nextEModel.versionId
      │
      ▼  MigrationValidator (ValidationPolicy: WARN | STRICT | …)
current-version EObject returned to the app
```

Where the migrators come from — three options, same runtime path:

- **classpath scan** — `StandaloneProjectMap` populates `IMigrator.Registry` from `plugin.xml`;
- **generated evolution builder** — `autoWireScannedMigrators` registers each scanned `CopierMigrator`;
- **`.evolution` file (scan-free)** — `ResourceEvolutionSource.load` wires migrators by `migratorClassName`.

See the [SE Runtime Integration tutorial](EModel-Runtime-Integration-SE-Tutorial.md) for the
end-to-end wiring and the scan-vs-read trade-off, and
[Migration Performance](EModel-Migration-Performance.md) for what makes the chain fast or slow.
