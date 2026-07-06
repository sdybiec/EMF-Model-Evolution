package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.apache.log4j.Logger;
import org.eclipse.core.runtime.Platform;
import org.eclipse.emf.common.CommonPlugin;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.BatchEPackageEvolutionBuilder;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;
import com.humanfactor.emf.emodel.util.EModelUtils;
import com.humanfactor.emf.emodel.util.ExceptionUtil;
import com.humanfactor.emf.emodel.util.URIUtil;

public abstract class ModelDirectoryEPackageEvolutionBuilder extends BatchEPackageEvolutionBuilder {

	private static Logger logger = Logger.getLogger(ModelDirectoryEPackageEvolutionBuilder.class);

	protected URI modelDirectoryURI;
	protected MetadataExtractor extractor;

	public ModelDirectoryEPackageEvolutionBuilder(URI modelDirectoryURI, MetadataExtractor extractor) {
		super();
		this.modelDirectoryURI = modelDirectoryURI;
		this.extractor = extractor;
	}

	@Override
	public List<DynamicEPackageDescriptor> buildDynamicEPackageDescriptors() throws EPackageEvolutionFactoryException {
		List<DynamicEPackageDescriptor> descriptors = new ArrayList<DynamicEPackageDescriptor>();
		List<URI> ecoreFileURIs = scanForEcoreFiles();
		logger.debug("Found " + ecoreFileURIs.size() + " ecore files.");
		for (URI ecoreFileURI : ecoreFileURIs) {
			try {
				List<DynamicEPackageDescriptor> descriptorList = createDynamicEPackageDescriptor(ecoreFileURI);
				descriptors.addAll(descriptorList);
				for (DynamicEPackageDescriptor dynamicEPackageDescriptor : descriptorList) {
					logger.debug("Registered version " + dynamicEPackageDescriptor.getVersionId() + " with ecore file "
							+ ecoreFileURI.toString());
				}

			} catch (EPackageEvolutionFactoryException e) {
				throw new EPackageEvolutionFactoryException(e.getMessage(), e);
			}
		}
		return descriptors;
	}

	public abstract List<URI> scanForEcoreFiles();

	public abstract List<DynamicEPackageDescriptor> createDynamicEPackageDescriptor(URI ecoreFileURI)
			throws EPackageEvolutionFactoryException;

	@Override
	public List<GeneratedEPackageDescriptor> buildGeneratedEPackageDescriptors()
			throws EPackageEvolutionFactoryException {
		List<GeneratedEPackageDescriptor> descriptors = new ArrayList<GeneratedEPackageDescriptor>();
		List<URI> genModelFileURIs = scanForGenModelFiles();
		logger.debug("Found " + genModelFileURIs.size() + " genmodel files.");
		for (URI genModelFileURI : genModelFileURIs) {
			try {
				List<GeneratedEPackageDescriptor> descriptorList = createGeneratedEPackageDecriptor(genModelFileURI);
				descriptors.addAll(descriptorList);
				for (GeneratedEPackageDescriptor generatedEPackageDescriptor : descriptorList) {
					logger.debug("Registered version " + generatedEPackageDescriptor.getVersionId()
							+ " with ecore file " + genModelFileURI.toFileString());
				}

			} catch (EPackageEvolutionFactoryException e) {
				throw new EPackageEvolutionFactoryException(e.getMessage(), e);
			}
		}
		return descriptors;
	}

	public abstract List<URI> scanForGenModelFiles();

	public abstract List<GeneratedEPackageDescriptor> createGeneratedEPackageDecriptor(URI genModelFileURI)
			throws EPackageEvolutionFactoryException;

	public static final boolean IS_ECLIPSE_RUNNING;
	static {
		boolean result = false;
		try {
			result = Platform.isRunning();
		} catch (Throwable exception) {
			// Assume that we aren't running.
		}
		IS_ECLIPSE_RUNNING = result;
	}

	protected List<URI> scanForFiles(String[] modelFileNames) {

		List<URI> ecoreFiles = new ArrayList<URI>();
		logger.debug("Model directory = " + modelDirectoryURI.toString());

		if (IS_ECLIPSE_RUNNING) {

			logger.debug("Eclipse is running");
			URI resolvedURI = CommonPlugin.resolve(modelDirectoryURI);
			if (resolvedURI == null) {
				logger.debug("Unable to resolve platform model directory URI: '" + modelDirectoryURI + "'");
			} else {
				logger.debug("ResolvedURI = " + resolvedURI);
			}

			String symbolicBundleName;
			if (modelDirectoryURI.isPlatformPlugin()) {
				String[] segments = modelDirectoryURI.segments();
				symbolicBundleName = segments[1];

				StringBuffer directory = new StringBuffer();
				for (int j = 2, size = modelDirectoryURI.segmentCount(); j < size; ++j) {
					directory.append(modelDirectoryURI.segment(j));
					if (j + 1 < size) { // only append another slash if there are more segments
						directory.append('/');
					}
				}

				try {
					ecoreFiles = URIUtil.findURIs(symbolicBundleName, directory.toString(), modelFileNames);
				} catch (IOException e) {
					logger.error(ExceptionUtil.getExceptionSummary(e), e);
				}
			} else {
				logger.error("Only support platform:/plugin at this time.");
			}

		} else {
			logger.debug("Eclispe is not running");
			File modelDirectory;
			if (modelDirectoryURI.isPlatform()) {
				logger.debug("Resolving model directory URI: '" + modelDirectoryURI + "'");
				URI resolvedURI = CommonPlugin.resolve(modelDirectoryURI);
				if (resolvedURI == null) {
					logger.debug("Unable to resolve platform model directory URI: '" + modelDirectoryURI + "'");
					modelDirectory = null;
				} else {
					logger.debug("ResolvedURI = " + resolvedURI);
					modelDirectory = new File(resolvedURI.toFileString());

				}
			} else {
				logger.debug("Non-platform URI '" + modelDirectoryURI.toFileString() + "' found.");
				modelDirectory = new File(modelDirectoryURI.toFileString());
			}

			logger.debug("Scanning for files in '" + modelDirectory.getAbsolutePath() + "'");

			if (modelDirectory != null) {
				if (modelDirectory.exists() && modelDirectory.isDirectory()) {
					Iterator<File> files = EModelUtils.filesInTree(modelDirectory);
					for (Iterator<File> iterator = files; iterator.hasNext();) {
						File file = iterator.next();
						for (int i = 0; i < modelFileNames.length; i++) {
							if (file.getName().equals(modelFileNames[i])) {
								logger.debug("Model file path " + file.getAbsolutePath());
								URI ecoreFileURI = URI.createFileURI(file.getAbsolutePath());
								ecoreFiles.add(ecoreFileURI);
							}
						}
					}
				}
			}
		}
		return ecoreFiles;
	}

	protected URI formatNsURI(URI ecoreURI) throws VersionedEPackageException, EPackageEvolutionFactoryException {
		URI formattedURI = nsURIformatter.formatURI(extractor.extractNsURISchemeAndHostName(ecoreURI),
				extractor.extractVersion(ecoreURI), extractor.extractPackageId(ecoreURI));
		return formattedURI;
	}

	/**
	 * @param args
	 */
	public static void main(String[] args) {
		// TODO Auto-generated method stub

	}

	public MetadataExtractor getExtractor() {
		return extractor;
	}

	public void setExtractor(MetadataExtractor extractor) {
		this.extractor = extractor;
	}

}
