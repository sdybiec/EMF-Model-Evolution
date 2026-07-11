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

Depends on `emodel`, `evolutionbuilder`, `evolutionbuilder.projectmap`, `emodel-tools-core`, and the
corpus modules. Surefire points `emodel.test.model.dir` at the corpus resources. See
[Library-Evolution-Test-Cases](../docs/Library-Evolution-Test-Cases.md) and the
[Architecture map](../docs/EModel-Architecture.md).
