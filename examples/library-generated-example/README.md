# Library — generated / type-safe example

The **generated** flavour of the Cambium Library example. The model is **generated Java** (produced by the
per-version genmodels) and instances are upgraded across the whole `0.5.0 → 2.4.0` lineage with a **type-safe**
`VersionCopier` series. Its twin, the *dynamic / reflective* example, evolves the **same** model from `.ecore`
only — comparing the two is the point.

> Walkthrough: [`docs/EModel-Example-Walkthrough-Tutorial.md`](../../docs/EModel-Example-Walkthrough-Tutorial.md)
> follows both examples side by side.

## What's here

- **`src/main/resources/model/…`** — the versioned schema **plus genmodels** (`library.ecore` +
  `library.genmodel` per version, and the Person schema). Reference copies of the definitions that the
  generated Java is produced from. The generated Java itself, and the `plugin.xml`
  (`dynamic_package` + `generated_package`) that registers it, live in the reused **`test.model`** corpus
  bundles this example depends on.
- **`src/main/java/…/upgrade/`** — the **type-safe** copier series. `BaseLibraryVersionCopier` extends the
  framework's `NameMatchingVersionCopier`; each per-step copier casts to the generated classes
  (`library200.Library`, `library215.person105.Person`, …) and manipulates them type-safely. Same scenarios
  as the dynamic example — books split (`V1_1_0`), Car-Talk patrons (`V2_0_0`), `memberId` + nested-Person
  versioning (`V2_1_0`), Person externalised (`V2_1_5`), FeatureMap merge + `pages` retype (`V2_3_0`) — but
  expressed against generated types instead of `ReflectiveEMFUtils`.
- **`src/main/java/…/migrator/`** — the nine `CopierMigrator`s, discovered and linked by the evolution
  builder's package scan.
- **`src/main/java/…/runtime/`** — `LibraryGeneratedEvolutionBuilder` (the lineage over the **generated**
  packages), the `LibraryUpgrade` facade, and `LibraryBatchUpgradeConfigurer` (adapts the example to
  `BatchUpgradeCli`).
- **`instances/gutenberg-0.5.0.library`** — a ~4 MB real instance at the oldest version.

## Why it reuses `test.model`

The generated model (packages `library050 … library240`, `person*`, the version-free "living" model) is
exactly the corpus the framework's own tests ship in the `test.model` / `test.model.library` bundles. Rather
than duplicate ~170 generated files, this example **depends on those bundles** and contributes the type-safe
migration layer on top — the same architecture the corpus itself uses (a generated-model bundle + a consumer).
The genmodels are copied here as reference so the "genmodel → generated code" story is visible in the example.

## Run it

Upgrade a single instance to the tip through the facade (see `LibraryGeneratedUpgradeTest`):

```java
LibraryUpgrade upgrade = new LibraryUpgrade();
UpgradingURIConverter converter = upgrade.createConverter(ValidationPolicy.WARN);
// … createInputStream(sourceURI, {OPTION_TARGET_MODEL_CONTENT_TYPE: upgrade.getTerminalContentType()}) …
```

Upgrade a **single** instance and print its per-instance metrics (versions traversed, object count, per-step
timing) + validation summary, with a live progress monitor:

```
java com.humanfactor.emf.upgrade.SingleUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.generated.runtime.LibraryBatchUpgradeConfigurer \
    --input ./instances/gutenberg-0.5.0.library --output ./gutenberg-2.4.0.library
```

Batch-upgrade a directory of instances (per-file report with timings + failure isolation):

```
java com.humanfactor.emf.upgrade.BatchUpgradeCli \
    --configurer com.humanfactor.emf.emodel.example.library.generated.runtime.LibraryBatchUpgradeConfigurer \
    --input ./instances-old --output ./instances-new
```

## Packaging note — the legacy / living / migration split

A production generated model is often split into **legacy** (frozen generated types per version), **living**
(the tip), and **migration** (the copiers) bundles, which the freeze-and-bump tooling produces and the
runtime-integration tutorials cover. This example ships the flat corpus (all versions in one place, as
`test.model` does) to keep it reactor-buildable and focused on the type-safe upgrade; the split is a
packaging option layered on the same code, not a different upgrade story.

## How it differs from the dynamic example

|                    | generated (this)                          | dynamic / reflective                     |
|--------------------|-------------------------------------------|------------------------------------------|
| Model              | generated Java (genmodel-driven)          | `.ecore` only, loaded dynamically         |
| Copiers            | type-safe (generated classes)             | reflective (`ReflectiveEMFUtils`)         |
| Codegen            | committed generated code (reused)         | none                                      |

Both migrate the identical corpus over the identical scenarios — only the copier style and model form change.
