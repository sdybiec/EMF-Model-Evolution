package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.util.EModelEvolutionFactory;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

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
