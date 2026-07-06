package com.humanfactor.emf.emodel.manager.test;

import java.io.File;
import java.io.IOException;

import org.eclipse.emf.common.util.ResourceLocator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.evolutionbuilder.IEvolutionBuilder;
import com.humanfactor.emf.emodel.util.EModelEvolutionUtil;
import com.humanfactor.emf.emodel.util.EModelResourceFactoryImpl;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

public abstract class StandaloneEvolutionBuilder implements IEvolutionBuilder {

	EModelEvolution evolution;
	ResourceLocator evolutionResourceLocator;

	public StandaloneEvolutionBuilder(ResourceLocator evolutionResourceLocator) {
		super();
		this.evolutionResourceLocator = evolutionResourceLocator;
	}

	@Override
	public EModelEvolution getEModelEvolution() {
		return evolution;
	}

	protected String getEvolutionFileLocation() {
		String evolutionFileLocation = evolutionResourceLocator.getBaseURL().toString() + "evolution";
		return evolutionFileLocation;
	}
	
	protected abstract String getEvolutionFileName();
	

	@Override
	public void buildEModelEvolution() throws ModelEvolutionException {
		try {
			this.evolution = EModelEvolutionUtil.loadEModelEvolution(getEvolutionFileLocation() + File.separator + getEvolutionFileName());
			populateEvolutionIMigratorRegistry();
		} catch (IOException e) {
			throw new ModelEvolutionException(e);
		}
	}

	protected abstract void populateEvolutionIMigratorRegistry();
	


}