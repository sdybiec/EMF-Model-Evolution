/**
 * The <b>lineage-authoring SPI</b>: how a model author declares its version lineage as an in-memory
 * {@code EModelEvolution} for the runtime to drive.
 * <p>
 * {@link com.humanfactor.emf.emodel.evolutionbuilder.IEvolutionBuilder} is the contract;
 * {@link com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory} is the one-line
 * entry point ({@code new EModelEvolutionBuilderFactory(builder).createEModelEvolution()}).
 * {@link com.humanfactor.emf.emodel.evolutionbuilder.AbstractEvolutionBuilder} is the base almost
 * every builder extends — it supplies content handlers, load/save option keys, EModel creation with
 * GENERATED/DYNAMIC auto-detection, and scan-driven migrator wiring, leaving a subclass only
 * {@code buildPackageEvolutions()}/{@code buildEModels()} (a single-package model can often reduce
 * the latter to one {@code buildEModelsFromScan} call).
 * {@link com.humanfactor.emf.emodel.evolutionbuilder.BatchEvolutionBuilder} is the variant that
 * builds each package's evolution from a set of per-package factories.
 * <p>
 * The generated {@code <Model>EvolutionBuilder} (from {@code adopt}/scaffolding) and the corpus's
 * {@code ScanningLibraryEvolutionBuilder} are concrete examples.
 */
package com.humanfactor.emf.emodel.evolutionbuilder;
