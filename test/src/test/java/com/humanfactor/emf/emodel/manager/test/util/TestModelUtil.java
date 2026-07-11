/**
 * <copyright>
 *
 * Copyright (c) 2007 IBM Corporation and others.
 * All rights reserved.   This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 * 
 * Contributors: 
 *   IBM - Initial API and implementation
 *
 * </copyright>
 *
 * $Id: TestUtil.java,v 1.1 2010/11/21 21:19:54 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.manager.test.util;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.Platform;
import org.eclipse.emf.common.EMFPlugin;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.osgi.framework.Bundle;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.epackage.util.ModelUtils;
import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;
import com.humanfactor.emf.emodel.evolutionbuilder.IEvolutionBuilder;
import com.humanfactor.emf.emodel.manager.test.ScanningLibraryEvolutionBuilder;
import com.humanfactor.emf.emodel.manager.test.RegistryEvolutionBuilder;
import com.humanfactor.emf.emodel.manager.test.model.plugin.EModelManagerTestModelPlugin;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.util.EModelEvolutionUtil;
import com.humanfactor.emf.emodel.test.model.library.LibraryPackage;
import com.humanfactor.emf.emodel.util.EModelResourceFactoryImpl;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

public class TestModelUtil {

	private static Logger logger = Logger.getLogger(TestModelUtil.class);

	private static final String PLUGIN_ID = "com.humanfactor.emf.emodel.test.model";
	private static final String CLASS_FILE = "com/humanfactor/emf/emodel/manager/test/model/data/CarTalkPersonFactory.class";

	public static String instanceFileName = "gutenberg.library";
	public static String diffFileName = "library.emfdiff";

	public TestModelUtil() {
	}

	public static URL getResource(ClassLoader loader, String name) {
		if (loader == null) {
			return ClassLoader.getSystemResource(name);
		} else {
			return loader.getResource(name);
		}
	}

	public static String getTestCommonDirectory() {
		// Standalone/Maven layout override: the model corpus is served from a plain
		// directory (the test.model module resources) rather than an installed Eclipse
		// plugin directory. Surefire sets this to the directory that contains 'model/'.
		String commonDir = System.getProperty("emodel.test.model.dir");
		if (commonDir != null && commonDir.trim().length() > 0) {
			return commonDir;
		}

		if (EMFPlugin.IS_ECLIPSE_RUNNING) {
			try {
				return new File(FileLocator
						.toFileURL(EModelManagerTestModelPlugin.getPlugin().getBundle().getEntry("/")).getFile())
								.toString();
			} catch (Throwable t) {
				// Ignore
			}
		}

		URL url = ClassLoader.getSystemResource(CLASS_FILE);
		if (url != null) {
			URI uri = URI.createURI(url.toString());
			if (uri.isArchive()) {
				// Returns the inner URI
				String authority = uri.authority();

				// Removing the !
				authority = authority.substring(0, authority.length() - 1);

				uri = URI.createURI(authority);
			}

			if (uri.isFile()) {
				File parentDir = new File(uri.toFileString()).getParentFile();
				while (parentDir != null && parentDir.isDirectory()) {
					String name = parentDir.getName();
					if (name.equals(PLUGIN_ID) || name.startsWith(PLUGIN_ID + "_")) {
						return parentDir.getAbsolutePath();
					}
					parentDir = parentDir.getParentFile();
				}
			}
		}
		throw new RuntimeException("Unable to compute the " + PLUGIN_ID + " directory");
	}

	public static File findModelDirectory() {
		File modelDirectory = null;
		File commonDirectory = new File(getTestCommonDirectory());

		if (commonDirectory.exists() && commonDirectory.isDirectory()) {
			final File[] commonFiles = commonDirectory.listFiles();
			for (File aFile : commonFiles) {
				if (aFile.isDirectory() && aFile.getName().equals("model")) {
					modelDirectory = aFile;
					break;
				}
			}
		}
		return modelDirectory;
	}

	public static File findEPackageDirectory(String host, String packageId) {
		File ePackageDirectory;
		File modelDirectory = findModelDirectory();
		String ePackageDirectoryName = modelDirectory.getAbsolutePath() + File.separator + host + File.separator
				+ packageId;
		ePackageDirectory = new File(ePackageDirectoryName);
		if (!ePackageDirectory.exists()) {
			ePackageDirectory = null;
			logger.error("No EPackage directory: " + ePackageDirectoryName);
		} else {
			logger.debug("Found EPackage directory: " + ePackageDirectoryName);
		}
		return ePackageDirectory;
	}

	/**
	 * Find the directory containing the version of the ecore model.
	 * 
	 * Models are stored in a two-level directory structure. The subdirectory
	 * 'model' holds all versions of the models. E.g. 'model/1.2.1/library.ecore'
	 * 
	 * @param versionId
	 * @return
	 */
	public static File findModelVersionDirectory(String host, String packageId, VersionIdentifier versionId)
			throws VersionException {
		File modelVersionDirectory = null;

		File modelDirectory = findEPackageDirectory(host, packageId);
		if (modelDirectory != null) {

			if (modelDirectory.exists() && modelDirectory.isDirectory()) {
				final File[] modelVersionFiles = modelDirectory.listFiles();
				for (File aFile : modelVersionFiles) {
					if (aFile.isDirectory()) {
						// Expect the directory name to be a valid version
						// identifier
						VersionIdentifier vid = new VersionIdentifier(aFile.getName());
						if (vid.equals(versionId)) {
							modelVersionDirectory = aFile;
							break;
						}
					}
				}
			}
		}
		return modelVersionDirectory;
	}

	public static EPackage loadTestLibraryEcoreModel(VersionIdentifier versionIdentifier, String fileName)
			throws IOException, VersionException {
		return loadTestEcoreModel("www.humanfactor.com", "Library", versionIdentifier, fileName);
	}

	public static EPackage loadTestEcoreModel(String host, String packageId, VersionIdentifier versionIdentifier,
			String fileName) throws IOException, VersionException {
		File modelVersionDirectory = findModelVersionDirectory(host, packageId, versionIdentifier);
		String filePath = modelVersionDirectory.getPath() + File.separator + fileName;
		File modelFile = new File(filePath);
		ResourceSet resourceSet = new ResourceSetImpl();
		if (!EMFPlugin.IS_ECLIPSE_RUNNING) {
			resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore",
					new EcoreResourceFactoryImpl());
			resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap()
					.put(Resource.Factory.Registry.DEFAULT_EXTENSION, new XMIResourceFactoryImpl());
		}

		EPackage ePackage = (EPackage) ModelUtils.load(modelFile, resourceSet);

		return ePackage;
	}

	/**
	 * Called from setup, this method allows retrieval of references to the files
	 * corresponding to the non-regression models.
	 * 
	 * @param folder
	 *            Folder in which model files are to be found.
	 */
	public static Map<VersionIdentifier, File> scanForVersionedModels() {
		Map<VersionIdentifier, File> modelVersionDirectories = new HashMap<VersionIdentifier, File>();
		File modelDirectory = TestModelUtil.findModelDirectory();

		if (modelDirectory != null) {

			if (modelDirectory.exists() && modelDirectory.isDirectory()) {
				final File[] modelVersionFiles = modelDirectory.listFiles();
				for (File aFile : modelVersionFiles) {
					if (aFile.isDirectory()) {
						// Expect the directory name to be a valid version
						// identifier
						try {
							VersionIdentifier vid = new VersionIdentifier(aFile.getName().trim());
							modelVersionDirectories.put(vid, aFile);
						} catch (VersionException e) {
							// Not a valid version
							e.printStackTrace();
						}
					}
				}
			}
		}
		return modelVersionDirectories;
	}

	public static String getPluginDirectory(String pluginID) {
		try {
			if (EMFPlugin.IS_ECLIPSE_RUNNING) {
				Bundle bundle = Platform.getBundle(pluginID);
				if (bundle != null) {
					File file = new File(FileLocator.toFileURL(bundle.getEntry("/")).getFile());
					if (file.isDirectory()) {
						return file.getAbsolutePath();
					}
				}
			}
		} catch (Throwable t) {
			// Ignore
		}

		File pluginsDirectory = new File(getTestCommonDirectory()).getParentFile();
		File[] plugins = pluginsDirectory.listFiles();
		for (int i = 0, maxi = plugins.length; i < maxi; i++) {
			if (plugins[i].isDirectory()) {
				String name = plugins[i].getName();
				if (name.equals(pluginID) || name.startsWith(pluginID + "_")) {
					return plugins[i].getAbsolutePath();
				}
			}
		}
		return null;
	}

	public static boolean areEqual(List<?> list1, List<?> list2) {
		if (list1 == null)
			return list2 == null;
		if (list2 == null)
			return false;

		int size = list1.size();
		if (size != list2.size()) {
			return false;
		}

		for (int i = 0; i < size; i++) {
			if (list1.get(i) != list2.get(i)) {
				if (list1.get(i) == null || list2.get(i) == null) {
					return false;
				} else if (!list1.get(i).equals(list2.get(i))) {
					return false;
				}
			}
		}

		return true;
	}

	public static String readFile(File file, boolean useSystemLineSeparator) {
		StringBuffer stringBuffer = new StringBuffer();
		try {
			BufferedReader in = new BufferedReader(new FileReader(file));
			try {
				int size = 0;
				char[] buff = new char[512];
				while ((size = in.read(buff)) >= 0) {
					stringBuffer.append(buff, 0, size);
				}
			} finally {
				in.close();
			}
		} catch (IOException exception) {
			throw new RuntimeException(exception);
		}

		int length = stringBuffer.length();
		if (length > 0) {
			String nl = useSystemLineSeparator ? System.getProperties().getProperty("line.separator") : "\n";
			return stringBuffer.toString().replaceAll("\\r\\n", "\n").replaceAll("[\\n|\\r]", nl);
		}
		return stringBuffer.toString();
	}

	public static void delete(File file) {
		if (file.isDirectory()) {
			File[] children = file.listFiles();
			for (int i = 0, maxi = children.length; i < maxi; i++) {
				delete(children[i]);
			}
		}

		if (file.exists()) {
			file.delete();
		}
	}

	public static URI getTestLibraryInstanceURI(VersionIdentifier versionId)
			throws EPackageEvolutionFactoryException, VersionException {
		return getTestModelInstanceURI("www.humanfactor.com", "Library", versionId);
	}

	public static URI getTestModelInstanceURI(String host, String packageId, VersionIdentifier versionId)
			throws EPackageEvolutionFactoryException, VersionException {
		File modelVersionDirectory = TestModelUtil.findModelVersionDirectory(host, packageId, versionId);
		URI modelInstanceURI;
		if (modelVersionDirectory != null) {
			modelInstanceURI = URI.createFileURI(modelVersionDirectory + File.separator + instanceFileName);
		} else {
			throw new VersionException("Unable to find model version directory for packageId = '" + packageId
					+ "' and version '" + versionId + "'");
		}
		return modelInstanceURI;
	}

	public static EModelEvolution libraryEvolution;

	public static EModelEvolution getLibraryEModelEvolution() throws ModelEvolutionException, IOException {
		if (libraryEvolution == null) {
			libraryEvolution = createLibraryEModelEvolution();
		}
		return libraryEvolution;
	}

	public static EModelEvolution createLibraryEModelEvolution() throws ModelEvolutionException, IOException {
		IEvolutionBuilder evolutionBuilder;
		if (EMFPlugin.IS_ECLIPSE_RUNNING) {
			evolutionBuilder = new RegistryEvolutionBuilder(LibraryPackage.eINSTANCE.getNsURI());
		} else {
			evolutionBuilder = new ScanningLibraryEvolutionBuilder();
		}
		EModelEvolutionBuilderFactory factory = new EModelEvolutionBuilderFactory(evolutionBuilder);
		EModelEvolution eModelEvolution = factory.createEModelEvolution();
		saveEModelEvolution(eModelEvolution);
		return eModelEvolution;
	}

	public static OptionKey findOptionKey(EModelEvolution eModelEvolution, String name) {
		OptionKey key = null;
		List<OptionKey> keys = eModelEvolution.getOptionKeys();
		for (OptionKey optionKey : keys) {
			if (optionKey.getName().equals(name)) {
				key = optionKey;
				break;
			}
		}
		return key;
	}

	public static void main(String[] args) throws Exception {
		System.out.println("Common directory = " + getTestCommonDirectory());
		EPackage ePackage = loadTestEcoreModel("www.humanfactor.com", "Library", new VersionIdentifier(1, 0, 0),
				"library.ecore");
	}

	public static void saveEModelEvolution(EModelEvolution evolution) throws IOException {
		// Emit portable platform:/plugin URIs so the committed library.evolution resolves on any
		// machine — a live, scanned evolution otherwise carries machine-specific
		// archive:file:/…/.m2/… descriptor URIs. This is the same re-emit the generated runtime
		// facade's writeEvolutionResource(...) performs after add-version / freeze-and-bump.
		EModelEvolutionUtil.savePortableEModelEvolution(evolution, "library.evolution");
		logger.debug("Saved portable emodel 'library.evolution'");
	}
}
