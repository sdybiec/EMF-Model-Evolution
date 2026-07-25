package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * A {@link MetadataExtractor} that declares an explicit baseline version for one <em>version-free</em>
 * nsURI, delegating everything else to a wrapped extractor. This is the build-side affordance a
 * brown-field <b>Strategy A</b> baseline needs: an existing model keeps its original, version-free
 * nsURI (e.g. {@code http://acme.com/foo}) yet must still be a versioned {@code EModel} in the
 * evolution — because every EModel carries a version even when its nsURI does not encode one.
 *
 * <p>Only {@link #extractVersion(URI)} is special-cased, and only for the declared living nsURI: it
 * returns the baseline (e.g. {@code 1.0.0}) instead of the segment-derived version the delegate would
 * (mis)read from a namespace that has no version segment. Package-id, scheme/host, and nsURI resolution
 * always defer to the delegate, so the version-free tip keeps its own identity and every
 * <em>versioned</em> nsURI (the frozen corpus {@code freeze-and-bump} adds later) is handled exactly as
 * before. Pairs at runtime with {@code EvolutionVersionExtractorContentHandler}, which the built
 * evolution populates from each EModel's declared version.
 */
public class BaselineMetadataExtractor extends BaseMetadataExtractor {

	private final MetadataExtractor delegate;
	private final String livingNsUri;
	private final VersionIdentifier baselineVersion;

	/**
	 * @param delegate        the extractor handling every nsURI other than the living one (typically a
	 *                        {@link URISegmentMetadataExtractor} for the versioned corpus).
	 * @param livingNsUri     the version-free nsURI of the living tip to declare a baseline for.
	 * @param baselineVersion the version literal (e.g. {@code 1.0.0}) the living tip is declared as.
	 * @throws VersionException if {@code baselineVersion} is not a valid version literal.
	 */
	public BaselineMetadataExtractor(MetadataExtractor delegate, String livingNsUri, String baselineVersion)
			throws VersionException {
		this.delegate = delegate;
		this.livingNsUri = strip(livingNsUri);
		this.baselineVersion = new VersionIdentifier(baselineVersion);
	}

	private static String strip(String nsUri) {
		if (nsUri == null) {
			return null;
		}
		return nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
	}

	private boolean isLiving(URI uri) {
		return uri != null && livingNsUri != null && livingNsUri.equals(strip(uri.toString()));
	}

	@Override
	public VersionIdentifier extractVersion(URI uri) throws EPackageEvolutionFactoryException {
		return isLiving(uri) ? baselineVersion : delegate.extractVersion(uri);
	}

	@Override
	public String extractPackageId(URI uri) throws EPackageEvolutionFactoryException {
		return delegate.extractPackageId(uri);
	}

	@Override
	public String extractNsURISchemeAndHostName(URI uri) throws EPackageEvolutionFactoryException {
		return delegate.extractNsURISchemeAndHostName(uri);
	}
}
