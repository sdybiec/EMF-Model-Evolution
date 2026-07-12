# com.humanfactor.emf.emodel.ui — the Eclipse tooling

The Eclipse IDE front end for authoring an EModel lineage. Like the Maven goals, it drives the
[emodel-tools-core](../emodel-tools-core) engines — the UI is a thin front, the logic is shared.

- **Authoring wizards** — `NewEModelProjectWizard`, `AddVersionWizard`, `NewMigratorWizard`,
  `FreezeAndBumpWizard`, `AdoptWizard`. New Migrator and Freeze-and-Bump can optionally register the
  migrator in `plugin.xml` (via `EvolutionWiringEngine`), bumping the `emodel_evolution` terminal
  `uri` — the same wiring as the Maven goals' `-Demf.pluginXml`.
- **Project builder + markers** — `EModelNature`/`EModelBuilder` run the lineage checks and surface
  them as problem markers, with quick-fixes (`EModelMarkerResolutions`).
- **Lineage view** — `LineageView`, an SWT dashboard of the version chain with actions.
- **Runtime adapter** — `GenerateRuntimeAdapterHandler`/`RuntimeAdapterGenerator` generate the
  `<Model>Upgrade` facade.
- **Migration tests** — `GenerateMigrationTestHandler`/`MigrationTestGeneratorUI` scaffold a
  delta-driven functional round-trip test (plus a sample fixture) for every untested lineage step,
  delegating to the shared `MigrationTestGenerator`. The builder's `missing-test` check offers the
  same generation per step as a `GenerateTestResolution` quick-fix.
- **Write evolution resource** — `WriteEvolutionResourceHandler` re-emits a portable
  `<model>.evolution` snapshot (for scan-free read-mode) by launching `WriteEvolutionCli` on the
  project's runtime classpath (`WriteEvolutionLaunchDelegate`/`WriteEvolutionLauncher`, mirroring the
  batch-upgrade launch). The builder's `evolution-resource` check (in `ProjectCheckEngine`) flags a
  snapshot that has fallen behind the lineage.
- **Batch upgrade** — `BatchUpgradeLaunchDelegate`/`BatchUpgradeDialog` run `batch-upgrade` from a
  launch config.

Depends on `emodel-tools-core`; packaged as an OSGi bundle (the `releng` module builds the feature /
p2 site). See [EModel Eclipse Tooling](../docs/EModel-Eclipse-Tooling.md) and the
[Architecture map](../docs/EModel-Architecture.md).
