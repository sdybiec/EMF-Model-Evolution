package com.humanfactor.emf.emodel.util;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public interface EModelEvolutionFactory {
	public EModelEvolution createEModelEvolution() throws ModelEvolutionException;
}
