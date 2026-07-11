# evolutionbuilder — the lineage-authoring SPI

`com.humanfactor.emf.emodel.evolutionbuilder` — how a model author **declares a version lineage** as
an in-memory `EModelEvolution` for the runtime to drive.

- `IEvolutionBuilder` — the contract (build the graph, return it).
- `EModelEvolutionBuilderFactory` — the one-line entry point:
  `new EModelEvolutionBuilderFactory(builder).createEModelEvolution()`.
- `AbstractEvolutionBuilder` — the base almost every builder extends. Supplies content handlers,
  load/save option keys, EModel creation with GENERATED/DYNAMIC auto-detection, and scan-driven
  migrator wiring (`autoWireScannedMigrators`, `buildEModelsFromScan`), leaving a subclass only
  `buildPackageEvolutions()`/`buildEModels()`.
- `BatchEvolutionBuilder` — variant that builds each package's evolution from per-package factories.

The generated `<Model>EvolutionBuilder` (from `adopt`/scaffolding) and the corpus's
`ScanningLibraryEvolutionBuilder` are concrete examples. Depends on `emodel`; packaged as an OSGi
bundle. See the [Architecture map](../docs/EModel-Architecture.md).
