package com.humanfactor.emf.emodel.packageevolution.factory;

import java.util.List;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.NamespaceURIFormatter;

public abstract class BatchEPackageEvolutionBuilder implements VersionedEPackageEvolutionBuilder {

	//private static Logger logger = Logger.getLogger(BatchEPackageEvolutionFactory.class);

	protected NamespaceURIFormatter nsURIformatter;

	public BatchEPackageEvolutionBuilder() {
		super();
		this.nsURIformatter = EModelFactory.eINSTANCE.createNamespaceURIFormatter();
	}

	@Override
	public EPackageEvolution buildEPackageEvolution() throws EPackageEvolutionFactoryException {
		EPackageEvolution evolution = EModelFactory.eINSTANCE.createEPackageEvolution();
		evolution.setPackageId(getPackageId());
		evolution.getDynamicEPackageDescriptors().addAll(buildDynamicEPackageDescriptors());
		evolution.getGeneratedEPackageDescriptors().addAll(buildGeneratedEPackageDescriptors());
		evolution.setNsURIFormatter(nsURIformatter);
		return evolution;
	}

	public abstract List<DynamicEPackageDescriptor> buildDynamicEPackageDescriptors()
			throws EPackageEvolutionFactoryException;

	public abstract List<GeneratedEPackageDescriptor> buildGeneratedEPackageDescriptors()
			throws EPackageEvolutionFactoryException;

	public abstract String getPackageId() throws EPackageEvolutionFactoryException;

	public NamespaceURIFormatter getNsURIformatter() {
		return nsURIformatter;
	}

	public void setNsURIformat(NamespaceURIFormatter nsURIformatter) {
		this.nsURIformatter = nsURIformatter;
	}


}
