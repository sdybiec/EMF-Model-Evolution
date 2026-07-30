package com.humanfactor.emf.emodel.packageevolution.factory.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.BatchEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.upgrade.VersionIdentifier;
import com.humanfactor.emf.util.projectmap.ProjectMap;
import com.humanfactor.emf.util.projectmap.standalone.IPackageDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.IProjectDescriptor;
import com.humanfactor.emf.util.projectmap.standalone.StandaloneProjectMap;

/* 
 * Use an enhanced version of the ProjectMap utility to gather all the EMF configuration information 
 * on the EPackages, Resource.Factory, etc to populate the Evolution with as much as possible 
 */
public class PluginEPackageEvolutionBuilder extends BatchEPackageEvolutionBuilder {

	private static Logger logger = LoggerFactory.getLogger(PluginEPackageEvolutionBuilder.class);

	ResourceSet resourceSet;
	StandaloneProjectMap projectMap;
	List<String> projectNames;
	MetadataExtractor extractor;
	String packageId;

	public PluginEPackageEvolutionBuilder(List<String> projectNames, MetadataExtractor extractor,
			String packageId) {
		super();
		this.projectNames = projectNames;
		this.extractor = extractor;
		this.packageId = packageId;
		this.resourceSet = new ResourceSetImpl();

		// StandaloneProjectMap.getAdapter(resourceSet);
		// projectMap = StandaloneProjectMap.findAdapter(resourceSet);

		ProjectMap.findOrCreateProjectMap(resourceSet);
		projectMap = ProjectMap.findProjectMap(resourceSet);

	}

	@Override
	public List<DynamicEPackageDescriptor> buildDynamicEPackageDescriptors()
			throws EPackageEvolutionFactoryException {
		List<DynamicEPackageDescriptor> descriptors = new ArrayList<DynamicEPackageDescriptor>();
		try {
			for (String projectName : projectNames) {
				IProjectDescriptor projectDescriptor = projectMap.getProjectDescriptor(projectName);
				if (projectDescriptor != null) {
					Collection<IPackageDescriptor> packageDescriptors = projectDescriptor
							.getPackageDescriptors();
					for (IPackageDescriptor packageDescriptor : packageDescriptors) {
						if (packageDescriptor.foundDynamicModel()) {
							URI nsURI = packageDescriptor.getNsURI();
							String onePackageId = extractor.extractPackageId(nsURI);
							if (onePackageId.equals(packageId)) {
								List<DynamicEPackageDescriptor> descriptorList = createDynamicEPackageDecriptor(packageDescriptor);
								descriptors.addAll(descriptorList);
								for (DynamicEPackageDescriptor dynamicEPackageDescriptor : descriptorList) {
									URI ecoreFileURI = packageDescriptor.getDynamicEcoreModelURI();
									logger.debug("Registered version "
											+ dynamicEPackageDescriptor.getVersionId() + " with ecore file "
											+ ecoreFileURI.toString());
								}
							}
						}
					}
				} else {
					logger.error("Unable to find project descriptor for project " + projectName);
				}
			}

		} catch (EPackageEvolutionFactoryException e) {
			throw new EPackageEvolutionFactoryException(e.getMessage(), e);
		}
		return descriptors;
	}

