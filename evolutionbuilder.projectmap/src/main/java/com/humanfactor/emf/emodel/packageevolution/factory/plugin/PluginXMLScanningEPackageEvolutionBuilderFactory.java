package com.humanfactor.emf.emodel.packageevolution.factory.plugin;

import java.util.Collections;
import java.util.List;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginEPackageEvolutionBuilder;

/**
 * The OSGi/Eclipse environment contains EMF model description metadata that can be mined outside
 * the Eclipse environment. By scanning the java classpath for jars containing this metadata (also
 * including the Eclipse .project and plugin.xml files), this discovery mechanism can find the
 * .ecore and .genmodel files that describe the dynamic and generated models.
 * 
 * The EvolutionBuilder 1) looks for .project files to identify projects, 2) looks for plugin.xml
 * files in each project, 3) mines the data in the plugin.xml to locate the .ecore and .genmodel
 * file, 4) reads the genmodel files to find the generated package and resource factory classes.
 * 
 * 
 */
public abstract class PluginXMLScanningEPackageEvolutionBuilderFactory implements EPackageEvolutionBuilderFactory {

	public List<VersionedEPackageEvolutionBuilder> createPackageEvolutionBuilders(String packageId)
			throws EPackageEvolutionFactoryException {
		VersionedEPackageEvolutionBuilder ePackageEvolutionBuilder = new PluginEPackageEvolutionBuilder(
				getProjectNames(), getMetadataExtractor(packageId), packageId);
		return Collections.singletonList(ePackageEvolutionBuilder);
	}

	protected abstract List<String> getProjectNames();

	protected abstract MetadataExtractor getMetadataExtractor(String packageId);
}