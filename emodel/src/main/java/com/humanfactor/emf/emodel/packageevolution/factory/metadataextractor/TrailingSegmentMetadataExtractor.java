package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * A {@link MetadataExtractor} that reads the version, package id, and scheme+host from a namespace URI by
 * the framework's standard <em>trailing-segment</em> convention — the version is the <b>last</b> path
 * segment, the package id the one <b>before</b> it — computed per-URI rather than from fixed segment
 * offsets. This is the read-side twin of the write-side identity scheme ({@code PackageCoordinate}, see
 * {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §4.2 / §11.6): both decompose an nsURI as
 * {@code <base>/<segment>/<version>} the same way, so the read and write sides can no longer disagree about
 * where the version segment is.
 *
 * <p>Because the offsets are relative to the <em>end</em> of each URI, a single extractor handles a model
 * whose packages sit at different nsURI depths — e.g. a primary package at {@code .../extlibrary.ecore/1.0.0}
 * and a nested package one segment deeper. That variable-depth case is exactly what broke the fixed-offset
 * {@link URISegmentMetadataExtractor} (whose {@code (host, packageId, version)} offsets are absolute, so an
 * extractor derived from one sample nsURI mis-reads a URI of a different depth — the "identity computed two
 * ways that disagreed" defect §1 catalogues). The fixed-offset extractor remains for the legacy directory
 * builders that scan a known, uniform layout; the plugin.xml scan uses this one.
 */
public class TrailingSegmentMetadataExtractor extends BaseMetadataExtractor {

	/** The version assigned when an nsURI carries no version segment at all (a degenerate, version-free URI). */
	public static final String DEFAULT_VERSION = "0.9.0";

	@Override
	public VersionIdentifier extractVersion(URI uri) throws EPackageEvolutionFactoryException {
		String versionString = segmentFromEnd(uri, 1); // the last segment is the version
		if (versionString == null) {
			versionString = DEFAULT_VERSION;
		}
		try {
			return new VersionIdentifier(versionString);
		} catch (VersionException e) {
			throw new EPackageEvolutionFactoryException("Bad version string '" + versionString + "'");
		}
	}

	@Override
	public String extractPackageId(URI uri) throws EPackageEvolutionFactoryException {
		String packageId = segmentFromEnd(uri, 2); // the segment before the version is the package id
		if (packageId == null) {
			throw new EPackageEvolutionFactoryException("nsURI '" + uri
					+ "' has no package-id segment (expected the '<base>/<packageId>/<version>' layout)");
		}
		return packageId;
	}

	@Override
	public String extractNsURISchemeAndHostName(URI uri) throws EPackageEvolutionFactoryException {
		return uri.scheme() + "://" + uri.host();
	}

	/** The path segment {@code fromEnd} places before the end (1 = last, 2 = second-to-last), or {@code null} if absent. */
	private static String segmentFromEnd(URI uri, int fromEnd) {
		int index = uri.segmentCount() - fromEnd;
		return index >= 0 ? uri.segment(index) : null;
	}

	@Override
	public String toString() {
		return "TrailingSegmentMetadataExtractor[version=last segment, packageId=second-to-last]";
	}
}
