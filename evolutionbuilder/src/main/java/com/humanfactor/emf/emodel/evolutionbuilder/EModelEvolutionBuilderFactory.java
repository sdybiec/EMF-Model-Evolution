package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.util.EModelEvolutionFactory;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * Adapts an {@link IEvolutionBuilder} to the {@link EModelEvolutionFactory} the runtime expects:
 * {@link #createEModelEvolution()} calls the builder's {@code buildEModelEvolution()} and returns the
 * resulting {@link EModelEvolution}. This is the one-line entry point the generated {@code
 * <Model>Upgrade} facade and the test corpus use — {@code new EModelEvolutionBuilderFactory(new
 * <Model>EvolutionBuilder()).createEModelEvolution()} — so callers depend on the factory interface,
 * not on any particular builder implementation.
 */
public class EModelEvolutionBuilderFactory implements EModelEvolutionFactory {

	IEvolutionBuilder evolutionBuilder;

	public EModelEvolutionBuilderFactory(IEvolutionBuilder evolutionBuilder) {
		super();
		this.evolutionBuilder = evolutionBuilder;
	}

	public EModelEvolution createEModelEvolution() throws ModelEvolutionException {
		evolutionBuilder.buildEModelEvolution();
		return evolutionBuilder.getEModelEvolution();
	}

	public EModelEvolution getEModelEvolution() {
		return evolutionBuilder.getEModelEvolution();
	}

}
