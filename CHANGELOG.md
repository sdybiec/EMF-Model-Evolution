# Changelog

All notable changes to Cambium (the EMF Model Evolution framework) are recorded here. The format
follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project follows
[Semantic Versioning](https://semver.org) for its public API — see
[`docs/EModel-Versioning-and-API-Policy.md`](docs/EModel-Versioning-and-API-Policy.md) for what
"public API" means and the compatibility contract.

This changelog begins at 4.2.0; for earlier history see the git log.

## [Unreleased]

### Added
- **`emf-codegen-maven-plugin` can generate through other generator adapter factories.** Two new
  parameters on `generate` and `generate-all`: `generatorAdapterFactories` names
  `GeneratorAdapterFactory` classes to register for the GenModel package in place of EMF's
  `GenModelGeneratorAdapterFactory`, and `generatorClasspath` names jars or class directories they load
  from, besides the plugin's dependencies. This is how templates precompiled into a library reach a
  build: a factory's adapters name the classes. (A genmodel's dynamic templates are compiled by the
  plugin itself; see *Fixed*.) A factory is created from a `DESCRIPTOR` it declares itself, or from its
  no-argument constructor, and an unloadable class, a class that is not a factory, and a missing
  classpath element are each refused with the remedy. `GenerationEngine.run` gains a six-argument
  overload; the four-argument one is unchanged. Covered by `CodegenAdapterFactoryJourneyTest`, whose
  factories are compiled into a directory on no class path but `generatorClasspath`.

### Fixed
- **`emf-codegen-maven-plugin`'s `forceOverwrite` did nothing.** The engine set EMF's option on the generator, and
  EMF's `GenModelGeneratorAdapterFactory` copies the genmodel's own `forceOverwrite` over it when generation starts,
  so the genmodel's value (by default `false`) always won. A read-only generated file then stayed stale, its new
  content went into a hidden `.<name>.new` beside it, and the build reported success. The parameter is now set on
  the loaded genmodel, as EMF's own headless `Generator` application does, and overrides the genmodel's value; the
  default, `true`, now takes effect, so **a read-only generated file is made writable and regenerated**. With
  `false`, the plugin warns, naming each file left as it was. The parameter's description said it overwrote "where
  JMerge would otherwise skip", which is not what EMF's option does; it is about read-only files only. Covered by
  `CodegenForceOverwriteJourneyTest`, which needs a user that cannot write a read-only file and says so as root.
- **`emf-codegen-maven-plugin` emptied generated code, with a successful build, for a genmodel that sets
  `dynamicTemplates`.** EMF copies the attribute into the generator's options, which then skip the precompiled
  templates; outside a running Eclipse `JETEmitter` compiles nothing, so every template generated an empty
  string. Into an empty directory that wrote empty files; in place, JMerge merged the empty source into the
  existing files and removed every `@generated` member (a 59,448-byte generated editor came back as 5,825 bytes).
  The plugin now **compiles such a genmodel's templates itself**, as Eclipse does, so `templateDirectory` means in
  a Maven build what it means in the IDE: whole templates and include files, icons and merge rules, from the
  directory first and EMF's own templates after. Each adapter's own template path is compiled with `JETCompiler`
  and the JDK's compiler, or ECJ on a JRE, before anything is written; a template that does not compile, or a
  template directory with no `uriMappings` entry, fails the run, naming it. With no template directory the
  compiled templates generate byte-identical output to the precompiled ones. The new `ignoreDynamicTemplates`
  (`emf.ignoreDynamicTemplates`) generates from the precompiled templates instead, with a warning, leaving the
  genmodel file as it is. And any run that writes an empty file now fails, naming it, which catches a precompiled
  template class that could not be loaded. `GenerationEngine.run` gains an eight-argument overload. Covered by
  `CodegenDynamicTemplatesJourneyTest`, ten tests, each of whose nine guarded behaviours was falsified once.
- **`emf-codegen-maven-plugin`'s `uriMappings` could not be written.** It was a `Map`, and Maven takes a `Map`
  parameter's keys from XML element names, which cannot hold a URI's `:` and `/`. The README's own example was a POM
  Maven refuses to parse ("Non-parseable POM … expected > to end empty tag"). The parameter is now a
  `java.util.Properties`, written as `<property><name>platform:/plugin/x/</name><value>file:…</value></property>`.
  Checked end to end: a genmodel whose `.ecore` is referenced only through `platform:/plugin/…` fails without a
  mapping (unresolved reference) and generates with one. No configuration could have used the old form for a URI,
  so nothing that worked before breaks.

## [4.2.3] — 2026-10-06

