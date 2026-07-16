/**
 * <copyright>
 * 
 * Copyright (c) 2011, 2012 E.D.Willink and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 *
 * Contributors:
 *     E.D.Willink - initial API and implementation
 * 
 * The standalone functionality is heavily influenced by org.eclipse.emf.mwe.utils.StandaloneSetup.
 * 
 * </copyright>
 *
 * $Id$
 */
package com.humanfactor.emf.util.projectmap.standalone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.notify.impl.SingletonAdapterImpl;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EPackage.Registry;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.registry.IMigrator;

/**
 * StandaloneProjectMap and {@link ProjectMap} provides facilities to assist in
 * preparing the {@link URIConverter} and the {@link EPackage.Registry} of a
 * {@link ResourceSet} and the global and
 * {@link EcorePlugin#getPlatformResourceMap()} and
 * {@link EcorePlugin#getEPackageNsURIToGenModelLocationMap} to support
 * arbitrary and compatible use of <tt>platform:/plugin</tt>,
 * <tt>platform:/resource</tt> and registered URIs in both plugin and standalone
 * environments.
 * <p>
 * StandaloneProjectMap supports only standalone usage and so is free of
 * dependencies on the Eclipse platform. ProjectMap extends StandaloneProjectMap
 * to provide support both standalone and plugin environments.
 * <p>
 * Scans the classpath for EMF project folders and jar archives. If found, the
 * plugin.xml is read and any EMF extensions are parsed, including content
 * types, genmodel and dynmaic and generated packages
 * <p>
 * As a result, when the current file context is my.project/model/MyModel.ecore,
 * and when the classpath contains only the JAR version of Ecore, referencing a
 * resource as any or all of
 * <ul>
 * <li>http://www.eclipse.org/emf/2002/Ecore</li>
 * <li>platform:/plugin/org.eclipse.emf.ecore/model/Ecore.ecore</li>
 * <li>platform:/resource/org.eclipse.emf.ecore/model/Ecore.ecore</li>
 * <li>../../org.eclipse.emf.ecore/model/Ecore.ecore</li>
 * </ul>
 * results in the same Resource being returned by
 * {@link ResourceSet.getResource()}.
 * <p>
 * If the classpath contains distinct imported project and JAR versions of
 * Ecore, referencing
 * <ul>
 * <li>http://www.eclipse.org/emf/2002/Ecore</li>
 * </ul>
 * returns the JAR plugin version while referencing
 * <ul>
 * <li>platform:/plugin/org.eclipse.emf.ecore/model/Ecore.ecore</li>
 * <li>platform:/resource/org.eclipse.emf.ecore/model/Ecore.ecore</li>
 * <li>../../org.eclipse.emf.ecore/model/Ecore.ecore</li>
 * </ul>
 * returns the imported project version.
 * <p>
 * A ProjectMap consists of a map from a project or bundle name to a location
 * that is resolvable by the conventional Platform URL stream opening
 * capabilities. Utility methods support export of the map to initialize the
 * URIMap in a {@link URIConverter} and/or the
 * {@link EcorePlugin#getPlatformResourceMap()}.
 * <p>
 * Minimal usage to configure <tt>aResourceSet</tt> is just <br>
 * <tt>new ProjectMap().initializeResourceSet(aResourceSet);</tt> <br>
 * or <tt>ProjectMap.getAdapter(aResourceSet);</tt> <br>
 * Thereafter EMF accesses to projects and bundles should just work.
 * 
 * <h4>Standalone Environment</h4>
 * 
 * A resolvable location is a physical location such as
 * <ul>
 * <li>
 * <tt>archive:file:/C:/Tools/Eclipse/3.7.1/plugins/org.antlr.runtime_3.2.0.v201101311130.jar!/</tt>
 * </li>
 * <li><tt>file:/C:/GIT/org.eclipse.ocl/examples/org.eclipse.ocl.examples.common/</tt></li>
 * </ul>
 * <p>
 * {@link #getProjectMap()} returns a map of project names and bundle names to a
 * physical location which is established by searching the classpath for folders
 * and JARs containing .project files. If a manifest is also found, the search
 * has found a bundle and the Bundle-SymbolicName is read from the manifest.
 * <p>
 * {@link #initializePackageRegistry(ResourceSet)} populates a trio of
 * registrations for each <tt>genPackages.ecorePackage</tt> referenced from a
 * <tt>genmodel</tt> referenced from a
 * <tt>org.eclipse.emf.ecore.generated_package</tt> defined in any
 * <tt>plugin.xml</tt> found on the classpath. The three declarations ensure
 * that when appropriate, each of the namespace URI (e.g.
 * <tt>http://www.eclipse.org/emf/2002/Ecore</tt>), the project URI (e.g.
 * <tt>platform:/resource/org.eclipse.emf.ecore/model/Ecore.ecore</tt>) and the
 * plugin URI (e.g.
 * <tt>platform:/plugin/org.eclipse.emf.ecore/model/Ecore.ecore</tt>) resolve to
 * the same Resource eliminating most opportunities for meta-model
 * schizophrenia.
 * <p>
 * {@link #initializePlatformResourceMap()} populates
 * {@link EcorePlugin#getPlatformResourceMap()} with a <i>project</i> to
 * <tt>platform:/resource/<i>project</i></tt> entry for each project and a
 * <i>bundle</i> to <tt>platform:/plugin/<i>bundle</i></tt> entry for each
 * bundle.
 * <p>
 * {@link #initializeGenModelLocationMap(ResourceSet)} exploits the classpath
 * scan for plugins and projects to identify all plugin.xml files and populate
 * the {@link EcorePlugin#getEPackageNsURIToGenModelLocationMap()} from the
 * <tt>org.eclipse.emf.ecore.generated_package</tt> extension points in the same
 * way as occurs automatically in a plugin environment.
 * <p>
 * {@link #initializeURIMap(URIConverter)} installs a
 * <tt>platform:/plugin/<i>project</i></tt> to
 * <tt>platform:/resource/<i>project</i></tt> URI mapping for each project and a
 * <tt>platform:/resource/<i>bundle</i></tt> to
 * <tt>platform:/plugin/<i>bundle</i></tt> URI mapping for each bundle.
 * 
 * <h4>Static Instances and Re-Use</h4>
 * 
 * No static <tt>INSTANCE</tt> is provided because different class loaders or
 * dynamic class path changes may result in stale content. Standalone
 * applications are strongly advised to create their own static instance in a
 * stable context and so avoid repeating the significant costs of a full class
 * path search.
 * <p>
 * The {@link #findOrCreateProjectMap(ResourceSet)} method may be used to invoke
 * {@link #initializeResourceSet(ResourceSet)} if not already invoked and to
 * install the ProjectMap as a ResourceSet adapter allowing an invocation of
 * {@link #findProjectMap(ResourceSet)} to find it for subsequent re-use.
 */
