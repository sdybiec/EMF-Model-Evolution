# Corpus + Acceptance Harness — adoption & authoritative upgrade subsystem

Brings the canonical Library corpus and acceptance harness into the reactor, and
replaces the interim Phase-5 upgrade reconstructions with the **authoritative**
upgrade subsystem the harness is written against.

> For a developer-level walkthrough of each version step and how to extend the
> tests, see [Library-Evolution-Test-Cases.md](./Library-Evolution-Test-Cases.md).

## New modules (9-module reactor, all green)

| Module | Role |
|--------|------|
| `test.model.library` | current (2.3.0) generated Library + Person model |
| `test.model` | versioned corpus: `libraryNNN`/`personNNN` generated packages + per-version `ecore`/`genmodel`/`gutenberg.library` (terminal version `2.4.0` = `library240`) |
| `test` | the acceptance harness (migrators, copiers, evolution builders, JUnit tests) — **compiles and the acceptance tests pass** (see below) |

## Authoritative upgrade subsystem (replaced the Phase-5 reconstructions)

The harness drives upgrades through the **metamodel `Migrator` chain**, not the
interim registry design. Adopted verbatim from the original attachments:

- `EModelEvolutionModelUpgrader(EModelEvolution)` — walks `eModel.getMigrator()` /
  `getNextEModel()`, calling `migrator.migrate(...)` at each step; loads/saves via
  `EModelEvolutionResourceSet`, honouring per-`EModel` serialization options.
- `com.humanfactor.emf.upgrade.UpgradingURIConverter(IModelUpgrader)` — an
  `ExtensibleURIConverterImpl` that detects the source content type via registered
  content handlers and streams the bytes through the upgrader on read.
- `UpgradingResourceSet` / `BaseResourceSet` / `EModelEvolutionResourceSet` —
  content-type-scoped resource sets.

### Post-migration validation (a first-class pipeline stage)

After the migrator chain produces the target model — and before it is serialized —
`EModelEvolutionModelUpgrader` runs a **`MigrationValidator`** over it: EMF's
`Diagnostician` checks the migrated model is structurally valid (required features set,
bounds/enums legal, generated `EValidator` constraints), turning "the migration ran" into
"the migration produced a valid model". A `ValidationPolicy` governs the outcome:

| Policy | Effect |
|---|---|
| `OFF` | skip validation |
| `WARN` (default) | validate and log the diagnostic summary; never fail |
| `STRICT` | throw `ModelValidationException` (a `ModelEvolutionException`) on an error-level diagnostic |

Configure it with `upgrader.setValidationPolicy(...)`; the last diagnostic is available via
`getMigrationValidator().getLastDiagnostic()`. The default `WARN` keeps existing behaviour
(nothing fails) while making validation a real, always-on step.

### Batch upgrade with error isolation

`BatchUpgrader(UpgradingURIConverter, targetContentType)` upgrades a directory of instances
to a target version through the same pipeline, isolating failures: each file is upgraded
independently, and one that fails to parse, migrate, or (under `STRICT`) validate is recorded
in a `BatchUpgradeReport` (file → reason) and skipped rather than aborting the run. Files
already at the target version pass through unchanged. `report.render()` summarises
`N/total succeeded, K failed`. Combined with a `STRICT` policy, an invalid migration becomes
an isolated per-file failure — exactly what a bulk data migration needs.

#### Batch-upgrade entry point (`BatchUpgradeCli` + `BatchUpgradeConfigurer`)

`BatchUpgrader` needs an `UpgradingURIConverter` that is *already wired* to the application's
evolution — its resource set knows the model's packages and resource factories, its content
handlers know how the version is stamped in each file. That bootstrap is the app's own, so a
generic entry point cannot reconstruct it. The seam is a one-method-plus hook the app implements:

- **`BatchUpgradeConfigurer`** (`com.humanfactor.emf.upgrade`) — `createConverter(ValidationPolicy)`
  returns the fully-wired converter, `getTargetContentType()` the version to upgrade to, and
  `getFileExtension()` the app's default extension. An implementation does the same bootstrap the
  app's interactive upgrade path does, then hands back the converter.
- **`BatchUpgradeCli`** (`com.humanfactor.emf.upgrade`) — a thin `main` that loads a configurer by
  fully-qualified class name and drives the batch:

  ```
  java com.humanfactor.emf.upgrade.BatchUpgradeCli \
      --configurer com.acme.AcmeBatchUpgradeConfigurer \
      --input ./instances-old --output ./instances-new [--ext library] [--strict]
  ```

  `--strict` selects `ValidationPolicy.STRICT` (an invalid migration becomes an isolated per-file
  failure). Exit code is `0` when every matched file upgraded, `1` if any failed (composes into a
  script), `2` on a usage/configuration error. `main` is a shell over `run(Args, PrintStream)`,
  which returns the `BatchUpgradeReport` + exit code so it is driven from a test without spawning a
  process or trapping `System.exit`.

The same seam is exposed as a **Maven goal** for driving a batch upgrade from a build:

