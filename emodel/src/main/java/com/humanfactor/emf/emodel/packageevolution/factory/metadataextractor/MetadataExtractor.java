package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Extracts the version-independent package identifier &mdash; and, where the
 * layout encodes them, the version and scheme+host &mdash; from a
 * version-stamped namespace URI (the inverse of {@code NamespaceURIFormatter}).
 * Two model versions of the same package share a package ID but have distinct
 * nsURIs, so the copier uses {@link #extractPackageId} to match a source class
 * to its target package; the package-evolution builders additionally use
 * {@link #extractVersion} / {@link #extractNsURISchemeAndHostName} to place a
 * scanned package on the version timeline.
 */
public abstract class MetadataExtractor {

	/**
	 * @return the package ID encoded in {@code nsURI} (e.g. {@code RML} for
	 *         {@code http://host/RML/1.4.0}).
	 */
	public abstract String extractPackageId(URI nsURI) throws EPackageEvolutionFactoryException;

	/**
	 * @return the version encoded in {@code nsURI} (e.g. {@code 1.4.0}).
	 */
	public abstract VersionIdentifier extractVersion(URI nsURI) throws EPackageEvolutionFactoryException;

	/**
	 * @return the {@code scheme://host} prefix of {@code nsURI} (e.g.
	 *         {@code http://host}).
	 */
	public abstract String extractNsURISchemeAndHostName(URI nsURI) throws EPackageEvolutionFactoryException;
}
