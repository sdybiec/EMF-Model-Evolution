# Corpus + Acceptance Harness — adoption & authoritative upgrade subsystem

Brings the canonical Library corpus and acceptance harness into the reactor, and
replaces the interim Phase-5 upgrade reconstructions with the **authoritative**
upgrade subsystem the harness is written against.

## New modules (9-module reactor, all green)

| Module | Role |
|--------|------|
| `test.model.library` | current (2.3.0) generated Library + Person model |
| `test.model` | versioned corpus: `libraryNNN`/`personNNN` generated packages + per-version `ecore`/`genmodel`/`gutenberg.library` |
| `test` | the acceptance harness (migrators, copiers, evolution builders, JUnit tests) — **compiles**; tests skipped pending runtime enablement (below) |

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

## Runtime enablement — the remaining "last mile"

The harness compiles and the JUnit-vintage engine runs it; the acceptance tests
are `skipTests` in the reactor until three Maven/standalone-layout items are wired:

1. **Model-file location** — `TestModelUtil` finds `gutenberg.library` via an
   Eclipse plugin-directory filesystem convention (a parent dir named
   `com.humanfactor.emf.emodel.test.model`); the Maven layout serves those files
   from a jar/`target/classes` instead.
2. **Evolution assembly** — standalone `setUp()` builds the `EModelEvolution` via
   `ScanningLibraryEvolutionBuilder` → ProjectMap classpath scanning of the
   versioned corpus, which must discover the corpus on the test classpath.
3. **Stale `suite()`** — `ModelVersionUpgradeTest.suite()` names a
   `testSingleStepUpgrade` method that no longer exists; real tests are
   `testStaticCopier`, `testAllSingleStepModelUpgrades`, etc.

Once these are wired, the acceptance run (`gutenberg.library` upgraded across the
`0.5.0 → 2.3.0` lineage) becomes the framework's end-to-end gate.