### Fixed
- **`VersionCopier.copyXMIIDs` threw instead of reporting when a graph is in no resource.** The
  method falls into an `else` branch whenever either side is not an `XMIResource`, and that branch
  exists to log why the XMI ids could not be carried over. It built its message with
  `original.eResource().getURI()`, which is a `NullPointerException` whenever the source is in no
  resource at all — and that is the ordinary case for an in-memory upgrade, since
  `IMigrator.migrate(EObject, Monitor)` takes an object rather than a resource. The effect was a
  migration failing in its *reporting* path after `copy()` and `copyReferences()` had both
  succeeded. The branch now names the side and says either which resource is not an `XMIResource` or
  that the object is in no resource, and copies no ids either way.

### Changed
- **EMF Edit layer aligned to the 2.43.0 train.** `org.eclipse.emf.edit` (2.23.0) and
  `org.eclipse.emf.ecore.edit` (2.15.0) are now managed in `emodel-parent` alongside the core and
  codegen artifacts, so generated `*.edit`/`*.editor` code compiles against a coherent,
  Central-resolvable set. The niche `org.eclipse.emf.ecore.change.edit` (2.10.0) is not published to
  Maven Central, so it stays a p2-mirror-only satellite and is intentionally left unmanaged — the
  default build remains Central-only.

## [4.2.1] — 2026-09-19

The first **published** release (to this repository's GitHub Packages Maven registry). It bundles the
4.2.0 baseline described below with the production-readiness work (PR-1 … PR-11 and large-model safety).

### Added
- **Large-model safety: cancellation + pre-flight size guard** — a chained upgrade now honours its
  `Monitor`: `setCanceled(true)` stops it at the next checkpoint (between version steps, before load/save)
  with a `MigrationCancelledException` instead of running the whole chain; `BatchUpgrader` stops between (and
  during) files on a cancelled `Options.monitor`. A `ResourceBudget` size guard refuses or warns on an
  instance larger than a configurable limit *before* the full-DOM load — `batch-upgrade`/`SingleUpgradeCli`
  gain `--max-bytes <n>` and `--on-oversize refuse|warn`, and `SingleUpgradeCli --measure-heap` reports the
  run's approximate peak heap so a limit can be sized from measurement. The engine remains full-DOM/in-memory
  (not out-of-core); see `docs/EModel-Large-Models.md` for the memory model, limits, and the partitioned/
  out-of-core follow-up.
- **Non-XMI instance formats** — a format-agnostic migration entry point,
  `EModelEvolutionModelUpgrader.upgrade(EObject, EModel, EModel, Monitor)`, upgrades an already-loaded object
  and returns the upgraded object, leaving load/save to the caller's `Resource.Factory`. The same migration
  therefore runs over any EMF-supported serialization — XMI, EMF **binary** (`BinaryResourceImpl`), JSON (with
  an EMF-JSON factory), or a custom factory — because the copier chain operates purely on `EObject`s.
  `findEModelForInstance(EObject)` resolves the source version from a loaded object's nsURI (the byte-peeking
  version detection is XML-only). Demonstrated by `MultiFormatUpgradeTest` (a binary instance upgrades
  data-equivalently to the in-memory path). See `docs/EModel-Instance-Formats.md`.
- **Example content provenance** — `docs/EModel-Example-Provenance.md` records that the worked examples and
  test corpus use the in-house `http://www.humanfactor.com/Library` model (no third-party license), while the
  brown-field *Extended Library* on-ramp is derived from Eclipse EMF's `org.eclipse.emf.examples.library`
  sample and carries EPL-2.0 provenance (now attributed at the source).
- **Migration scenario breadth + per-step test scaffolding** — the `MigrationScenario` taxonomy gains three
  first-class kinds: `feature-deletion` (name-matching drops an unmatched feature *silently* — the stub is
  where you make the loss intentional or salvage the value), `split-one-to-many` (one source object fans out
  into several target objects, stubbing `copyContainment`), and `cross-model-reference-rewrite` (re-point a
  non-containment reference across models, stubbing `copyReference`). `new-migrator` now also scaffolds a
  runnable, isolated JUnit test per migrator (`-Demf.generateTest`, on by default; `-Demf.testOutputDirectory`)
  that asserts the step declares the exact source/target nsURIs — catching a transposed/wrong-version wiring
  bug that would otherwise silently skip the step. The schema-level `check-coverage`
  (`MigrationCoverageEngine`) already flags a changed feature the copier never mentions.
- **Observability: run ids, machine-readable metrics, audit trail** — every batch run is stamped with a
  correlation id (`run-<UTC instant>-<hex>`, echoed in the log, the manifest, and the report) and writes a
  machine-readable JSON audit record (`run-audit.json`: run id, start/finish, counts, per-file outcome;
  `--audit <file>` / `--no-audit`). A new `MetricsExporter` renders `MigrationMetrics` and
  `BatchUpgradeReport` as JSON or CSV for a dashboard/pipeline; `SingleUpgradeCli --metrics <file>` exports
  a run's per-step timing. Handled, recovered conditions on the migration path now log at WARN rather than
  ERROR. See [`docs/EModel-Observability.md`](docs/EModel-Observability.md).