public class StandaloneProjectMap extends SingletonAdapterImpl {

	private static Logger logger = LoggerFactory.getLogger(StandaloneProjectMap.class);

	protected IProjectScanner projectScanner;

	/**
	 * Return any StandaloneProjectMap already installed as an adapter on a
	 * <tt>resourceSet</tt>. Returns null if there is no such adapter.
	 */
	public static StandaloneProjectMap findProjectMap(ResourceSet resourceSet) {
		return (StandaloneProjectMap) EcoreUtil.getAdapter(resourceSet.eAdapters(), StandaloneProjectMap.class);
	}

	/**
	 * Return the StandaloneProjectMap already installed as an adapter on a
	 * <tt>resourceSet</tt> if one exists, else creates, installs, initializes and
	 * returns a new StandaloneProjectMap.
	 */
	public static StandaloneProjectMap findOrCreateProjectMap(ResourceSet resourceSet) {
		StandaloneProjectMap projectMap = findProjectMap(resourceSet);
		if (projectMap == null) {
			projectMap = new StandaloneProjectMap();
			resourceSet.eAdapters().add(projectMap);
			projectMap.initializeResourceSet(resourceSet);
		}
		return projectMap;
	}

	/**
	 * Return the EPackage.Registry for a resourceSet or the Global
	 * {@link EPackage.Registry.INSTANCE} if resourceSet is null.
	 */
	public static EPackage.Registry getPackageRegistry(ResourceSet resourceSet) {
		if (resourceSet == null) {
			Registry globalRegistry = EPackage.Registry.INSTANCE;
			return globalRegistry;
		} else {
			Registry packageRegistry = resourceSet.getPackageRegistry();
			return packageRegistry;
		}
	}

	/**
	 * Return the Resource.Factory.Registry for a resourceSet or the Global
	 * {@link Resource.Factory.Registry.INSTANCE} if resourceSet is null.
	 */
	public static Resource.Factory.Registry getResourceFactoryRegistry(ResourceSet resourceSet) {
		return resourceSet != null ? resourceSet.getResourceFactoryRegistry() : Resource.Factory.Registry.INSTANCE;
	}

	/**
	 * Return the URIConverter for a resourceSet or the Global
	 * {@link URIConverter.INSTANCE} if resourceSet is null.
	 */
	public static URIConverter getURIConverter(ResourceSet resourceSet) {
		return resourceSet != null ? resourceSet.getURIConverter() : URIConverter.INSTANCE;
	}

