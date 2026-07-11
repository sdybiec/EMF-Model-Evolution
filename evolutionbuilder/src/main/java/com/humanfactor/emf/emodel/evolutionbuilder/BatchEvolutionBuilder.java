package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.List;

import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;

/**
 * An {@link AbstractEvolutionBuilder} whose {@link #buildPackageEvolutions()} is delegated to a set
 * of {@link VersionedEPackageEvolutionBuilder}s — one per package — that a subclass supplies from
 * {@link #createPackageEvolutionFactories()}. Each factory builds its package's {@code
 * EPackageEvolution} (the descriptors for every version of that package), and this adds them to the
 * evolution. It suits models whose per-version packages are discovered/built in bulk (e.g. from a
 * model directory) rather than enumerated by hand; {@code buildEModels()} is left empty here for
 * subclasses that wire the EModel chain separately (for instance via
 * {@link #autoWireScannedMigrators(String)}).
 */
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