```
mvn com.humanfactor.emf:emodel-maven-plugin:batch-upgrade \
    -Demf.configurer=com.acme.AcmeBatchUpgradeConfigurer \
    -Demf.input=./instances-old -Demf.output=./instances-new [-Demf.strict=true]
```

`BatchUpgradeMojo` needs no compile-time dependency on `emodel`: the configurer, the app's model
classes, and the `emodel` runtime all live on the *project's* runtime classpath, so the goal loads
`BatchUpgradeCli` from an isolated child classloader built over
`MavenProject.getRuntimeClasspathElements()` and invokes its `System.exit`-free
`execute(String[], PrintStream)` reflectively (switching the thread context classloader so the
framework's classpath scan sees the project's model contributions). `-Demf.failOnError` (default
`true`) turns a non-zero exit into a `MojoFailureException`.

The corpus proves the seam: **`LibraryBatchUpgradeConfigurer`** (test module) reproduces the
acceptance test's standalone bootstrap and upgrades Library instances to `2.4.0`, and
`BatchUpgradeCliTest` drives `BatchUpgradeCli` end-to-end over a directory of generated 2.3.0
instances plus a corrupt file (5 upgraded, 1 isolated, exit `1`). The goal's own reflective path was
exercised against that classpath (2 curated instances + 1 corrupt → 2/3 upgraded, exit `1`).

New support types created to their call-site contracts: `ProgressMonitorInputStream`,
`EMFUtil.removeDanglingReferences`, `TempURIHandler`, and **`CopierMigratorOrig`**
(the metamodel-`Migrator` copier: `extends MigratorImpl`, drives a `VersionCopier`).
`ResourceLoadException` gained the `(Diagnostic[], VersionIdentifier)` constructor.

The interim Phase-5 `…emodel.upgrade.UpgradingURIConverter` /
`UpgradingResourceSet` (registry-driven, `ContentTypeResolver`-seam) and
`PipelineUpgradeTest` were removed as superseded. The Phase-4 copier engine and
its `MigrationCopierTest` are unaffected.

## Authoritative `VersionIdentifier`

Replaced the reconstruction with the full authoritative version (Eclipse
`Version`-based parsing). Its `(int,int,int)` constructor throws `VersionException`
(the harness relies on this); parse messages resolve through `EModelPlugin` (keys
added to `plugin.properties`). Behaviour note: a 4-component string like
`1.0.0.0` parses to `1.0.0` (extra component ignored) rather than being rejected.

## Scope decisions

- **Excluded** per instruction: the `edocument` package and the two harness files
  that need it (`LibraryModelManagerTestAppl`, `ModelManagerMemoryLeakTest`).
- **Deferred to Phase 8**: the `partition.*` subsystem and the top-level
  `test/` partitioner tests.
- **Dropped**: `GutenbergBookReader` (data-gen tool needing legacy POI + an
  external gutenberg catalog; only a classpath anchor for `TestModelUtil`, which
  was repointed to `CarTalkPersonFactory`).

## Runtime enablement — done; the acceptance gate is green

The acceptance tests now **run and pass** in the reactor. Three Maven/standalone
layout items were wired:

1. **Model-file location** — `TestModelUtil.getTestCommonDirectory()` gained a
   standalone override that honours the `emodel.test.model.dir` system property;
   Surefire points it at the `test.model` module's resources (which contain
   `model/…`), instead of the Eclipse plugin-directory filesystem convention.
2. **Evolution assembly** — standalone `setUp()`'s `ScanningLibraryEvolutionBuilder`
   → ProjectMap classpath scan already discovers the versioned corpus from the
   modules on the test classpath (no change needed).
3. **`suite()`** — repointed from the missing `testSingleStepUpgrade` to the real
   `testStaticCopier`, `testDynamicCopier`, and `testAllSingleStepModelUpgrades`.
   `LibraryModelManagerTests` (an unimplemented stub) is excluded via Surefire.

**Dynamic descriptor lazy resolution.** `DynamicEPackageDescriptorImpl` now
implements the previously-stubbed `loadEPackage()` (via `EPackageUtil.loadEcoreFile`)
and lazily resolves `getEPackage()` from its `ecoreFileURI` on first request — so a
scanned descriptor yields a live `EPackage` standalone without an enclosing resource
set having to load it first. This greened `testDynamicCopier`.

**The gate:** `testAllSingleStepModelUpgrades` upgrades a `gutenberg.library`
across **every** step of the `0.5.0 → 2.4.0` lineage through the full
`UpgradingURIConverter` + `EModelEvolutionModelUpgrader` pipeline (content-handler
version detection, per-step `Migrator`/`VersionCopier`, serialization options) and
asserts each result. The terminal `2.3.0 → 2.4.0` step exercises a **containment
merge** (the FeatureMap `borrowedBooks`/`returnedBooks` group collapses into a single
plain `books` containment) plus an **attribute type change** (`Book.pages` `EInt` →
`EString`) — see [Library-Evolution-Test-Cases.md §2](./Library-Evolution-Test-Cases.md).
With `testStaticCopier` (load + copy a versioned instance) and `testDynamicCopier`
(resolve + copy a dynamically-loaded package) it is the framework's end-to-end proof.
9-module reactor green; the harness now content-verifies all **nine** lineage steps.