	/**
	 * Return the URI Map for a resourceSet or the Global
	 * {@link URIConverter.URI_MAP} if resourceSet is null.
	 */
	public static Map<URI, URI> getURIMap(ResourceSet resourceSet) {
		return resourceSet != null ? resourceSet.getURIConverter().getURIMap() : URIConverter.URI_MAP;
	}

	/**
	 * A simple public static method that may be used to force class initialization.
	 */
	public static void initStatics() {
		new GenModelEcorePackageHandler(null);
		new PluginGeneratedPackageHandler(null);
	}

	/**
	 * Activate any ResourceSetImpl.uriResourceMap so that repeated lookups use a
	 * hash rather than linear search.
	 */
	public static void initializeURIResourceMap(ResourceSet resourceSet) {
		if (resourceSet instanceof ResourceSetImpl) {
			ResourceSetImpl resourceSetImpl = (ResourceSetImpl) resourceSet;
			Map<URI, Resource> uriResourceMap = resourceSetImpl.getURIResourceMap();
			if (uriResourceMap == null) {
				resourceSetImpl.setURIResourceMap(new HashMap<URI, Resource>());
			}
		}
	}

	public StandaloneProjectMap() {
		super();
		this.projectScanner = new StandaloneProjectScanner();
	}

	protected boolean initializedGenModelLocationMap = false;

	protected boolean initializedPlatformResourceMap = false;

	protected IProjectDescriptor.Internal createProjectDescriptor(String projectName, URI locationURI) {
		return new StandaloneProjectDescriptor(projectName, locationURI);
	}

	/**
	 * Return the IProjectDescriptor for a given project or bundle name.
	 */
	public IProjectDescriptor getProjectDescriptor(String projectName) {
		return getProjectDescriptors().get(projectName);
	}

	public synchronized Map<String, ? extends IProjectDescriptor> getProjectDescriptors() {
		return projectScanner.getProjectDescriptors();
	}

