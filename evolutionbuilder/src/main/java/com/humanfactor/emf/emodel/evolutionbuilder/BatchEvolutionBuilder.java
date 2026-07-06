package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.List;

import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;

public abstract class BatchEvolutionBuilder extends AbstractEvolutionBuilder {

	@Override
	public void buildEModels() throws VersionedEPackageException {
		
	}

	@Override
	public void buildPackageEvolutions() throws EPackageEvolutionFactoryException {
		List<VersionedEPackageEvolutionBuilder> packageEvolutionFactories = createPackageEvolutionFactories();
		for (VersionedEPackageEvolutionBuilder versionedEPackageEvolutionFactory : packageEvolutionFactories) {
			EPackageEvolution ePackageEvolution = versionedEPackageEvolutionFactory.buildEPackageEvolution();
			eModelEvolution.getPackageEvolutions().add(ePackageEvolution);
		}
	}

	public abstract List<VersionedEPackageEvolutionBuilder> createPackageEvolutionFactories();

}
