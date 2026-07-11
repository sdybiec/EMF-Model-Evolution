# emodel-tools-core — the authoring engines

Plain-Java, dependency-free (no Maven, no Eclipse) logic behind every scaffolding/analysis feature,
in `com.humanfactor.emf.tools`. Keeping it dependency-free is deliberate: the Maven mojos
([emodel-maven-plugin](../emodel-maven-plugin)), the Eclipse wizards
([com.humanfactor.emf.emodel.ui](../com.humanfactor.emf.emodel.ui)), and tests all drive the **same**
engines with no logic duplicated.

The pattern is a `*Spec` (inputs) + a `*Scaffold`/`*Engine` (renders files or computes a result):

- **Scaffold** — `ProjectScaffold`, `VersionScaffold` (add-version), `MigratorScaffold` (new-migrator,
  incl. type-safe copiers + reconcile), `MigrationTestScaffold`, `RuntimeAdapterScaffold` (the
  `<Model>Upgrade` facade), `AdoptionScaffold` (brown-field adopt).
- **Analyze / evolve** — `SchemaDiffEngine`/`SchemaDelta`, `FreezeAndBumpEngine`,
  `MigrationCoverageEngine`, the `RenameDetector` SPI + heuristic implementations.
- **Report / guard** — `LineageDocEngine`, `LineageStatusEngine`, `LineageIntegrityEngine`,
  `ProjectCheckEngine`, `CopierTargetGuardEngine`.
- **Introspect / discover** — `ModelIntrospector`, `ModelDiscovery`, `Version`.

The EMF Compare-based rename detector lives separately in
[emodel-tools-compare](../emodel-tools-compare) to preserve this module's dependency-free property.
See `package-info.java` and the [Architecture map](../docs/EModel-Architecture.md).
