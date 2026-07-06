package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;
import com.humanfactor.emf.emodel.util.ExceptionUtil;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Provides
 * 
 * @author Scott Dybiec
 * 
 */
public class DynamicEPackageEvolutionBuilder extends ModelDirectoryEPackageEvolutionBuilder {

	private static Logger logger = Logger.getLogger(DynamicEPackageEvolutionBuilder.class);

	protected String packageId;
	protected String[] ecoreFileNames;

	public DynamicEPackageEvolutionBuilder(String versionedModelsRootDirectory, String[] ecoreFileNames) {
		// Extractor assumes adherence hierarchical directory structure convention
		this(URI.createURI(versionedModelsRootDirectory), ecoreFileNames, new URISegmentMetadataExtractor(2, 3, 4,
				"http"));
	}

	public DynamicEPackageEvolutionBuilder(URI modelDirectoryURI, String[] ecoreFileNames) {
		this(modelDirectoryURI, ecoreFileNames, new URISegmentMetadataExtractor(2, 3, 4, "http"));
	}

	public DynamicEPackageEvolutionBuilder(URI modelDirectoryURI, String[] ecoreFileNames, MetadataExtractor extractor) {
		super(modelDirectoryURI, extractor);
		this.ecoreFileNames = ecoreFileNames;
	}

	@Override
	public List<URI> scanForEcoreFiles() {
		return scanForFiles(ecoreFileNames);
	}

	@Override
	public List<URI> scanForGenModelFiles() {
		return Collections.emptyList();
	}

	@Override
	public List<DynamicEPackageDescriptor> createDynamicEPackageDescriptor(URI ecoreFileURI)
			throws EPackageEvolutionFactoryException {
		List<DynamicEPackageDescriptor> descriptors = new ArrayList<DynamicEPackageDescriptor>();
		DynamicEPackageDescriptor descriptor = EModelFactory.eINSTANCE.createDynamicEPackageDescriptor();
		descriptor.setEcoreFileURI(ecoreFileURI);
		descriptor.setVersionId(extractor.extractVersion(ecoreFileURI));

		String actualNsURI = extractor.getNsURI(ecoreFileURI);
		URI composedNsURI;
		try {
			composedNsURI = nsURIformatter.formatURI(extractor.extractNsURISchemeAndHostName(ecoreFileURI),
					extractor.extractVersion(ecoreFileURI), extractor.extractPackageId(ecoreFileURI));
		} catch (VersionedEPackageException e) {
			throw new EPackageEvolutionFactoryException(e);
		}
		if (!actualNsURI.equals(composedNsURI.toString())) {
			// throw new
			// EPackageEvolutionFactoryException("Actual NS URI must be the same composed NS URI. '"
			// + actualNsURI + "' does not match '" + composedNsURI +
			// "' for ecore file URI '"
			// + ecoreFileURI.path() + "'");
			logger.warn("Actual NS URI must be the same composed NS URI. '" + actualNsURI + "' does not match '"
					+ composedNsURI + "' for ecore file URI '" + ecoreFileURI.path() + "'");
		}

		descriptor.setNsURI(actualNsURI);

		descriptors.add(descriptor);
		return descriptors;
	}

	@Override
	public List<GeneratedEPackageDescriptor> createGeneratedEPackageDecriptor(URI genModelFileURI)
			throws EPackageEvolutionFactoryException {
		return Collections.emptyList();
	}

	public void setPackageId(String packageId) {
		this.packageId = packageId;
	}

	@Override
	public String getPackageId() throws EPackageEvolutionFactoryException {
		if (packageId == null) {
			List<URI> ecoreFileURIs = scanForEcoreFiles();
			for (URI ecoreFileURI : ecoreFileURIs) {
				try {
					String onePackageId = extractor.extractPackageId(ecoreFileURI);
					if (packageId == null) {
						packageId = onePackageId;
					} else {
						if (!packageId.equals(onePackageId)) {
							throw new EPackageEvolutionFactoryException(
									"Package ID must be the same for all packages. '" + packageId
											+ "' does not match '" + onePackageId + "' in ecore file URI '"
											+ ecoreFileURI.path() + "'");
						}
					}
				} catch (EPackageEvolutionFactoryException e) {
					logger.error(ExceptionUtil.getStackTrace(e), e);
				}
			}
		}
		return packageId;
	}

	/**
	 * @param args
	 */
	public static void main(String[] args) {

		Properties props = new Properties();
		props.setProperty("log4j.rootLogger", "DEBUG, stdout");
		props.setProperty("log4j.appender.stdout", "org.apache.log4j.ConsoleAppender");
		props.setProperty("log4j.appender.stdout.layout", "org.apache.log4j.PatternLayout");
		props.setProperty("log4j.appender.stdout.layout.ConversionPattern", "%-4r [%t] %-5p %c %x - %m%n");
		props.setProperty("log4j.logger.com.humanfactor", "DEBUG");
		props.setProperty("log4j.logger.org.apache", "ERROR");

		PropertyConfigurator.configure(props);

		// String modelFileName = "library.ecore";

		EModelEvolution libraryEModelEvolution = EModelFactory.eINSTANCE.createEModelEvolution();
		EPackage.Registry registry = EPackage.Registry.INSTANCE;
		URI modelDirectoryURI = URI.createFileURI("K:/rw-workspace/com.humanfactor.emf.modelmanager/model/");
		VersionedEPackageEvolutionBuilder libraryEPackageEvolutionFactory = new DynamicEPackageEvolutionBuilder(
				modelDirectoryURI, new String[] { "library.ecore" });
		VersionedEPackageEvolutionBuilder personEPackageEvolutionFactory = new DynamicEPackageEvolutionBuilder(
				modelDirectoryURI, new String[] { "person.ecore" });
		try {
			EPackageEvolution libraryEPackageEvolution = libraryEPackageEvolutionFactory.buildEPackageEvolution();
			List<DynamicEPackageDescriptor> descriptors = libraryEPackageEvolution.getDynamicEPackageDescriptors();
			logger.debug("Found " + descriptors.size() + " model version directories.");
			for (DynamicEPackageDescriptor descriptor : descriptors) {
					VersionIdentifier versionId = descriptor.getVersionId();
					String nsURI = descriptor.getNsURI();
					registry.put(nsURI, descriptor);
					registry.getEPackage(nsURI);
					// descriptor.getEPackage();
					logger.debug("Registered version " + versionId + " as dynamic package. nsURI = " + nsURI
							+ ", packageId = " + libraryEPackageEvolution.getPackageId());
			}
			libraryEModelEvolution.getPackageEvolutions().add(libraryEPackageEvolution);

			EPackageEvolution personEPackageEvolution = personEPackageEvolutionFactory.buildEPackageEvolution();
			libraryEModelEvolution.getPackageEvolutions().add(personEPackageEvolution);

			// EModel libraryEModel = EModelFactory.eINSTANCE.createEModel();
			// libraryEModel.setRootEPackage(value);
		} catch (EPackageEvolutionFactoryException e) {
			e.printStackTrace();
		}

	}

}
