package com.humanfactor.emf.util.projectmap.standalone;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.common.util.WrappedException;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.util.projectmap.standalone.plugin.StandaloneProjectMapPlugin;

/**
 * PackageDescriptor supports lazy class loading and initialization of a
 * compiled Ecore package. Class loading occurs in the context of the
 * ProjectMap, which performs classpath scans, so it is assumed that everything
 * is visible. Re-use in a larger context may require a new ProjectMap to be
 * created.
 * 
 * If a PackageDescriptor is installed under multiple URIs, the resource created
 * by the first load is shared by all subsequent resolutions.
 * 
 * If a PackageDescriptor is set to useModel, the *.ecore file is loaded to
 * provide the EPackage, rather than the Java className.
 */
public final class PackageDescriptor implements IPackageDescriptor.Internal {
	
	private static Logger logger = LoggerFactory.getLogger(PackageDescriptor.class);

	protected final IProjectDescriptor projectDescriptor;

	protected final URI nsURI;

	protected final URI genModelURI;

	protected String className = null;

	private URI dynamicPackageURI = null;

	private URI evolutionURI = null;

	private List<URI> nestedPackageNSURIs = new ArrayList<URI>();

	private boolean useDynamicModel = false;

	private EPackage ePackage = null;

	private EModelEvolution evolution = null;

	private String resourceFactoryClassName = null;
	private String migratorClassName = null;
	private String migratorSourcePackageURI = null;
	private String migratorTargetPackageURI = null;

	public PackageDescriptor(IProjectDescriptor projectDescriptor, URI nsURI, URI genModelURI) {
		this.projectDescriptor = projectDescriptor;
		this.nsURI = nsURI;
		this.genModelURI = genModelURI;
	}

	@Override
	public void addNestedPackage(URI nsURI) {
		nestedPackageNSURIs.add(nsURI);
	}

	@Override
	public List<URI> getNestedPackageNSURIs() {
		return nestedPackageNSURIs;
	}

	@Override
	public void addDynamicPackage(String dynamicPackagePath) {
		URI dynamicPackagePathURI = URI.createURI(dynamicPackagePath);
		//URI uri = URI.createURI(dynamicPackagePath);
		//URI locationURI = projectDescriptor.getLocationURI();
		//URI absoluteGenModelURI = genModelURI.resolve(locationURI);
		//URI absolutePackageURI = uri.resolve(absoluteGenModelURI);
		//URI dynamicPackagePathURI = absolutePackageURI.deresolve(locationURI, true,
		// true, true);
		if (dynamicPackageURI == null) {
			dynamicPackageURI = dynamicPackagePathURI;
		} else {
			String message;
			if (!dynamicPackageURI.equals(dynamicPackagePathURI)) {
				message = "Dynamic model with nsURI " + nsURI + " at location " + dynamicPackageURI
						+ " already exists. Cannot add same dynamic model with nSURI at different location "
						+ dynamicPackagePathURI;
			} else {
				message = "Found both dynamic and generated models for nsURI " + nsURI;
			}
			//StandaloneProjectMapPlugin.INSTANCE.log(message);
			logger.warn(message);
		}
	}

	@Override
	public void setEvolutionPath(String evolutionPath) {
		URI evolutionPathURI = URI.createURI(evolutionPath);
		if (evolutionPathURI.fragment() == null) {
			evolutionPathURI.appendFragment("");
		}
		// URI uri = URI.createURI(dynamicPackagePath);
		// URI locationURI = projectDescriptor.getLocationURI();
		// URI absoluteGenModelURI = genModelURI.resolve(locationURI);
		// URI absolutePackageURI = uri.resolve(absoluteGenModelURI);
		// URI dynamicPackagePathURI = absolutePackageURI.deresolve(locationURI, true,
		// true, true);
		if (evolutionURI == null) {
			evolutionURI = evolutionPathURI;
		} else {
			if (!evolutionURI.equals(evolutionPathURI)) {
				StandaloneProjectMapPlugin.INSTANCE.log("Evolution with nsURI " + nsURI + " at location " + evolutionURI
						+ " already exists. Cannot add evolution with nSURI at different location " + evolutionPathURI);
			} else {
				StandaloneProjectMapPlugin.INSTANCE.log("Found multiple evolutions for nsURI " + nsURI);
			}
		}
	}

