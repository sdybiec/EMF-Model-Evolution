package com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.eclipse.emf.common.util.URI;
import org.junit.jupiter.api.Test;

/**
 * The read-side identity (§11.6): {@link TrailingSegmentMetadataExtractor} decomposes an nsURI as
 * {@code <base>/<packageId>/<version>} by the same trailing-segment convention the write-side
 * {@code PackageCoordinate} uses — the version is the last segment, the package id the one before it. The
 * point is that it computes those per-URI, so <em>one</em> extractor handles packages at different nsURI
 * depths, the case that forced the fixed-offset extractor to be reconstructed per depth.
 */
class TrailingSegmentMetadataExtractorTest {

	private final TrailingSegmentMetadataExtractor extractor = new TrailingSegmentMetadataExtractor();

	private static URI uri(String nsUri) {
		return URI.createURI(nsUri);
	}

	@Test
	void readsVersionAndPackageIdFromAGreenfieldNsUri() throws Exception {
		URI ns = uri("http://www.humanfactor.com/Library/1.0.0");
		assertEquals("1.0.0", extractor.extractVersion(ns).toString());
		assertEquals("Library", extractor.extractPackageId(ns));
		assertEquals("http://www.humanfactor.com", extractor.extractNsURISchemeAndHostName(ns));
	}

	@Test
	void readsVersionAndPackageIdFromAnAuthoritylessBrownfieldNsUri() throws Exception {
		// The EMF EXTLibrary sample: an authority-less nsURI whose packageId segment (extlibrary.ecore) is
		// not the model name — the brownfield case behind the original re-derivation defect.
		URI ns = uri("http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0");
		assertEquals("1.0.0", extractor.extractVersion(ns).toString());
		assertEquals("extlibrary.ecore", extractor.extractPackageId(ns));
	}

	@Test
	void oneExtractorHandlesPackagesAtDifferentNsUriDepths() throws Exception {
		// This is what a fixed-offset extractor could not do: the primary package and a nested one sit at
		// different depths, but the trailing-segment reading resolves each correctly with no re-derivation.
		URI primary = uri("http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.1.0");
		URI nested = uri("http:///org/eclipse/emf/examples/library/extlibrary.ecore/person/1.0.5");

		assertEquals("2.1.0", extractor.extractVersion(primary).toString());
		assertEquals("extlibrary.ecore", extractor.extractPackageId(primary));

		assertEquals("1.0.5", extractor.extractVersion(nested).toString());
		assertEquals("person", extractor.extractPackageId(nested));
	}
}
