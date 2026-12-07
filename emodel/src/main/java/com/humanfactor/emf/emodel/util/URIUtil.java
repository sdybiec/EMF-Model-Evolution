package com.humanfactor.emf.emodel.util;

import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import org.eclipse.core.runtime.Platform;
import org.eclipse.emf.common.util.URI;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;

import com.humanfactor.emf.emodel.impl.OptionalDependencies;

/**
 * Locates model files inside an installed bundle: by its symbolic name in a running Eclipse, or, in any OSGi
 * framework, by a URL into it ({@code bundleentry:}, {@code bundleresource:} or {@code bundle:}). Used by the
 * directory-scanning builders for a model directory inside a bundle; a directory on the file system is walked with
 * {@link EModelUtils#filesInTree(java.io.File)}.
 */
public class URIUtil {

	private URIUtil() {
	}

	/**
	 * Finds, within the given bundle and directory, every file whose name matches
	 * one of {@code modelFileNames} (searched recursively), returning each as the
	 * bundle's URL for it ({@code bundleentry:} in Equinox).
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

	/** The schemes of URLs into a bundle: Equinox's entry and resource URLs, and Felix's. */
	private static final List<String> BUNDLE_SCHEMES = List.of("bundleentry", "bundleresource", "bundle");

	/**
	 * Whether {@code uri} is a URL into an installed bundle, as {@code Bundle.getEntry} and a bundle's class loader
	 * give them: {@code bundleentry:} or {@code bundleresource:} in Equinox, {@code bundle:} in Felix.
	 *
	 * @since 1.3.0
	 */
	public static boolean isBundleURL(URI uri) {
		return uri != null && uri.scheme() != null && BUNDLE_SCHEMES.contains(uri.scheme().toLowerCase());
	}

	/**
	 * Finds, under the directory {@code directory} names inside a bundle (a URL {@link #isBundleURL} accepts), every
	 * file named one of {@code modelFileNames}, recursively, in the bundle and its fragments, and returns each as the
	 * bundle's URL for it. Works in any OSGi framework, with or without Eclipse: the bundle is found by the ID the
	 * URL's host starts with.
	 *
	 * @throws IOException if there is no OSGi framework, Cambium's bundle has no context to look the bundle up with
	 *                     (it is not started), or no bundle has that ID
	 * @since 1.3.0
	 */
	public static List<URI> findURIs(URI directory, String[] modelFileNames) throws IOException {
		if (!OptionalDependencies.isOsgiFrameworkAvailable()) {
			throw new IOException(OptionalDependencies.osgiFrameworkMissing("Finding models in '" + directory + "'"));
		}
		Bundle bundle = Bundles.of(directory);
		String path = directory.path() == null || directory.path().isEmpty() ? "/" : directory.path();
		List<URI> uris = new ArrayList<URI>();
		for (String modelFileName : modelFileNames) {
			Enumeration<URL> entries = bundle.findEntries(path, modelFileName, true);
			if (entries != null) {
				while (entries.hasMoreElements()) {
					uris.add(URI.createURI(entries.nextElement().toString()));
				}
			}
		}
		return uris;
	}

	/** Bundle lookups, in a class of their own so that nothing of OSGi loads without a framework. */
	private static final class Bundles {

		/** The bundle a URL into it names: its host is the bundle's ID, then a dot and what the framework adds. */
		static Bundle of(URI url) throws IOException {
			String host = url.host();
			int dot = host == null ? -1 : host.indexOf('.');
			long id;
			try {
				id = Long.parseLong(dot < 0 ? String.valueOf(host) : host.substring(0, dot));
			} catch (NumberFormatException e) {
				throw new IOException("'" + url + "' names no bundle: its host is not a bundle ID");
			}
			BundleContext context = context();
			if (context == null) {
				throw new IOException("Cannot look up the bundle '" + url + "' is in: Cambium's bundle, "
						+ FrameworkUtil.getBundle(URIUtil.class) + ", is not started");
			}
			Bundle bundle = context.getBundle(id);
			if (bundle == null) {
				throw new IOException("'" + url + "' names the bundle " + id + ", which is not installed");
			}
			return bundle;
		}

		/** A context to look bundles up with: Cambium's own, or, if it is not started, EMF's. */
		private static BundleContext context() {
			for (Class<?> type : new Class<?>[] { URIUtil.class, URI.class }) {
				Bundle bundle = FrameworkUtil.getBundle(type);
				BundleContext context = bundle == null ? null : bundle.getBundleContext();
				if (context != null) {
					return context;
				}
			}
			return null;
		}
	}
}
