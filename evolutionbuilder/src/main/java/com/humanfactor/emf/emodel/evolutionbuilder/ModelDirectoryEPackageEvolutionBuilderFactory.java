package com.humanfactor.emf.emodel.evolutionbuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;
import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.DynamicEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.GeneratedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;

public abstract class ModelDirectoryEPackageEvolutionBuilderFactory implements EPackageEvolutionBuilderFactory {

	private static Logger logger = LogManager.getLogger(ModelDirectoryEPackageEvolutionBuilderFactory.class);

	public List<VersionedEPackageEvolutionBuilder> createPackageEvolutionBuilders(String packageId)
			throws EPackageEvolutionFactoryException {
		List<VersionedEPackageEvolutionBuilder> builders;
		try {
			URI modelDirectoryURI = getModelDirectory();
			builders = new ArrayList<VersionedEPackageEvolutionBuilder>();
			DynamicEPackageEvolutionBuilder dynamicLibraryEPackageEvolutionFactory = new DynamicEPackageEvolutionBuilder(
					modelDirectoryURI, getEcoreFileNames(packageId), getMetadataExtractor());
			builders.add(dynamicLibraryEPackageEvolutionFactory);
			GeneratedEPackageEvolutionBuilder generatedLibraryEPackageEvolutionFactory = new GeneratedEPackageEvolutionBuilder(
					modelDirectoryURI, getGenModelFileNames(packageId), getMetadataExtractor());
			builders.add(generatedLibraryEPackageEvolutionFactory);
		} catch (IOException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
		return builders;
	}

	protected URI getModelDirectory() throws IOException {
		URI uri;
		if (EMFPlugin.IS_ECLIPSE_RUNNING) {
			uri = URI.createPlatformPluginURI(getModelPluginSymbolicName() + "/model", true);
		} else {
			// URL url = new URL(EModelManagerTestModelPlugin.INSTANCE.getBaseURL() + "model");
			uri = URI.createURI(getPluginBaseURL() + "model" + "/");
			// logger.debug("URL is " + url);
		}

		logger.debug("URI is " + uri);
		// url = FileLocator.toFileURL(url);
		return uri;
	}

	protected abstract String[] getEcoreFileNames(String packageId);

	protected abstract String[] getGenModelFileNames(String packageId);

	protected abstract MetadataExtractor getMetadataExtractor();

	protected abstract String getModelPluginSymbolicName();

	protected abstract String getPluginBaseURL();

}