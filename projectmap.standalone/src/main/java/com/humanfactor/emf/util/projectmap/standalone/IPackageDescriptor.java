package com.humanfactor.emf.util.projectmap.standalone;

import java.util.List;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;


/**
 * An IPackageDescriptor describes the modeling capabilities of a known model package and may be
 * installed under av variety of synonyms in an EPackage.Registry to map multiple URIs to a
 * single EPackage.
 */
public interface IPackageDescriptor extends EPackage.Descriptor {

	public static interface Internal extends IPackageDescriptor {

		/**
		 * Internal callback from Ecore model pre-parse to register the Ecore Package URI.
		 */
		void addDynamicPackage(String ecorePackagePath);
		
		void addNestedPackage(URI nsURI);

		/**
		 * Internal preparation for Ecore model pre-parse.
		 */
		GenModelEcorePackageHandler createGenModelEcorePackageHandler();

		/**
		 * Internal partial configuration.
		 */
		void setGeneratedPackageClassName(String className);

		void setResourceFactoryClassName(String factoryClassName);
		
		void setMigratorClassName(String migratorClassName);
		void setMigratorSourcePackageURI(String sourcePackageURI);
		void setMigratorTargetPackageURI(String targetPackageURI);

		void setEvolutionPath(String evolutionPath);
	}

	/**
	 * Return the project relative Ecore Model URI.
	 */
	URI getDynamicEcoreModelURI();
	
	List<URI> getNestedPackageNSURIs();

	/**
	 * Return the project relative Gen Model URI.
	 */
	URI getGenModelURI();

	/**
	 * Return the Package NS URI.
	 */
	URI getNsURI();
	

	String getResourceFactoryClassName();
	
	String getMigratorClassName();
	String getMigratorSourcePackageURI();
	String getMigratorTargetPackageURI();

	/**
	 * Return the Project Descriptor containing this package.
	 */
	IProjectDescriptor getProjectDescriptor();

	/**
	 * Configure the package registry to load the Ecore Model rather than the Java Class.
	 */
	void setUseModel(boolean useModel, EPackage.Registry packageRegistry);

	/**
	 * Configure the package registry to load the Java Class for the package URI, and the Ecore
	 * model for the platform:/* accesses.
	 */
	void setUseModelAndPreloadedPackage(final EPackage ePackage, EPackage.Registry packageRegistry);

	/**
	 * Configure the package registry to use the provided EPackage rather than the Java Class.
	 */
	void setUsePreloadedPackage(EPackage ePackage, EPackage.Registry packageRegistry);

	/**
	 * Unload the package registry to force a reload.
	 */
	void unload(EPackage.Registry packageRegistry);
	
	boolean foundGeneratedModel();
	
	boolean foundDynamicModel();

	String getEvolutionPath();

	boolean useDynamicModel();
}