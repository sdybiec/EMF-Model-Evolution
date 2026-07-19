package com.humanfactor.emf.util.projectmap.standalone;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.common.util.WrappedException;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.common.LoggingUtils;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.emodel.util.EModelResourceFactoryImpl;
import com.humanfactor.emf.util.projectmap.standalone.plugin.StandaloneProjectMapPlugin;

public class StandaloneProjectDescriptor implements IProjectDescriptor.Internal {

	/**
	 * The project/bundle/plugin name; e.g. "org.eclipse.emf.ecore"
	 */
	protected final String name;

	/**
	 * The resolveable location.
	 */
	protected final URI locationURI;

	/**
	 * Map from local Model URI to lazy EPackageDescriptor. e.g. from
	 * "model/Ecore.ecore".
	 */
	private Map<URI, IPackageDescriptor> nsURI2packageDescriptor = null;

	public StandaloneProjectDescriptor(String name, URI locationURI) {
		this.name = name;
		this.locationURI = locationURI;
	}

	@Override
	public IPackageDescriptor.Internal createPackageDescriptor(URI nsURI, URI genModelURI) {
		IPackageDescriptor.Internal packageDescriptor = new PackageDescriptor(this, nsURI, genModelURI);
		if (nsURI2packageDescriptor == null) {
			nsURI2packageDescriptor = new HashMap<URI, IPackageDescriptor>();
		}
		nsURI2packageDescriptor.put(nsURI, packageDescriptor);
		return packageDescriptor;
	}

	@Override
	public URI getLocationURI() {
		return locationURI;
	}

	@Override
	public URI getLocationURI(String projectRelativeFileName) {
		return URI.createURI(projectRelativeFileName).resolve(locationURI);
	}

