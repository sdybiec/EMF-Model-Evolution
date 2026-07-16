package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * A {@link MetadataExtractor} that reads the package ID, version, and
 * scheme+host from fixed <em>segment offsets</em> of a namespace URI. The three
 * offsets are supplied at construction so one extractor handles a family of
 * nsURI layouts, e.g.:
 *
 * <pre>
 * new URISegmentMetadataExtractor(0, 0, 1, "http")
 *   for http://www.humanfactor.com/Library/1.0.0
 *       segment(0) = "Library" (packageId), segment(1) = "1.0.0" (version)
 *
 * new URISegmentMetadataExtractor(0, 1, 2, "http")
 *   for http://org.eclipse.emf.examples.library/extlibrary/person/1.0.0
 *       segment(1) = "person" (packageId), segment(2) = "1.0.0" (version)
 * </pre>
 */
public class URISegmentMetadataExtractor extends BaseMetadataExtractor {

	private static Logger logger = LoggerFactory.getLogger(URISegmentMetadataExtractor.class);

	public static String DEFAULT_VERSION = "0.9.0";

	private int versionSegmentOffset;
	private int packageIdSegmentOffset;
	private int nsURIHostNameSegmentOffset;
	private String nsScheme;

	public URISegmentMetadataExtractor(int namespaceSchemeAndHostNameSegmentOffset, int packageIdSegmentOffset,
			int versionSegmentOffset, String nsScheme) {
		super();
		this.versionSegmentOffset = versionSegmentOffset;
		this.packageIdSegmentOffset = packageIdSegmentOffset;
		this.nsURIHostNameSegmentOffset = namespaceSchemeAndHostNameSegmentOffset;
		this.nsScheme = nsScheme;
	}

	@Override
	public VersionIdentifier extractVersion(URI fileURI) throws EPackageEvolutionFactoryException {
		VersionIdentifier versionId;
		String versionString;
		if (versionSegmentOffset < fileURI.segmentCount()) {
			versionString = fileURI.segment(versionSegmentOffset);
		} else {
			versionString = DEFAULT_VERSION;
			logger.warn("URI " + fileURI + " does not have a version at segment " + versionSegmentOffset
					+ ". Assigning default version " + versionString);
		}
		try {
			versionId = new VersionIdentifier(versionString);
		} catch (VersionException e) {
			throw new EPackageEvolutionFactoryException("Bad version string '" + versionString + "'");
		}
		return versionId;
	}

	@Override
	public String extractPackageId(URI fileURI) throws EPackageEvolutionFactoryException {
		return fileURI.segment(packageIdSegmentOffset);
	}

	@Override
	public String extractNsURISchemeAndHostName(URI fileURI) throws EPackageEvolutionFactoryException {
		return nsScheme + "://" + fileURI.host();
	}

	@Override
	public String toString() {
		return "URISegmentMetadataExtractor [versionSegmentOffset=" + versionSegmentOffset + ", packageIdSegmentOffset="
				+ packageIdSegmentOffset + ", nsURIHostNameSegmentOffset=" + nsURIHostNameSegmentOffset + ", nsScheme="
				+ nsScheme + "]";
	}
}
