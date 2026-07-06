package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

/**
 * Extracts the version-independent package identifier from a version-stamped
 * namespace URI &mdash; the inverse of {@code NamespaceURIFormatter}. Two model
 * versions of the same package share a package ID but have distinct nsURIs, so
 * the copier uses this to match a source class to its target package.
 */
public abstract class MetadataExtractor {

	/**
	 * @return the package ID encoded in {@code nsURI} (e.g. {@code RML} for
	 *         {@code http://host/RML/1.4.0}).
	 */
	public abstract String extractPackageId(URI nsURI) throws EPackageEvolutionFactoryException;
}