	public List<DynamicEPackageDescriptor> createDynamicEPackageDecriptor(IPackageDescriptor packageDescriptor)
			throws EPackageEvolutionFactoryException {
		List<DynamicEPackageDescriptor> descriptors = new ArrayList<DynamicEPackageDescriptor>();
		DynamicEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createDynamicEPackageDescriptor();

		URI ecoreNsURI = packageDescriptor.getNsURI();
		IProjectDescriptor projectDescriptor = packageDescriptor.getProjectDescriptor();
		URI relativeEcoreFileURI = packageDescriptor.getDynamicEcoreModelURI();
		
		URI platformURI = projectDescriptor.getPlatformPluginURI(relativeEcoreFileURI.toString());
		URI absoluteURI = relativeEcoreFileURI.resolve(projectDescriptor.getLocationURI());
		
		if (EMFPlugin.IS_ECLIPSE_RUNNING) {	
			descriptor.setEcoreFileURI(platformURI);
		} else {
			descriptor.setEcoreFileURI(absoluteURI);
		}

		descriptor.setVersionId(extractor.extractVersion(ecoreNsURI));
		descriptor.setProjectName(projectDescriptor.getName());
		String actualNsURI = packageDescriptor.getEPackage().getNsURI();

		logger.debug("Full path to ecore file for " + actualNsURI.toString() + " is '" + absoluteURI + "'");
		// String actualNsURI =
		// extractor.getNsURI(packageDescriptor.getEcoreModelURI());
		URI composedNsURI;
		try {
			composedNsURI = nsURIformatter.formatURI(extractor.extractNsURISchemeAndHostName(ecoreNsURI),
					extractor.extractVersion(ecoreNsURI), extractor.extractPackageId(ecoreNsURI));
		} catch (VersionedEPackageException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
		if (!actualNsURI.equals(composedNsURI.toString())) {
			// The composed nsURI is a best-effort reconstruction from scheme+host + version + packageId, so it
			// cannot round-trip an nsURI whose packageId sits several path segments deep under an empty authority
			// (e.g. a brown-field http:///.../extlibrary.ecore/1.0.0). The actual nsURI is authoritative and used
			// below regardless, so this is a debug diagnostic, not a warning — it fires on legitimate nsURIs.
			logger.debug("Composed nsURI '" + composedNsURI + "' does not reconstruct the actual nsURI '"
					+ actualNsURI + "' (using the actual) for ecore file URI '" + ecoreNsURI.path() + "'");
		}

		descriptor.setNsURI(actualNsURI);

		descriptors.add(descriptor);
		return descriptors;
	}

	@Override
	public List<GeneratedEPackageDescriptor> buildGeneratedEPackageDescriptors()
			throws EPackageEvolutionFactoryException {
		List<GeneratedEPackageDescriptor> descriptors = new ArrayList<GeneratedEPackageDescriptor>();

		try {
			for (String projectName : projectNames) {
				IProjectDescriptor projectDescriptor = projectMap.getProjectDescriptor(projectName);
				if (projectDescriptor != null) {
					Collection<IPackageDescriptor> packageDescriptors = projectDescriptor
							.getPackageDescriptors();
					for (IPackageDescriptor packageDescriptor : packageDescriptors) {

						if (packageDescriptor.foundGeneratedModel()) {
							URI nsURI = packageDescriptor.getNsURI();
							String onePackageId = extractor.extractPackageId(nsURI);
							if (onePackageId.equals(packageId)) {
								URI genmodelFileURI = packageDescriptor.getGenModelURI();
								List<GeneratedEPackageDescriptor> descriptorList = createGeneratedEPackageDescriptor(packageDescriptor);
								descriptors.addAll(descriptorList);
								for (GeneratedEPackageDescriptor generatedEPackageDescriptor : descriptorList) {
									logger.debug("Registered version "
											+ generatedEPackageDescriptor.getVersionId()
											+ " with genmodel file " + genmodelFileURI.toString());
								}
							}
						}
					}
				} else {
					logger.error("Unable to find project descriptor for project " + projectName);
				}
			}

		} catch (EPackageEvolutionFactoryException e) {
			throw new EPackageEvolutionFactoryException(e.getMessage(), e);
		}

		return descriptors;
	}

	public List<GeneratedEPackageDescriptor> createGeneratedEPackageDescriptor(
			IPackageDescriptor packageDescriptor) throws EPackageEvolutionFactoryException {
		List<GeneratedEPackageDescriptor> descriptors = new ArrayList<GeneratedEPackageDescriptor>();
		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		VersionIdentifier versionId = extractor.extractVersion(packageDescriptor.getNsURI());
		descriptor.setVersionId(versionId);

		IProjectDescriptor projectDescriptor = packageDescriptor.getProjectDescriptor();
		URI relativeEcoreFileURI = packageDescriptor.getGenModelURI();
		URI platformURI = projectDescriptor.getPlatformPluginURI(relativeEcoreFileURI.toString());
		URI absoluteURI = relativeEcoreFileURI.resolve(projectDescriptor.getLocationURI());
		descriptor.setGenModelURI(platformURI);

		URI nsURI = packageDescriptor.getNsURI();
		logger.debug("Setting nsURI to " + nsURI.toString() + " for .genmodel file '"
				+ packageDescriptor.getGenModelURI());
		logger.debug("Full path to genmodel file for " + nsURI.toString() + " is '" + absoluteURI + "'");
		descriptor.setNsURI(nsURI.toString());
		descriptor.setProjectName(projectDescriptor.getName());

		String resourceFactoryClassName = packageDescriptor.getResourceFactoryClassName();
		descriptor.setResourceFactoryImplClassName(resourceFactoryClassName);
		descriptors.add(descriptor);

		return descriptors;
	}

	protected URI formatNsURI(URI ecoreURI) throws VersionedEPackageException,
			EPackageEvolutionFactoryException {
		URI formattedURI = nsURIformatter.formatURI(extractor.extractNsURISchemeAndHostName(ecoreURI),
				extractor.extractVersion(ecoreURI), extractor.extractPackageId(ecoreURI));
		return formattedURI;
	}

	public ResourceSet getResourceSet() {
		return resourceSet;
	}

	@Override
	public String getPackageId() throws EPackageEvolutionFactoryException {
		return packageId;
	}

}
