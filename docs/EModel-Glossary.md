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
| **Partition** | One file of a model split up with Tessera: an object, its contents, and links (proxies) to objects in other partitions, under `<base>/partitions/`. See the [partitioned migration guide](EModel-Partitioned-Migration.md). |
| **Out-of-core migration** | Migrating a partitioned model **one partition at a time**, so memory follows the largest partition, not the model. The `PartitionedMigrationDriver` does it offline; `OnLoadUpgrade` does it as an application loads partitions. |
| **Locality (L0–L3)** | How far a migration step reaches, declared with `@MigrationLocality` on its migrator. **L0**: reads and writes only the partition it is given. **L1**: also reads objects in other partitions. **L2**: moves objects to new parents, between partitions. **L3**: works on the whole model (merges, aggregates); refused out-of-core. An undeclared step counts as L3. See [Declare each step's locality](EModel-Partitioned-Migration.md#declare-each-steps-locality) and [How each locality runs](EModel-Partitioned-Migration.md#how-each-locality-runs). |
| **Pass** | One trip of the driver over every partition, through a run of consecutive steps. Each L1 step starts a new pass, since it reads other partitions at its own source version, which only a finished pass leaves them at; an L2 step is a pass of its own. |
| **Partition scope** | The mode of a `VersionCopier` (`enterPartitionScope`) that copies one partition and never resolves a link into another: it carries the link across, as a proxy of the next version's class. |
| **Neighbour reader** | A `NeighbourReader`: how an L1 step reads objects in other partitions, through `VersionCopier.neighbour(proxy)`, at the step's source version, holding a bounded number of partitions (`neighbourBudget`). |
| **MovePlanner / MovePlan** | What an L2 step implements to say, partition by partition, which objects move under which new parent; the driver then moves them through Tessera, which rewrites the links to them. |
| **Upgrade on load** | `OnLoadUpgrade`: migrates each partition as Tessera's manager loads it, so an application sees the target version while the files on disk converge as partitions are saved. |
| **Originals** | The copies of partitions, as they were before an upgrade on load, that its L1 steps read; kept in `.cambium/originals/` beside the model's partitions, in its store if it has one, until the drain completes the model. |
| **Drain** | `OnLoadUpgrade.drain`: upgrades and saves every partition still at an older version, so the model on disk reaches the target. |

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