	@Override
	public File getLocationFile(String projectRelativeFileName) {
		return new File(getLocationURI(projectRelativeFileName).toFileString());
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public IPackageDescriptor getPackageDescriptor(URI nsURI) {
		return nsURI2packageDescriptor != null ? nsURI2packageDescriptor.get(nsURI) : null;
	}

	@Override
	public Collection<IPackageDescriptor> getPackageDescriptors() {
		return nsURI2packageDescriptor != null ? nsURI2packageDescriptor.values() : null;
	}

	@Override
	public URI getPlatformPluginURI() {
		return URI.createPlatformPluginURI("/" + name + "/", true);
	}

	@Override
	public URI getPlatformPluginURI(String projectRelativeFileName) {
		return URI.createURI(projectRelativeFileName).resolve(getPlatformPluginURI());
	}

	@Override
	public URI getPlatformResourceURI() {
		return URI.createPlatformResourceURI("/" + name + "/", true);
	}

	@Override
	public URI getPlatformResourceURI(String projectRelativeFileName) {
		return URI.createURI(projectRelativeFileName).resolve(getPlatformResourceURI());
	}

	public void installEcoreModel(ResourceSet resourceSet, URI nsURI) {
		IPackageDescriptor packageDescriptor = getPackageDescriptor(nsURI);
		if (packageDescriptor != null) {
			EPackage.Registry packageRegistry = StandaloneProjectMap.getPackageRegistry(resourceSet);
			URI ecoreModelURI = packageDescriptor.getDynamicEcoreModelURI();
			URI resourceURI = getPlatformResourceURI();
			URI pluginURI = getPlatformPluginURI();
			URI ecorePackageResourceURI = ecoreModelURI.resolve(resourceURI);
			URI ecorePackagePluginURI = ecoreModelURI.resolve(pluginURI);
			packageRegistry.remove(ecorePackageResourceURI.toString());
			packageRegistry.remove(ecorePackagePluginURI.toString());
			packageRegistry.remove(nsURI.toString());
			URI modelURI = ecoreModelURI.resolve(locationURI);
			Map<URI, URI> uriMap = StandaloneProjectMap.getURIMap(resourceSet);
			uriMap.put(resourceURI, modelURI);
			uriMap.put(pluginURI, modelURI);
			uriMap.put(nsURI, modelURI);
		}
	}

	@Override
	public void initializeGenModelLocationMap() {
		Collection<IPackageDescriptor> packageDescriptors = getPackageDescriptors();
		if (packageDescriptors != null) {
			Map<String, URI> ePackageNsURIToGenModelLocationMap = EcorePlugin
					.getEPackageNsURIToGenModelLocationMap(false);
			for (IPackageDescriptor packageDescriptor : packageDescriptors) {
				URI nsURI = packageDescriptor.getNsURI();
				URI genModelURI = packageDescriptor.getGenModelURI();
				// A dynamic-only package has no genmodel; skip it rather than NPE on resolve().
				if (genModelURI != null) {
					ePackageNsURIToGenModelLocationMap.put(nsURI.toString(), genModelURI.resolve(locationURI));
				}
			}
		}
	}

	@Override
	public void initializePackageRegistration(EPackage.Registry packageRegistry, IPackageDescriptor packageDescriptor) {
		URI ecoreModelURI = packageDescriptor.getDynamicEcoreModelURI();
		if (ecoreModelURI != null) {
			URI resourceURI = getPlatformResourceURI();
			URI pluginURI = getPlatformPluginURI();
			URI ecorePackageResourceURI = ecoreModelURI.resolve(resourceURI);
			URI ecorePackagePluginURI = ecoreModelURI.resolve(pluginURI);
			packageRegistry.put(packageDescriptor.getNsURI().toString(), packageDescriptor);
			packageRegistry.put(ecorePackageResourceURI.toString(), packageDescriptor);
			packageRegistry.put(ecorePackagePluginURI.toString(), packageDescriptor);
		}
	}

	@Override
	public void initializeResourceFactoryRegistration(Resource.Factory.Registry resourceFactoryRegistry,
			IPackageDescriptor packageDescriptor) {
		final String className = packageDescriptor.getResourceFactoryClassName();
		if (className != null) {
			resourceFactoryRegistry.getContentTypeToFactoryMap().put(packageDescriptor.getNsURI().toString(),
					new Resource.Factory.Descriptor() {

						@Override
						public Factory createFactory() {
							Factory factory;
							try {
								Class<?> javaClass = Class.forName(className);
								factory = (Factory) javaClass.newInstance();
							} catch (ClassNotFoundException e) {
								throw new WrappedException(e);
							} catch (IllegalAccessException e) {
								throw new WrappedException(e);
							} catch (InstantiationException e) {
								throw new WrappedException(e);
							}
							return factory;
						}
					});
		} else {
			if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
				LoggingUtils.logInfo(StandaloneProjectMapPlugin.getPlugin(), "Package descriptor for "
						+ packageDescriptor.getNsURI() + " has no resource factory class name");
			}
		}
	}

