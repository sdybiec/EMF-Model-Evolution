package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.List;

import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;

/**
 * Provides a factory to allow different types of package evolution discovery and/or programmatic
 * specification techniques.
 * 
 * By encoding the packageId and version in the nsURI/ContentType, the EPackage evolution can be
 * deduced. http://host/packageId/version
 * 
 * @author Owner
 *
 */
public abstract class BaseEvolutionBuilder extends AbstractEvolutionBuilder {

	@Override
	public void buildPackageEvolutions() throws EPackageEvolutionFactoryException {
		for (String packageId : getPackageIds()) {
			List<VersionedEPackageEvolutionBuilder> builders = getPackageEvolutionBuilderFactory()
					.createPackageEvolutionBuilders(packageId);
			for (VersionedEPackageEvolutionBuilder builder : builders) {
				EPackageEvolution packageEvolution = builder.buildEPackageEvolution();
				eModelEvolution.getPackageEvolutions().add(packageEvolution);
			}
		}
	}

	public abstract EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory();

}
