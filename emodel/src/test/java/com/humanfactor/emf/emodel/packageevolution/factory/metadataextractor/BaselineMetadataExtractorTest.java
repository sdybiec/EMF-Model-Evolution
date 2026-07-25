package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.emf.common.util.URI;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * {@link BaselineMetadataExtractor} declares a baseline version for one version-free nsURI (the
 * Strategy A living tip) and delegates everything else.
 */
class BaselineMetadataExtractorTest {

	private static final String LIVING = "http://acme.com/foo"; // version-free
	private static final String V2 = "http://acme.com/foo/2.0.0"; // a later, versioned corpus entry

	/** A delegate that reads the version from the last nsURI segment, and echoes a fixed packageId/host. */
	private static MetadataExtractor delegate() {
		return new MetadataExtractor() {
			public VersionIdentifier extractVersion(URI uri) throws EPackageEvolutionFactoryException {
				String s = uri.toString();
				try {
					return new VersionIdentifier(s.substring(s.lastIndexOf('/') + 1));
				} catch (Exception e) {
					throw new EPackageEvolutionFactoryException("no version segment in " + s);
				}
			}

			public String extractPackageId(URI uri) {
				return "foo";
			}

			public String extractNsURISchemeAndHostName(URI uri) {
				return "http://acme.com";
			}

			public String getNsURI(URI uri) {
				return uri.toString();
			}
		};
	}

	@Test
	void declaresBaselineForTheLivingNsUri() throws Exception {
		BaselineMetadataExtractor extractor = new BaselineMetadataExtractor(delegate(), LIVING, "1.0.0");
		assertEquals(new VersionIdentifier("1.0.0"), extractor.extractVersion(URI.createURI(LIVING)));
		// A trailing slash on the incoming nsURI still matches the declared living one.
		assertEquals(new VersionIdentifier("1.0.0"), extractor.extractVersion(URI.createURI(LIVING + "/")));
	}

	@Test
	void delegatesVersionForEveryOtherNsUri() throws Exception {
		BaselineMetadataExtractor extractor = new BaselineMetadataExtractor(delegate(), LIVING, "1.0.0");
		assertEquals(new VersionIdentifier("2.0.0"), extractor.extractVersion(URI.createURI(V2)));
	}

	@Test
	void packageIdAndHostAlwaysDelegate() throws Exception {
		BaselineMetadataExtractor extractor = new BaselineMetadataExtractor(delegate(), LIVING, "1.0.0");
		assertEquals("foo", extractor.extractPackageId(URI.createURI(LIVING)));
		assertEquals("http://acme.com", extractor.extractNsURISchemeAndHostName(URI.createURI(LIVING)));
	}
}
