package com.humanfactor.emf.emodel.packageevolution.factory.directory;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

	private static Logger logger = LoggerFactory.getLogger(ModelDirectoryEPackageEvolutionBuilder.class);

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

	/**
	 * Finds the files named {@code modelFileNames} under the model directory, recursively. The directory may be:
	 * <ul>
	 * <li>a folder in an installed bundle, named by a URL into it, as {@code Bundle.getEntry} gives
	 * ({@code bundleentry:}, {@code bundleresource:}, or Felix's {@code bundle:}), in any OSGi framework (since
	 * 1.3.0);</li>
	 * <li>a {@code platform:/plugin} folder of an installed bundle, read through the bundle when Eclipse is
	 * running;</li>
	 * <li>any directory on the file system: a {@code file:} URI, a relative path, or a {@code platform:} URI that
	 * {@link CommonPlugin#resolve(URI)} maps to one, such as a {@code platform:/resource} folder in the workspace.</li>
	 * </ul>
	 * A directory that is none of these is reported and gives no files.
	 */
	protected List<URI> scanForFiles(String[] modelFileNames) {
		return scanForFiles(modelFileNames, IS_ECLIPSE_RUNNING);
	}

	/** As {@link #scanForFiles(String[])}, with whether Eclipse is running given rather than detected. */
	List<URI> scanForFiles(String[] modelFileNames, boolean eclipseRunning) {
		logger.debug("Model directory = " + modelDirectoryURI);
		if (URIUtil.isBundleURL(modelDirectoryURI)) {
			try {
				return URIUtil.findURIs(modelDirectoryURI, modelFileNames);
			} catch (IOException e) {
				logger.error("Cannot scan the model directory '" + modelDirectoryURI + "': " + e.getMessage());
				return new ArrayList<URI>();
			}
		}
		if (eclipseRunning && modelDirectoryURI.isPlatformPlugin()) {
			return scanBundle(modelFileNames);
		}
		File modelDirectory = toDirectory(modelDirectoryURI);
		if (modelDirectory == null || !modelDirectory.isDirectory()) {
			logger.error("Cannot scan the model directory '" + modelDirectoryURI + "': it is "
					+ (modelDirectory == null ? "not a directory on the file system" : "missing (" + modelDirectory + ")")
					+ (eclipseRunning ? ", nor a platform:/plugin folder of an installed bundle" : "")
					+ ". Give a file: URI, a platform:/resource or platform:/plugin URI, a URL into a bundle"
					+ " (bundleentry:), or list the model files.");
			return new ArrayList<URI>();
		}
		logger.debug("Scanning for files in '" + modelDirectory.getAbsolutePath() + "'");
		List<URI> files = new ArrayList<URI>();
		for (Iterator<File> iterator = EModelUtils.filesInTree(modelDirectory); iterator.hasNext();) {
			File file = iterator.next();
			for (String modelFileName : modelFileNames) {
				if (file.getName().equals(modelFileName)) {
					logger.debug("Model file path " + file.getAbsolutePath());
					files.add(URI.createFileURI(file.getAbsolutePath()));
				}
			}
		}
		return files;
	}

	/**
	 * The directory on the file system that {@code uri} names: itself for a {@code file:} URI or a relative path,
	 * or what {@link CommonPlugin#resolve(URI)} maps any other URI to, if that is a file. {@code null} if neither.
	 */
	static File toDirectory(URI uri) {
		URI resolved = uri.isFile() ? uri : CommonPlugin.resolve(uri);
		if (resolved == null || !resolved.isFile()) {
			return null;
		}
		String path = resolved.toFileString();
		return path == null ? null : new File(path);
	}

	/** The files in a {@code platform:/plugin} folder, read through its bundle in a running Eclipse. */
	private List<URI> scanBundle(String[] modelFileNames) {
		String symbolicBundleName = modelDirectoryURI.segment(1);
		StringBuilder directory = new StringBuilder();
		for (int j = 2, size = modelDirectoryURI.segmentCount(); j < size; ++j) {
			directory.append(modelDirectoryURI.segment(j));
			if (j + 1 < size) {
				directory.append('/');
			}
		}
		try {
			return URIUtil.findURIs(symbolicBundleName, directory.toString(), modelFileNames);
		} catch (IOException e) {
			logger.error(ExceptionUtil.getExceptionSummary(e), e);
			return new ArrayList<URI>();
		}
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
