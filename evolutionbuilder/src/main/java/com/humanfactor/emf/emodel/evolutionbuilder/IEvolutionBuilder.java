package com.humanfactor.emf.emodel.evolutionbuilder;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public interface IEvolutionBuilder {
	public void buildEModelEvolution() throws ModelEvolutionException;

	public EModelEvolution getEModelEvolution();
}
