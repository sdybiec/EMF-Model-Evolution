package com.humanfactor.emf.emodel.util;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import org.eclipse.core.runtime.Platform;
import org.eclipse.emf.common.util.URI;
import org.osgi.framework.Bundle;

import com.humanfactor.emf.emodel.impl.OptionalDependencies;

/**
 * Locates model files inside an installed Eclipse bundle. Only used on the
 * Eclipse code path of the directory-scanning builders (the standalone path
 * walks the filesystem via {@link EModelUtils#filesInTree(java.io.File)}).
 */
public class URIUtil {

	private URIUtil() {
	}

	/**
	 * Finds, within the given bundle and directory, every file whose name matches
	 * one of {@code modelFileNames} (searched recursively), returning each as a
	 * {@code platform:/plugin} URI.
	 *
	 * @param symbolicBundleName the bundle to search.
	 * @param directory          the directory within the bundle to search under.
	 * @param modelFileNames     the file names to match.
	 * @return the matching files as URIs.
	 * @throws IOException if the bundle cannot be found.
	 */
	public static List<URI> findURIs(String symbolicBundleName, String directory, String[] modelFileNames)
			throws IOException {
		if (!OptionalDependencies.isOsgiFrameworkAvailable()) {
			throw new IOException(OptionalDependencies.osgiFrameworkMissing("Finding models in bundle '"
					+ symbolicBundleName + "'"));
		}
		List<URI> uris = new ArrayList<URI>();
		Bundle bundle = Platform.getBundle(symbolicBundleName);
		if (bundle == null) {
			throw new IOException("Could not find bundle '" + symbolicBundleName + "'");
		}
		String searchDirectory = (directory == null || directory.length() == 0) ? "/" : directory;
		for (String modelFileName : modelFileNames) {
			Enumeration<URL> entries = bundle.findEntries(searchDirectory, modelFileName, true);
			if (entries != null) {
				while (entries.hasMoreElements()) {
					URL entry = entries.nextElement();
					uris.add(URI.createURI(entry.toString()));
				}
			}
		}
		return uris;
	}
}