	@Override
	public String getEvolutionPath() {
		return evolutionURI == null ? null : evolutionURI.toString();
	}

	public EModelEvolution getEvolutionOrig() {
		if (evolution == null) {
			URI uri = evolutionURI.resolve(projectDescriptor.getLocationURI());
			ResourceSet resourceSet = new ResourceSetImpl();
			this.evolution = (EModelEvolution) resourceSet.getEObject(uri, true);
			EcoreUtil.resolveAll(resourceSet);
			resourceSet.getResources().clear();
		}
		return evolution;
	}

	@Override
	public String getResourceFactoryClassName() {
		return resourceFactoryClassName;
	}

	@Override
	public void setResourceFactoryClassName(String factoryClassName) {
		this.resourceFactoryClassName = factoryClassName;
	}

	@Override
	public String getMigratorClassName() {
		return migratorClassName;
	}

	@Override
	public void setMigratorClassName(String migratorClassName) {
		this.migratorClassName = migratorClassName;
	}

	@Override
	public String getMigratorSourcePackageURI() {
		return migratorSourcePackageURI;
	}

	@Override
	public void setMigratorSourcePackageURI(String migratorSourcePackageURI) {
		this.migratorSourcePackageURI = migratorSourcePackageURI;
	}

	@Override
	public String getMigratorTargetPackageURI() {
		return migratorTargetPackageURI;
	}

	@Override
	public void setMigratorTargetPackageURI(String migratorTargetPackageURI) {
		this.migratorTargetPackageURI = migratorTargetPackageURI;
	}

	@Override
	public GenModelEcorePackageHandler createGenModelEcorePackageHandler() {
		return new GenModelEcorePackageHandler(this);
	}

	@Override
	public EFactory getEFactory() {
		return null;
	}

	@Override
	public EPackage getEPackage() {
		if (ePackage == null) {
			if (useDynamicModel) {
				URI uri = dynamicPackageURI.resolve(projectDescriptor.getLocationURI());
				// The EPackage is the resource's root object — address it with the "/" fragment. Without it,
				// getEObject has no fragment to resolve and returns null (the dynamic_package location is
				// stamped without one). Register the Ecore resource factory locally so the .ecore loads
				// standalone even when nothing has registered it globally.
				if (uri.fragment() == null) {
					uri = uri.appendFragment("/");
				}
				ResourceSet resourceSet = new ResourceSetImpl();
				resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
						.put("ecore", new EcoreResourceFactoryImpl());
				ePackage = (EPackage) resourceSet.getEObject(uri, true);
				EcoreUtil.resolveAll(resourceSet);
				resourceSet.getResources().clear();
			} else if (className != null) {
				try {
					Class<?> javaClass = Class.forName(className);
					Field field = javaClass.getField("eINSTANCE");
					ePackage = (EPackage) field.get(null);
				} catch (ClassNotFoundException e) {
					throw new WrappedException(e);
				} catch (IllegalAccessException e) {
					throw new WrappedException(e);
				} catch (NoSuchFieldException e) {
					throw new WrappedException(e);
				}
			} else {
				Object object = EPackage.Registry.INSTANCE.get(nsURI.toString());
				if (object instanceof EPackage) {
					ePackage = (EPackage) object;
				} // else if (object instanceof EPackage.Descriptor) {
					// ePackage = ((EPackage.Descriptor) object).getEPackage();
					// }
			}
		}
		// System.out.println("GetEPackage " + nsURI);
		// System.out.println(DomainUtil.debugSimpleName(this) + " " + nsURI
		// + " " + DomainUtil.debugSimpleName(ePackage));
		return ePackage;
	}

	@Override
	public URI getDynamicEcoreModelURI() {
		return dynamicPackageURI != null ? dynamicPackageURI.trimFragment() : null;
	}

