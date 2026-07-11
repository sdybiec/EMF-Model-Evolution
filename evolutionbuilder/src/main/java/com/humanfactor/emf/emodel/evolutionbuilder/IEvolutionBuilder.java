package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * The SPI a model author implements to <b>declare a lineage</b>: it builds the in-memory
 * {@link EModelEvolution} graph — every version's {@code EModel}, its package descriptors and
 * resource descriptor, and the {@code Migrator} edges that chain the versions — that the whole
 * runtime (version detection, the upgrade pipeline, {@code batch-upgrade}) drives from.
 * <p>
 * {@link #buildEModelEvolution()} constructs the graph; {@link #getEModelEvolution()} returns it.
 * Callers normally go through {@link EModelEvolutionBuilderFactory}, which sequences the two.
 * Implementors almost always extend {@link AbstractEvolutionBuilder} (or {@link BatchEvolutionBuilder})
 * rather than implementing this interface directly — those supply the boilerplate (content handlers,
 * load/save option keys, EModel creation, scan-driven migrator wiring) and leave only the
 * model-specific {@code buildPackageEvolutions()}/{@code buildEModels()} to fill in.
 */
public interface IEvolutionBuilder {
	public void buildEModelEvolution() throws ModelEvolutionException;

	public EModelEvolution getEModelEvolution();
}
