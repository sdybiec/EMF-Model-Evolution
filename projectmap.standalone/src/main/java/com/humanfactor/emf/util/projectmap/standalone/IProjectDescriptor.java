package com.humanfactor.emf.util.projectmap.standalone;

import java.io.File;
import java.util.Collection;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;

import com.humanfactor.emf.emodel.EModelEvolution.Registry;
import com.humanfactor.emf.emodel.registry.IMigrator;

/**
 * An IProjectDescriptor describes the capabilities of a project.
 */
public interface IProjectDescriptor {

	public static interface Internal extends IProjectDescriptor {

		/**
		 * Internal callback from Ecore model pre-parse to register the Ecore Package
		 * URI.
		 */
		IPackageDescriptor.Internal createPackageDescriptor(URI nsURI, URI deresolve);
	}

	/**
	 * Return the physical location of this project.
	 */
	URI getLocationURI();

	/**
	 * Return the physical location of a projectRelativeFileName as a URI.
	 */
	URI getLocationURI(String projectRelativeFileName);

	/**
	 * Return the physical location of a projectRelativeFileName as a File.
	 */
	File getLocationFile(String projectRelativeFileName);

	/**
	 * Return the location of this project as a platform:/plugin URI.
	 */
	URI getPlatformPluginURI();

	/**
	 * Return the location of a projectRelativeFileName as a platform:/resource URI.
	 */
	URI getPlatformPluginURI(String projectRelativeFileName);

	/**
	 * Return the location of this project as a platform:/resource URI.
	 */
	URI getPlatformResourceURI();

	/**
	 * Return the location of a projectRelativeFileName as a platform:/resource URI.
	 */
	URI getPlatformResourceURI(String projectRelativeFileName);

	/**
	 * Return the package descriptor for the package with a given nsURI or null if
	 * none known in the project.
	 */
	IPackageDescriptor getPackageDescriptor(URI nsURI);

	/**
	 * Return all package descriptor in the project.
	 */
	Collection<IPackageDescriptor> getPackageDescriptors();

	void initializeGenModelLocationMap();

	void initializePackageRegistration(EPackage.Registry packageRegistry, IPackageDescriptor packageDescriptor);

	void initializeResourceFactoryRegistration(Resource.Factory.Registry packageRegistry,
			IPackageDescriptor packageDescriptor);

	void initializeMigratorRegistration(IMigrator.Registry migratorRegistry, IPackageDescriptor packageDescriptor);

	void initializeEvolutionRegistration(Registry evolutionRegistry, IPackageDescriptor packageDescriptor);

	void initializePlatformResourceMap();

	void initializeURIMap(Map<URI, URI> uriMap);

	public void useModelsAndPreloadedPackages(Resource ecoreResource);

	/**
	 * Treat any top level packages in ecoreResource as preloaded packages for use
	 * by corresponding URIs in this project.
	 */
	public void usePreloadedPackages(Resource ecoreResource);

	public String getName();

}