	public synchronized IPackageDescriptor findPackageDescriptor(String nsURI) {
		IPackageDescriptor packageDescriptor = null;
		for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
			packageDescriptor = projectDescriptor.getPackageDescriptor(URI.createURI(nsURI));
			if (packageDescriptor != null) {
				break;
			}
		}
		return packageDescriptor;
	}

	/**
	 * Return the resolveable URI for a given project or bundle name.
	 */
	public URI getLocation(String projectName) {
		IProjectDescriptor projectDescriptor = getProjectDescriptors().get(projectName);
		if (projectDescriptor == null) {
			return null;
		}
		return projectDescriptor.getLocationURI();
	}

	/**
	 * Initialize the {@link EcorePlugin#getEPackageNsURIToGenModelLocationMap()} so
	 * that in a standalone environment the locations of all genmodels are
	 * available.
	 * <p>
	 * Initialization is only necessary once and for a standalone environment. If
	 * <tt>force</tt> is true a re-initialization or plugin initialization may be
	 * forced.
	 */
	public synchronized void initializeGenModelLocationMap(boolean force) {
		if (force || !initializedGenModelLocationMap) {
			initializedGenModelLocationMap = true;
			getProjectDescriptors();
			for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
				projectDescriptor.initializeGenModelLocationMap();
			}
		}
	}

	/**
	 * Install lazy IPackageDescriptors in the EPackage.Registry for all registered
	 * packages and their platform:/plugin and platform:/resource synonyms, which
	 * are determined by examining the genPackages.ecorePackage attribute in all
	 * genModels.
	 */
	public synchronized void initializePackageRegistry(ResourceSet resourceSet) {
		EPackage.Registry packageRegistry = getPackageRegistry(resourceSet);
		getProjectDescriptors();
		for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
			Collection<IPackageDescriptor> packageDescriptors = projectDescriptor.getPackageDescriptors();
			if (packageDescriptors != null) {
				for (IPackageDescriptor packageDescriptor : packageDescriptors) {
					projectDescriptor.initializePackageRegistration(packageRegistry, packageDescriptor);
				}
			}
		}
	}

	/**
	 * Install lazy Resource Factories in the EPackage.Registry for all registered
	 * packages and their platform:/plugin and platform:/resource synonyms, which
	 * are determined by examining the genPackages.ecorePackage attribute in all
	 * genModels.
	 */
	public synchronized void initializeResourceFactoryRegistry(ResourceSet resourceSet) {
		Resource.Factory.Registry packageRegistry = getResourceFactoryRegistry(resourceSet);
		getProjectDescriptors();
		for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
			Collection<IPackageDescriptor> packageDescriptors = projectDescriptor.getPackageDescriptors();
			if (packageDescriptors != null) {
				for (IPackageDescriptor packageDescriptor : packageDescriptors) {
					projectDescriptor.initializeResourceFactoryRegistration(packageRegistry, packageDescriptor);
				}
			}
		}
	}

	/**
	 * Install lazy Migrators in the Migrator.Registry for all registered packages
	 * and their platform:/plugin and platform:/resource synonyms, which are
	 * determined by examining the genPackages.ecorePackage attribute in all
	 * genModels.
	 */
	public synchronized void initializeMigratorRegistry(/* ResourceSet resourceSet */) {
		IMigrator.Registry migratorRegistry = IMigrator.Registry.INSTANCE;

		// TODO Subclass ResourceSet adding a MigratorRegistry, then update this method
		// IMigrator.Registry packageRegistry = getMigratorRegistry(resourceSet);
		getProjectDescriptors();
		for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
			Collection<IPackageDescriptor> packageDescriptors = projectDescriptor.getPackageDescriptors();
			if (packageDescriptors != null) {
				for (IPackageDescriptor packageDescriptor : packageDescriptors) {
					projectDescriptor.initializeMigratorRegistration(migratorRegistry, packageDescriptor);
				}
			}
		}
	}

	/**
	 * Install Evolution in the EModelEvolution.Registry for all registered packages
	 * and their platform:/plugin and platform:/resource synonyms, which are
	 * determined by examining the genPackages.ecorePackage attribute in all
	 * genModels.
	 */
	public synchronized void initializeEvolutionRegistry(/* ResourceSet resourceSet */) {
		EModelEvolution.Registry migratorRegistry = EModelEvolution.Registry.INSTANCE;

		// TODO Subclass ResourceSet adding a EModelEvolutionRegistry, then update this
		// method
		// EModelEvolution.Registry packageRegistry =
		// getEModelEvolutionRegistry(resourceSet);
		getProjectDescriptors();
		for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
			Collection<IPackageDescriptor> packageDescriptors = projectDescriptor.getPackageDescriptors();
			if (packageDescriptors != null) {
				for (IPackageDescriptor packageDescriptor : packageDescriptors) {
					projectDescriptor.initializeEvolutionRegistration(migratorRegistry, packageDescriptor);
				}
			}
		}
	}

	/**
	 * Initialize the {@link EcorePlugin#getPlatformResourceMap()} so that in a
	 * standalone environment and in conjunction with
	 * {@link initializeURIMap(URIConverter)} URIs such as
	 * <tt>platform:/resource/<i>project</i></tt> and
	 * <tt>platform:/plugin/<i>project</i></tt> are useable.
	 * <p>
	 * Initialization is only necessary once and for a standalone environment. If
	 * <tt>force</tt> is true a re-initialization or plugin initialization may be
	 * forced.
	 */
	public synchronized void initializePlatformResourceMap(boolean force) {
		if (force || !initializedPlatformResourceMap) {
			initializedPlatformResourceMap = true;
			getProjectDescriptors();
			for (IProjectDescriptor projectDescriptor : getProjectDescriptors().values()) {
				projectDescriptor.initializePlatformResourceMap();
			}
		}
	}

	/**
	 * Ensure that both the {@link EcorePlugin#getPlatformResourceMap()} and
	 * {@link ResourceSet#getURIConverter()} are initialized so that
	 * <tt>platform:/resource/<i>project</i></tt> and
	 * <tt>platform:/plugin/<i>project</i></tt> are useable..
	 * 
	 * A null ResourceSet may be used to provoke initialization of the global
	 * EPackage.Registry.INSTANCE and URIConverter.URI_MAP.
	 */
	public void initializeResourceSet(ResourceSet resourceSet) {
		initializeURIResourceMap(resourceSet);
		initializePlatformResourceMap(false);
		initializeURIMap(resourceSet);
		initializeGenModelLocationMap(false);
		initializePackageRegistry(resourceSet);
		initializeResourceFactoryRegistry(resourceSet);
		initializeMigratorRegistry();
		initializeEvolutionRegistry();
	}

	/**
	 * Initialize the uriMap of a uriConverter so that each of
	 * <tt>platform:/resource/<i>project</i></tt> and
	 * <tt>platform:/plugin/<i>project</i></tt> resolve the workspace project
	 * resource else the plugin bundle for use in either standalone or plugin
	 * environment.
	 * <p>
	 * Note that in a plugin environment, a single <tt>platform:/resource/</tt> to
	 * <tt>platform:/plugin/</tt> mapping is sufficient since
	 * <tt>platform:/plugin/</tt> is directly resolveable by the Eclipse Platform.
	 */
	public synchronized void initializeURIMap(ResourceSet resourceSet) {
		getProjectDescriptors();
		Map<URI, URI> uriMap = getURIMap(resourceSet);
		for (String projectName : getProjectDescriptors().keySet()) {
			IProjectDescriptor projectDescriptor = getProjectDescriptors().get(projectName);
			projectDescriptor.initializeURIMap(uriMap);
		}
	}

	@Override
	public boolean isAdapterForType(Object type) {
		return (type instanceof Class<?>) && ((Class<?>) type).isAssignableFrom(StandaloneProjectMap.class);
	}

	@Override
	public String toString() {
		StringBuilder s = new StringBuilder();
		if (getProjectDescriptors() != null) {
			List<String> projectNames = new ArrayList<String>(getProjectDescriptors().keySet());
			Collections.sort(projectNames);
			for (String projectName : projectNames) {
				if (s.length() > 0) {
					s.append("\n");
				}
				s.append(projectName);
				s.append(" => ");
				s.append(getProjectDescriptors().get(projectName).getLocationURI());
			}
		}
		return s.toString();
	}

	/*
	 * public void printEPackageDescriptors(String projectName) { IProjectDescriptor
	 * projectDescriptor = getProjectDescriptor(projectName); if (projectDescriptor
	 * != null) { Collection<IPackageDescriptor> packageDescriptors =
	 * projectDescriptor.getPackageDescriptors(); for (IPackageDescriptor
	 * packageDescriptor : packageDescriptors) { if
	 * (packageDescriptor.foundDynamicModel()) { URI nsURI =
	 * packageDescriptor.getNsURI(); URI ecoreFileURI =
	 * packageDescriptor.getEcoreModelURI();
	 * System.out.println("Registered version " + nsURI + " with ecore file " +
	 * ecoreFileURI.toString()); EPackage ePackage =
	 * packageDescriptor.getEPackage();
	 * System.out.println("Loaded EPackage with nsURI = " + ePackage.getNsURI() +
	 * " and class " + ePackage.getClass().getName()); } if
	 * (packageDescriptor.foundGeneratedModel()) { URI nsURI =
	 * packageDescriptor.getNsURI(); { URI genmodelFileURI =
	 * packageDescriptor.getGenModelURI(); URI locationURI =
	 * projectDescriptor.getLocationURI(); URI absoluteGenModelURI =
	 * genmodelFileURI.resolve(locationURI); System.out.println(
	 * "Registered version " + nsURI + " with genmodel file " +
	 * genmodelFileURI.toString()); Resource genModelResource =
	 * resourceSet.createResource(absoluteGenModelURI,
	 * GenModelPackage.eINSTANCE.getNsURI()); try { genModelResource.load(null);
	 * GenModel genModel = (GenModel) genModelResource.getContents().get(0); } catch
	 * (IOException e) { e.printStackTrace(); } }
	 * 
	 * { // GenPackage staticGenPackage = null; Map<String, URI> nsuri2GenModelMap =
	 * EcorePlugin.getEPackageNsURIToGenModelLocationMap(false); URI genModelURI =
	 * nsuri2GenModelMap.get(nsURI.toString()); if (genModelURI != null) { Resource
	 * genModelResource = resourceSet.getResource(genModelURI, true); GenModel
	 * genModel = (GenModel) genModelResource.getContents().get(0);
	 * System.out.println("Successfully read genmodel file for nsURI " + nsURI); //
	 * staticGenPackage = genModel.findGenPackage(staticEPackage); } else {
	 * System.err.println("Not found"); } } }
	 * 
	 * } } else {
	 * System.out.println("Unable to find project descriptor for project " +
	 * projectName); }
	 * 
	 * System.out.println("Global Registry");
	 * printPackageRegistryContents(EPackage.Registry.INSTANCE);
	 * 
	 * System.out.println("Resource registry");
	 * printPackageRegistryContents(EModelPlugin.INSTANCE.getPackageRegistry()); }
	 * 
	 * private void printPackageRegistryContents(EPackage.Registry packageRegistry)
	 * { Set<String> nsURIKeys = new HashSet<String>(packageRegistry.keySet()); for
	 * (String nsURI : nsURIKeys) { EPackage ePackage =
	 * EModelPlugin.INSTANCE.getPackageRegistry().getEPackage(nsURI);
	 * System.out.println("Loaded EPackage with nsURI = " + ePackage.getNsURI() +
	 * " and class " + ePackage.getClass().getName()); } }
	 */
}