	@Override
	public void initializeMigratorRegistration(IMigrator.Registry migratorRegistry,
			final IPackageDescriptor packageDescriptor) {
		final String className = packageDescriptor.getMigratorClassName();
		if (className != null) {
			migratorRegistry.put(packageDescriptor.getNsURI().toString(), new IMigrator.Descriptor() {

				@Override
				public String getTargetEModelPackageURI() {
					return packageDescriptor.getMigratorTargetPackageURI();
				}

				@Override
				public String getSourceEModelPackageURI() {
					return packageDescriptor.getMigratorSourcePackageURI();
				}

				@Override
				public IMigrator getMigrator() {
					IMigrator migrator;
					try {
						Class<?> javaClass = Class.forName(className);
						migrator = (IMigrator) javaClass.newInstance();
					} catch (ClassNotFoundException e) {
						throw new WrappedException(e);
					} catch (IllegalAccessException e) {
						throw new WrappedException(e);
					} catch (InstantiationException e) {
						throw new WrappedException(e);
					}
					return migrator;
				}
			});
		} else {
			if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
				LoggingUtils.logInfo(StandaloneProjectMapPlugin.getPlugin(), "Package descriptor for "
						+ packageDescriptor.getNsURI() + " has no migrator class name");
			}
		}
	}

	@Override
	public void initializeEvolutionRegistration(EModelEvolution.Registry evolutionRegistry,
			final IPackageDescriptor packageDescriptor) {
		final String evolutionPath = packageDescriptor.getEvolutionPath();
		if (evolutionPath != null) {
			final URI evolutionURI = URI.createURI(evolutionPath);
			evolutionRegistry.put(packageDescriptor.getNsURI().toString(), new EModelEvolution.Descriptor() {

				@Override
				public EModelEvolution getEModelEvolution() {
					IProjectDescriptor projectDescriptor = packageDescriptor.getProjectDescriptor();
					URI uri = evolutionURI.resolve(projectDescriptor.getLocationURI());

					/*
					 * getEObject must have a fragment to tell which object to retrieve. An empty
					 * fragment returns the root object
					 */
					if (uri.fragment() == null) {
						uri.appendFragment("");
					}
					ResourceSet resourceSet = new ResourceSetImpl();
					resourceSet.getPackageRegistry().put(EModelPackage.eNS_URI, EModelPackage.eINSTANCE);
					resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(EModelPackage.eNS_URI,
							new EModelResourceFactoryImpl());
					Resource resource = resourceSet.createResource(uri, EModelPackage.eNS_URI);
					EModelEvolution evolution;
					try {
						resource.load(null);
						evolution = (EModelEvolution) resource.getContents().get(0);
					} catch (IOException e) {
						LoggingUtils.logError(StandaloneProjectMapPlugin.getPlugin(), e);
						evolution = null;
					}
					// EModelEvolution evolution = (EModelEvolution) resourceSet.getEObject(uri,
					// true);
					EcoreUtil.resolveAll(resourceSet);
					resourceSet.getResources().clear();
					return evolution;
				}

			});
		} else {
			if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
				LoggingUtils.logInfo(StandaloneProjectMapPlugin.getPlugin(),
						"Evolution descriptor for " + packageDescriptor.getNsURI() + " has no evolution resource.");
			}
		}
	}

	@Override
	public void initializePlatformResourceMap() {
		Map<String, URI> platformResourceMap = EcorePlugin.getPlatformResourceMap();
		platformResourceMap.put(name, locationURI);
	}

	@Override
	public void initializeURIMap(Map<URI, URI> uriMap) {
		URI resourceURI = getPlatformResourceURI();
		URI pluginURI = getPlatformPluginURI();
		uriMap.put(resourceURI, locationURI);
		uriMap.put(pluginURI, locationURI);
	}

	@Override
	public String toString() {
		return name + " => " + locationURI.toString();
	}

	@Override
	public void useModelsAndPreloadedPackages(Resource ecoreResource) {
		for (EObject eObject : ecoreResource.getContents()) {
			if (eObject instanceof EPackage) {
				EPackage ePackage = (EPackage) eObject;
				IPackageDescriptor packageDescriptor = getPackageDescriptor(URI.createURI(ePackage.getNsURI()));
				if (packageDescriptor != null) {
					packageDescriptor.setUseModelAndPreloadedPackage(ePackage, null);
				}
			}
		}
	}

	@Override
	public void usePreloadedPackages(Resource ecoreResource) {
		for (EObject eObject : ecoreResource.getContents()) {
			if (eObject instanceof EPackage) {
				EPackage ePackage = (EPackage) eObject;
				IPackageDescriptor packageDescriptor = getPackageDescriptor(URI.createURI(ePackage.getNsURI()));
				if (packageDescriptor != null) {
					packageDescriptor.setUsePreloadedPackage(ePackage, null);
				}
			}
		}
	}
}