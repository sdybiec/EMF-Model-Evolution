package com.humanfactor.emf.emodel.outofcore;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.partitioning.PartitionedMigrationDriver;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/** The built ExtLibrary evolution, its packages registered, and the lookups the tests need. */
public final class ExtLibraryEvolution {

	public static final String NS_PREFIX = "http://www.humanfactor.com/ExtLibrary/";
	public static final String V1_0_0 = NS_PREFIX + "1.0.0";
	public static final String V1_1_0 = NS_PREFIX + "1.1.0";
	public static final String V2_0_0 = NS_PREFIX + "2.0.0";
	public static final String V2_1_0 = NS_PREFIX + "2.1.0";
	public static final String V2_2_0 = NS_PREFIX + "2.2.0";

	private static ExtLibraryEvolution instance;

	private final EModelEvolution evolution;

	private ExtLibraryEvolution() {
		URL model = ExtLibraryEvolution.class.getClassLoader().getResource("outofcore/model");
		if (model == null) {
			throw new IllegalStateException("outofcore/model/ is not on the test classpath");
		}
		String url = model.toString();
		url = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
		try {
			evolution = new EModelEvolutionBuilderFactory(
					new ExtLibraryEvolutionBuilder(url.substring(0, url.length() - "model".length())))
					.createEModelEvolution();
		} catch (Exception e) {
			throw new IllegalStateException("Failed to build the ExtLibrary evolution", e);
		}
		for (EModel eModel : evolution.getModels()) {
			for (VersionedEPackageDescriptor descriptor : eModel.getDependentEPackages()) {
				EPackage ePackage = descriptor.getEPackage();
				EPackage.Registry.INSTANCE.put(ePackage.getNsURI(), ePackage);
				// The migrated resource is created by content type (CopierMigrator.createMigratedResource).
				Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap().put(ePackage.getNsURI(),
						new XMIResourceFactoryImpl());
			}
		}
	}

	/** The evolution is built once per JVM: the migrator registry it fills is global. */
	public static synchronized ExtLibraryEvolution get() {
		if (instance == null) {
			instance = new ExtLibraryEvolution();
		}
		return instance;
	}

	public EModelEvolution getEvolution() {
		return evolution;
	}

	/** An out-of-core driver for this evolution. */
	public PartitionedMigrationDriver driver() {
		return new PartitionedMigrationDriver(evolution);
	}

	public EModel getEModel(String nsURI) {
		EModel eModel;
		try {
			eModel = evolution.findEModel(nsURI);
		} catch (ModelEvolutionException e) {
			throw new IllegalArgumentException("No EModel for " + nsURI, e);
		}
		if (eModel == null) {
			throw new IllegalArgumentException("No EModel for " + nsURI);
		}
		return eModel;
	}

	public EPackage getEPackage(String nsURI) {
		return getEModel(nsURI).getRootEPackage().getEPackage();
	}

	/** The single-version steps from {@code sourceNsURI} to {@code targetNsURI}, in order. */
	public List<CopierMigrator> chain(String sourceNsURI, String targetNsURI) {
		List<CopierMigrator> steps = new ArrayList<CopierMigrator>();
		String nsURI = sourceNsURI;
		while (!nsURI.equals(targetNsURI)) {
			IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(nsURI);
			if (!(migrator instanceof CopierMigrator)) {
				throw new IllegalStateException("No CopierMigrator from " + nsURI + " towards " + targetNsURI);
			}
			steps.add((CopierMigrator) migrator);
			nsURI = migrator.getTargetEModelPackageURI();
		}
		return steps;
	}

	/** A resource set that loads any ExtLibrary version as plain XMI, keeping the files' {@code xmi:id}s. */
	public ResourceSet newResourceSet() {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put(Resource.Factory.Registry.DEFAULT_EXTENSION,
				new XMIResourceFactoryImpl());
		for (EModel eModel : evolution.getModels()) {
			EPackage ePackage = eModel.getRootEPackage().getEPackage();
			resourceSet.getPackageRegistry().put(ePackage.getNsURI(), ePackage);
		}
		return resourceSet;
	}
}
