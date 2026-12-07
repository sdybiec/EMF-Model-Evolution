package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.codegen.ecore.genmodel.GenModel;
import org.eclipse.emf.codegen.ecore.genmodel.GenModelPackage;
import org.eclipse.emf.codegen.ecore.genmodel.GenPackage;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.impl.OptionalDependencies;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.util.ExceptionUtil;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public class GeneratedEPackageEvolutionBuilder extends ModelDirectoryEPackageEvolutionBuilder {

	private static Logger logger = LoggerFactory.getLogger(GeneratedEPackageEvolutionBuilder.class);

	private String[] genModelFileNames;
	protected String packageId;
	ResourceSet resourceSet;

	public GeneratedEPackageEvolutionBuilder(String versionedModelsRootDirectory, String[] genModelFileNames) {
		this(URI.createURI(versionedModelsRootDirectory), genModelFileNames);
	}
	
	public GeneratedEPackageEvolutionBuilder(URI modelDirectoryURI, String[] genModelFileNames) {
		// Extractor assumes adherence hierarchical directory structure convention
		this(modelDirectoryURI, genModelFileNames, new URISegmentMetadataExtractor(2, 3, 4, "http"));
	}

	public GeneratedEPackageEvolutionBuilder(URI modelDirectoryURI, String[] genModelFileNames,
			MetadataExtractor extractor) {
		super(modelDirectoryURI, extractor);
		this.genModelFileNames = genModelFileNames;
	}

	@Override
	public List<URI> scanForEcoreFiles() {
		return Collections.emptyList();
	}

	@Override
	public List<DynamicEPackageDescriptor> createDynamicEPackageDescriptor(URI ecoreFileURI)
			throws EPackageEvolutionFactoryException {
		return Collections.emptyList();
	}

	@Override
	public List<URI> scanForGenModelFiles() {
		return scanForFiles(genModelFileNames);
	}

	@Override
	public List<GeneratedEPackageDescriptor> createGeneratedEPackageDecriptor(URI genModelFileURI)
			throws EPackageEvolutionFactoryException {
		if (!OptionalDependencies.isCodegenAvailable()) {
			throw new EPackageEvolutionFactoryException(
					OptionalDependencies.codegenMissing("Reading the GenModel " + genModelFileURI));
		}
		List<GeneratedEPackageDescriptor> descriptors = new ArrayList<GeneratedEPackageDescriptor>();
		GeneratedEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createGeneratedEPackageDescriptor();
		VersionIdentifier versionId = extractor.extractVersion(genModelFileURI);
		descriptor.setVersionId(versionId);
		descriptor.setGenModelURI(genModelFileURI);

		URI nsURI;
		try {
			nsURI = formatNsURI(genModelFileURI);
		} catch (VersionedEPackageException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
		logger.debug("Setting nsURI to " + nsURI.toString() + " for .genmodel file '" + genModelFileURI);
		descriptor.setNsURI(nsURI.toString());

		try {
			GenModel genModel = loadGenModel(genModelFileURI);
			List<GenPackage> genPackages = genModel.getGenPackages();
			for (GenPackage genPackage : genPackages) {
				// EcoreUtil.resolveAll(genPackage);
				EPackage ePackage = genPackage.getEcorePackage();
				descriptor.setNsURI(ePackage.getNsURI());

				String packagePackageName;
				if (!genModel.isSuppressInterfaces()) {
					packagePackageName = genPackage.getClassPackageName();
				} else {
					packagePackageName = genPackage.getReflectionPackageName();
				}
				String packageClassName = genPackage.getPackageClassName();
				logger.debug("PackageImpl class name is " + packagePackageName + "." + packageClassName);
				descriptor.setPackageImplClassName(packagePackageName + "." + packageClassName);

				String utilPackageName = genPackage.getUtilitiesPackageName();
				String resourceFactoryClassName = genPackage.getResourceFactoryClassName();
				logger.debug("ResourceFactoryImpl class name is " + utilPackageName + "." + resourceFactoryClassName);
				descriptor.setResourceFactoryImplClassName(utilPackageName + "." + resourceFactoryClassName);

				descriptors.add(descriptor);
			}

		} catch (IOException e) {
			throw new EPackageEvolutionFactoryException(e);
		}

		return descriptors;
	}

	private GenModel loadGenModel(URI genModelFileURI) throws IOException {
		GenModel genModel = null;
		ResourceSet genModelResourceSet = createResourceSet();
		Resource genModelResource = genModelResourceSet.createResource(genModelFileURI);
		if (genModelResource != null) {
			genModelResource.load(null);
			List<EObject> contents = genModelResource.getContents();
			for (EObject object : contents) {
				if (object instanceof GenModel) {
					genModel = (GenModel) object;
					logger.debug("Loaded genModel '" + genModelFileURI.toFileString());
					break;
				}
			}
		} else {
			logger.debug("Unable to create resource for URI: '" + genModelFileURI);
		}

		if (genModel != null) {
			// genModel.reconcile();
			// genModel.setCanGenerate(true);
		} else {
			logger.warn("No GenModel found for URI: '" + genModelFileURI);
		}

		return genModel;
	}

	@Override
	public String getPackageId() throws EPackageEvolutionFactoryException {
		if (packageId == null) {
			List<URI> genModelFileURIs = scanForGenModelFiles();
			for (URI genModelFileURI : genModelFileURIs) {
				try {
					String onePackageId = extractor.extractPackageId(genModelFileURI);
					if (packageId == null) {
						packageId = onePackageId;
					} else {
						if (!packageId.equals(onePackageId)) {
							throw new EPackageEvolutionFactoryException(
									"Package ID must be the same for all packages. '" + packageId
											+ "' does not match '" + onePackageId + "' in ecore file URI '"
											+ genModelFileURI.path() + "'");
						}
					}
				} catch (EPackageEvolutionFactoryException e) {
					logger.error(ExceptionUtil.getStackTrace(e), e);
				}
			}
		}
		return packageId;
	}

	private ResourceSet createResourceSet() {
		if (resourceSet == null) {
			resourceSet = new ResourceSetImpl();
			Resource.Factory.Registry resourceFactoryReg = Resource.Factory.Registry.INSTANCE;
			resourceFactoryReg.getExtensionToFactoryMap().put("genmodel", new EcoreResourceFactoryImpl());
			resourceFactoryReg.getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
			EPackage.Registry packageRegistry = EPackage.Registry.INSTANCE;
			packageRegistry.put("http://www.eclipse.org/emf/2002/GenModel", GenModelPackage.eINSTANCE);
			packageRegistry.put("http://www.eclipse.org/rw/1.1.0/GenModel", GenModelPackage.eINSTANCE);
			packageRegistry.put("http://www.eclipse.org/emf/2002/Ecore", EcorePackage.eINSTANCE);

			resourceSet.setPackageRegistry(EPackage.Registry.INSTANCE);
			resourceSet.setResourceFactoryRegistry(Resource.Factory.Registry.INSTANCE);
		}
		return resourceSet;
	}

}
