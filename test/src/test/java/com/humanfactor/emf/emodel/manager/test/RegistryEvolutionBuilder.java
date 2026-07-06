package com.humanfactor.emf.emodel.manager.test;

import java.util.Set;

import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;

import com.humanfactor.emf.common.LoggingUtils;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.evolutionbuilder.IEvolutionBuilder;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public class RegistryEvolutionBuilder implements IEvolutionBuilder {

	private static Logger logger = LogManager.getLogger(RegistryEvolutionBuilder.class);

	private String evolutionContentType;
	private EModelEvolution evolution;

	public RegistryEvolutionBuilder(String evolutionContentType) {
		this(evolutionContentType, null);
	}

	public RegistryEvolutionBuilder(String evolutionContentType, EModelEvolution evolution) {
		super();
		this.evolutionContentType = evolutionContentType;
		this.evolution = evolution;
	}

	/*
	 * Add the migrators to the evolution using the evolution and migrator
	 * registries.
	 * 
	 */
	@Override
	public void buildEModelEvolution() throws ModelEvolutionException {
		EModelEvolution evolution = getEModelEvolution();

		if (evolution != null) {
			this.evolution = evolution;
			Set<String> migratorKeys = IMigrator.Registry.INSTANCE.keySet();
			for (String migratorKey : migratorKeys) {
				IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(migratorKey);
				String sourceContentType = migrator.getSourceEModelPackageURI();
				String targetContentType = migrator.getTargetEModelPackageURI();
				final EModel targetEModel = evolution.findEModel(targetContentType);
				if (targetEModel != null) {
					EModel sourceEModel = evolution.findEModel(sourceContentType);
					if (sourceEModel != null) {
						Migrator eMigrator = EModelFactory.eINSTANCE.createMigrator();
						eMigrator.setNextEModel(targetEModel);
						eMigrator.setSourceEModelPackageURI(migrator.getSourceEModelPackageURI());
						eMigrator.setTargetEModelPackageURI(migrator.getTargetEModelPackageURI());
						eMigrator.setNextEModel(targetEModel);
						sourceEModel.setMigrator(eMigrator);
					} else {
						LoggingUtils.logError(EMFModelManagerTestPlugin.getPlugin(),
								"Can't find EModel specified in evolution migrator '" + migratorKey
										+ "'. Target EModel with content type " + targetContentType + " not found");
					}
				} else {
					LoggingUtils.logError(EMFModelManagerTestPlugin.getPlugin(),
							"Can't find EModel specified in evolution migrator '" + migratorKey
									+ "'. Source EModel with content type " + targetContentType + " not found");
				}
			}
		} else {
			throw new ModelEvolutionException("No evolution is registered with content type '" + evolutionContentType);
		}
	}

	@Override
	public EModelEvolution getEModelEvolution() {
		if (evolution == null) {
			evolution = EModelEvolution.Registry.INSTANCE.getEModelEvolution(evolutionContentType);
		}
		return evolution;
	}

}