	@Override
	public URI getGenModelURI() {
		return genModelURI;
	}

	@Override
	public URI getNsURI() {
		return nsURI;
	}

	@Override
	public IProjectDescriptor getProjectDescriptor() {
		return projectDescriptor;
	}

	@Override
	public void setGeneratedPackageClassName(String className) {
		this.className = className;
	}

	@Override
	public void setUseModel(boolean useDynamicModel, EPackage.Registry packageRegistry) {
		if (packageRegistry == null) {
			packageRegistry = StandaloneProjectMap.getPackageRegistry(null);
		}
		this.useDynamicModel = useDynamicModel;
		String nsURIString = nsURI.toString();
		if (packageRegistry.get(nsURIString) != this) {
			packageRegistry.put(nsURIString, this);
		}
		updatePackageRegistry(packageRegistry);
	}

	@Override
	public void setUseModelAndPreloadedPackage(final EPackage ePackage, EPackage.Registry packageRegistry) {
		if (packageRegistry == null) {
			packageRegistry = StandaloneProjectMap.getPackageRegistry(null);
		}
		this.ePackage = null;
		this.useDynamicModel = true;
		String nsURIString = nsURI.toString();
		packageRegistry.put(nsURIString, new EPackage.Descriptor() {

			@Override
			public EPackage getEPackage() {
				return ePackage;
			}

			@Override
			public EFactory getEFactory() {
				return null;
			}
		});
		updatePackageRegistry(packageRegistry);
	}

	@Override
	public void setUsePreloadedPackage(EPackage ePackage, EPackage.Registry packageRegistry) {
		if (packageRegistry == null) {
			packageRegistry = StandaloneProjectMap.getPackageRegistry(null);
		}
		this.ePackage = ePackage;
		this.useDynamicModel = false;
		String nsURIString = nsURI.toString();
		if (packageRegistry.get(nsURIString) != this) {
			packageRegistry.put(nsURIString, this);
		}
		updatePackageRegistry(packageRegistry);
	}

	private void updatePackageRegistry(EPackage.Registry packageRegistry) {
		URI resourceURI = projectDescriptor.getPlatformResourceURI();
		URI pluginURI = projectDescriptor.getPlatformPluginURI();
		URI ecoreURI = dynamicPackageURI.trimFragment();
		String ecorePackageResourceURIString = ecoreURI.resolve(resourceURI).toString();
		String ecorePackagePluginURIString = ecoreURI.resolve(pluginURI).toString();
		if (packageRegistry.get(ecorePackageResourceURIString) != this) {
			packageRegistry.put(ecorePackageResourceURIString, this);
		}
		if (packageRegistry.get(ecorePackagePluginURIString) != this) {
			packageRegistry.put(ecorePackagePluginURIString, this);
		}
	}

	@Override
	public String toString() {
		StringBuilder s = new StringBuilder();
		s.append(nsURI);
		s.append(" => ");
		s.append(className);
		if (genModelURI != null) {
			s.append(", ");
			s.append(genModelURI);
		}
		if (dynamicPackageURI != null) {
			s.append(", ");
			s.append(dynamicPackageURI);
		}
		return s.toString();
	}

	@Override
	public void unload(EPackage.Registry packageRegistry) {
		ePackage = null;
		packageRegistry.put(nsURI.toString(), this);
		URI resourceURI = projectDescriptor.getPlatformResourceURI();
		URI pluginURI = projectDescriptor.getPlatformPluginURI();
		URI ecoreURI = dynamicPackageURI.trimFragment();
		packageRegistry.put(ecoreURI.resolve(resourceURI).toString(), this);
		packageRegistry.put(ecoreURI.resolve(pluginURI).toString(), this);
	}

	@Override
	public boolean foundGeneratedModel() {
		return genModelURI != null;
	}

	@Override
	public boolean foundDynamicModel() {
		return dynamicPackageURI != null;
	}

	@Override
	public boolean useDynamicModel() {
		return useDynamicModel;
	}

}