# com.humanfactor.emf.emodel.ui — the Eclipse tooling

The Eclipse IDE front end for authoring an EModel lineage. Like the Maven goals, it drives the
[emodel-tools-core](../emodel-tools-core) engines — the UI is a thin front, the logic is shared.

- **Authoring wizards** — `NewEModelProjectWizard`, `AddVersionWizard`, `NewMigratorWizard`,
  `FreezeAndBumpWizard`, `AdoptWizard`.
- **Project builder + markers** — `EModelNature`/`EModelBuilder` run the lineage checks and surface
  them as problem markers, with quick-fixes (`EModelMarkerResolutions`).
- **Lineage view** — `LineageView`, an SWT dashboard of the version chain with actions.
- **Runtime adapter** — `GenerateRuntimeAdapterHandler`/`RuntimeAdapterGenerator` generate the
  `<Model>Upgrade` facade.
- **Batch upgrade** — `BatchUpgradeLaunchDelegate`/`BatchUpgradeDialog` run `batch-upgrade` from a
  launch config.

Depends on `emodel-tools-core`; packaged as an OSGi bundle (the `releng` module builds the feature /
p2 site). See [EModel Eclipse Tooling](../docs/EModel-Eclipse-Tooling.md) and the
[Architecture map](../docs/EModel-Architecture.md).