- **Verified backup + restore** — `batch-upgrade --backup` now records each backed-up file's SHA-256 in
  a `backup-manifest.tsv` and verifies the copy before overwriting the original (a source whose backup
  can't be verified is failed, never overwritten). The new `RestoreCli` restores the exact pre-upgrade
  bytes from a backup directory and verifies them against the manifest — a one-command rollback.
- **Structured batch failures + dead-letter sink** — a batch failure is now a `BatchFailure` record
  (category: LOAD/MIGRATION/VALIDATION/IO, exception type, message, and the validation `Diagnostic`
  when applicable) rather than a bare string. `BatchUpgrader` gains `--dead-letter <dir>` (each failed
  input is copied aside with a `.error.txt` diagnosis) and `--abort-on-failure` (stop instead of
  isolating). `BatchUpgradeReport.getFailures()` exposes the structured records; `getFailed()` is
  retained.
- **Instance-level migration verification** — a `MigrationInvariant` SPI plus a built-in
  `ReferentialIntegrityInvariant` (no dangling references left behind), run by `MigrationValidator`
  under the existing `ValidationPolicy` (a violation is an error `STRICT` isolates and `WARN` logs).
  The examples' data-equivalence check is promoted into a reusable `InstanceComparison` API
  (structural equality up to set-order, plus data-equivalence).
- **Two worked example projects** (`examples/library-dynamic-example`,
  `examples/library-generated-example`): the same Library model evolved `0.5.0 → 2.4.0` two ways —
  reflective/`.ecore`-only vs. type-safe/generated — sharing one corpus and one companion tutorial
  (`docs/EModel-Example-Walkthrough-Tutorial.md`). Each has a golden-verified acceptance test.
- **`SingleUpgradeCli`** — a single-instance command-line entry point (sibling to `BatchUpgradeCli`)
  that upgrades one instance to the tip and prints the per-instance `MigrationMetrics` (versions
  traversed, object count, per-step timing) and validation summary, with a live progress monitor.
- **Recoverable batch upgrades** — `BatchUpgrader` now writes every output atomically (temp file +
  atomic rename) and adds `--dry-run`, `--resume`, `--backup <dir>`, and a machine-readable run
  manifest (`upgrade-manifest.tsv`) recording each file's outcome.
- **`SecureXml`** hardening utility, wired into every place the framework parses an instance
  (version detection, EMF load, classpath scanning): DOCTYPE declarations disallowed, external
  entities and external-DTD loading off, secure processing on — closing XXE and entity-expansion
  (billion-laughs) vectors for untrusted instances.
- **Production-readiness roadmap** (`docs/EModel-Production-Readiness-Roadmap.md`) tracking the
  remaining work to make the framework adoptable (PR-1 … PR-11).

### Changed
- The global discovery registries (`EModelEvolutionRegistry`, `IMigratorRegistry`) are now backed by
  `ConcurrentHashMap`, so concurrent bootstrap/discovery of several evolutions in one JVM cannot
  corrupt the shared maps. The upgrade hot path was already context-scoped (each upgrade resolves off
  its own `EModelEvolution` + `ResourceSet`); see the isolation contract in the versioning policy.
- `UpgradingURIConverter` exposes `getModelUpgrader()` so a caller can read back a run's metrics /
  validator after `createInputStream`.

### Security
- Untrusted-instance XML parsing is hardened against XXE and entity-expansion DoS (see `SecureXml`).

## [4.2.0] — baseline (folded into 4.2.1)

The first version tracked in this changelog; it was never published on its own — its capabilities ship
as part of the first published release, 4.2.1. Established capabilities (not exhaustively re-listed
above): the chained-migration runtime (version detection → per-step copier → validation policy →
metrics), dynamic and generated model support, brown-field adoption and freeze-and-bump, the
authoring tooling (`adopt`, `add-version`, `diff-versions`, `check-coverage`, `new-migrator` with
rename detection, `reconcile-migrator`, `generate-runtime`, `doctor`, `lineage-doc`), the Eclipse
tooling (wizards, Lineage view, marker quick-fixes, batch-upgrade launch), the Maven archetype, the
Tycho feature + p2 update site, and the batch/single CLIs.

[Unreleased]: https://github.com/sdybiec/emf-model-evolution/compare/v4.2.3...HEAD
[4.2.3]: https://github.com/sdybiec/emf-model-evolution/compare/v4.2.1...v4.2.3
[4.2.1]: https://github.com/sdybiec/emf-model-evolution/releases/tag/v4.2.1
