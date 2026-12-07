# Library — dynamic / reflective example

The **dynamic** flavour of the Cambium Library example. The model is loaded from `.ecore` files only — no
generated Java — and instances are upgraded across the whole `0.5.0 → 2.4.0` lineage with a **reflective**
`NameMatchingVersionCopier` series. Its twin, the *generated / type-safe* example, evolves the **same** model
with type-safe copiers; comparing the two is the point.

> Walkthrough: [`docs/EModel-Example-Walkthrough-Tutorial.md`](../../docs/EModel-Example-Walkthrough-Tutorial.md)
> follows both examples side by side.

## What's here

- **`src/main/resources/model/…`** — the versioned schema corpus (`library.ecore` per version, plus the
  external `Person/1.1.0` and `Person/1.1.1` schemas). Projected from `test.model` by
  `LibraryExampleScaffold`. Ten Library versions; `2.3.0` and `Person/1.1.1` come from the version-free
  "living" model.
- **`src/main/resources/plugin.xml`** — registers every version as an EMF `dynamic_package` (the Eclipse
  discovery path). No `content_parser`/generated resource factory: instances load reflectively.
- **`src/main/java/…/upgrade/`** — the reflective copier series. `BaseLibraryVersionCopier` extends the
  framework's `NameMatchingVersionCopier` (structural name-matching copy); each per-step copier overrides
  only the hooks for its schema change, expressed with `ReflectiveEMFUtils` / `EcoreUtil` — never generated
  types. The interesting steps: books → borrowed/returned split (`V1_1_0`), Car-Talk patrons (`V2_0_0`),
  `memberId` + nested-Person versioning (`V2_1_0`), Person externalised (`V2_1_5`), and the FeatureMap
  containment merge + `pages` retype (`V2_3_0`).
- **`src/main/java/…/migrator/`** — the nine `CopierMigrator`s. Each self-describes its source/target nsURIs;
  the evolution builder discovers and links them by scanning this package.
- **`src/main/java/…/runtime/`** — `LibraryDynamicEvolutionBuilder` (all-dynamic lineage sourced from the
  ecore directory), the `LibraryUpgrade` facade (the one seam an app uses), and
  `LibraryBatchUpgradeConfigurer` (adapts the example to `BatchUpgradeCli`).
- **`instances/gutenberg-0.5.0.library`** — a ~4 MB real instance at the oldest version, so upgrading it
  exercises the entire chain.

## Run it

Upgrade a single instance to the tip through the facade (see `LibraryDynamicUpgradeTest` for the few lines):

```java
LibraryUpgrade upgrade = new LibraryUpgrade();
UpgradingURIConverter converter = upgrade.createConverter(ValidationPolicy.WARN);
// … createInputStream(sourceURI, {OPTION_TARGET_MODEL_CONTENT_TYPE: upgrade.getTerminalContentType()}) …
```

Upgrade a **single** instance and print its per-instance metrics (versions traversed, object count, per-step
timing) + validation summary, with a live progress monitor:

```
java com.humanfactor.emf.upgrade.SingleUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryBatchUpgradeConfigurer \
    --input ./instances/gutenberg-0.5.0.library --output ./gutenberg-2.4.0.library
```

Batch-upgrade a directory of instances (per-file report with timings + failure isolation):

```
java com.humanfactor.emf.upgrade.BatchUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.dynamic.runtime.LibraryBatchUpgradeConfigurer \
    --input ./instances-old --output ./instances-new
```

## Partitioned: the corpus out-of-core

`LibraryPartitionedUpgradeTest` runs the corpus through
[out-of-core migration](../../docs/EModel-Partitioned-Migration.md):

1. **Partition.** The Gutenberg instance, cut to its first 600 books and their writers, is partitioned by Tessera
   with `ModelPartitioner`, one partition per writer (on `Library.writers`). The books and patrons stay in the
   root.
2. **Migrate.** `PartitionedMigrationDriver` migrates it one partition at a time.
3. **Compare.** The result is compared, object by object and keyed by ID, with the full-DOM migration of the same
   file.

Each migrator declares its locality with `@MigrationLocality`. Under this partitioning every step is L0 but one:

| Step | Locality | Out-of-core |
|---|---|---|
| 0.5.0 → 0.6.0 → 1.0.0 | L0, L0 | runs, in one pass |
| 1.0.0 → 1.1.0 | none: de-duplicates writers across the whole model (L3) | **refused**; migrate past it full-DOM |
| 1.1.0 → … → 2.4.0 | L0 (all seven) | runs, in one pass |

Making 2.3.0 → 2.4.0 partition-safe took two changes, both of which leave the full-DOM result as it was:

- **Setting a book's author.** The book's author is a writer in another partition. The step now reads it without
  resolving and sets it to `counterpart(author)`.
- **Carrying the books' IDs.** The step copies books in `finalize`, after the IDs are carried over, so it now
  carries theirs too.

One difference remains, and it's expected. Full-DOM, that step refills each `Writer.books` through its opposite in
the order the books are merged. Out-of-core, each writer keeps its list in the source order. The books are the
same, so the test compares lists kept by an opposite as sets.

## How it differs from the generated example

|                    | dynamic (this)                          | generated / type-safe                     |
|--------------------|-----------------------------------------|-------------------------------------------|
| Model              | `.ecore` only, loaded dynamically       | `.ecore` + genmodel, generated Java        |
| Copiers            | reflective (`ReflectiveEMFUtils`)       | type-safe (generated classes)              |
| Packaging          | single bundle                           | legacy / living / migration split          |
| Codegen            | none                                     | committed generated code                   |

Both migrate the identical corpus over the identical scenarios — only the copier style and packaging change.
