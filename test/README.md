# test — the acceptance harness

`com.humanfactor.emf.emodel.test` — the end-to-end harness that exercises the whole stack against the
[Library corpus](../test.model/README.md). Not shipped; it is the framework's executable spec.

Notable tests (JUnit, run under Surefire — `mvn -pl test test`):

- `ModelVersionUpgradeTest` — the core suite: every single-step upgrade across the Library lineage,
  content-verified against known-good instances; both the registry-based and directly-set migrator
  wiring styles; scan-mode and scan-free (`.evolution`) resolution.
- `ClasspathScanBenchmarkTest` — classpath-scan vs `.evolution`-read cost on a padded classpath.
- `ScanDerivedEvolutionTest`, `GeneratedVersusDynamicResolutionTest` — builder/descriptor behavior.
- `ScanningLibraryEvolutionBuilder` — the reference `IEvolutionBuilder` a real model would mirror.
- `outofcore.OutOfCoreMigrationTest`, `outofcore.OutOfCoreHeapTest` — the out-of-core migration spike
  ([design](../docs/EModel-Out-of-Core-Migration-Design.md#101-the-p0-spike)): an ExtLibrary model partitioned by
  [Tessera](https://github.com/sdybiec/EMF-Model-Partitioning) (`com.humanfactor.emf:partitioning`, test scope),
  migrated 1.0.0 → 1.1.0 → 2.0.0 one partition at a time, checked against the full-DOM engine on the same files,
  and, in forked JVMs, completing in a heap the full-DOM migration does not fit. The test classpath's
  `extlibrary.ecore` is ExtLibrary 1.0.0 and shadows the copy in Tessera's jar, so Tessera's workload generator
  builds instances of Cambium's schema. Spike code: the copier and driver live in the test sources, not in
  `emodel`.

Depends on `emodel`, `evolutionbuilder`, `evolutionbuilder.projectmap`, `emodel-tools-core`, and the
corpus modules. Surefire points `emodel.test.model.dir` at the corpus resources. See
[Library-Evolution-Test-Cases](../docs/Library-Evolution-Test-Cases.md) and the
[Architecture map](../docs/EModel-Architecture.md).
