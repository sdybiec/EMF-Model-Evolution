package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import java.util.List;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;

public interface EPackageEvolutionBuilderFactory {
	List<VersionedEPackageEvolutionBuilder> createPackageEvolutionBuilders(String packageId)
			throws EPackageEvolutionFactoryException;
}
