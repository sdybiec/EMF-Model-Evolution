package com.humanfactor.emf.emodel.manager.test;

import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.TrailingSegmentMetadataExtractor;
import com.humanfactor.emf.tools.identity.PackageCoordinate;

import junit.framework.TestCase;

/**
 * Read&harr;write identity agreement (§11.1 / §11.6). The framework decomposes a versioned nsURI in two
 * places: the <b>write side</b> ({@link PackageCoordinate}, in the JDK-only {@code emodel-tools-core}
 * generation layer) and the <b>read side</b> ({@link TrailingSegmentMetadataExtractor}, in the EMF runtime).
 * They must agree on where the version segment and the package-id segment are — otherwise the two sides of the
 * framework disagree about a package's identity, the "identity computed two ways that disagreed" defect §1
 * catalogues.
 *
 * <p>The two types live in different modules on purpose — the runtime is not on the generation layer's
 * classpath and vice versa — so each implements the trailing-segment convention ({@code <base>/<segment>/<version>},
 * version = last segment, packageId = second-to-last) independently. This test is the seam that pins them
 * together: a change to one that drifts from the other fails here. (The host/scheme facts are deliberately
 * <em>not</em> compared — they serve different purposes: the write side's {@code host} is the corpus grouping
 * directory, the read side's {@code schemeAndHost} is the URI authority. Identity agreement is about the
 * version and packageId, which is what §11.6 unified.)
 */
public class ReadWriteIdentityAgreementTest extends TestCase {

	private final TrailingSegmentMetadataExtractor read = new TrailingSegmentMetadataExtractor();

	private void assertAgree(String nsUri) throws Exception {
		PackageCoordinate write = PackageCoordinate.parse(nsUri);
		URI uri = URI.createURI(nsUri);
		assertEquals("version segment disagrees for " + nsUri,
				write.version().toString(), read.extractVersion(uri).toString());
		assertEquals("packageId segment disagrees for " + nsUri,
				write.segment(), read.extractPackageId(uri));
	}

	public void testGreenfieldAuthorityNsUrisAgree() throws Exception {
		// The convention shape: authority present, packageId == model name, shallow path.
		assertAgree("http://www.humanfactor.com/Library/2.4.0");
		assertAgree("http://www.humanfactor.com/Person/1.1.0");
		assertAgree("http://acme.com/Widget/1.0.0");
	}

	public void testBrownfieldAuthoritylessDeepNsUriAgrees() throws Exception {
		// The EMF library sample: authority-less (triple slash), a deep path, and a packageId
		// ('extlibrary.ecore') that is NOT the model name — the depth variance that broke fixed-offset
		// extraction. Both sides still read version=last, packageId=second-to-last, so they agree.
		assertAgree("http:///org/eclipse/emf/examples/library/extlibrary.ecore/1.0.0");
		assertAgree("http:///org/eclipse/emf/examples/library/extlibrary.ecore/2.0.0");
	}
}
