package com.humanfactor.emf.emodel.packageevolution.factory;

import com.humanfactor.emf.emodel.EPackageEvolution;

public interface VersionedEPackageEvolutionBuilder {
	public EPackageEvolution buildEPackageEvolution() throws EPackageEvolutionFactoryException;
}
