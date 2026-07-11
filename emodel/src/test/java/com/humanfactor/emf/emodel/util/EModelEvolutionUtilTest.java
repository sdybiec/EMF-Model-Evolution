package com.humanfactor.emf.emodel.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.eclipse.emf.common.util.URI;
import org.junit.jupiter.api.Test;

/**
 * {@link EModelEvolutionUtil#toPortableURI(URI, String)} — the URI-rewrite behind the portable
 * re-emit of a {@code <model>.evolution} resource.
 */
class EModelEvolutionUtilTest {

	private static final String PROJECT = "com.acme.model";

	@Test
	void rewritesAJarArchiveUriToPlatformPlugin() {
		URI in = URI.createURI("archive:file:/home/scott/.m2/repository/com/acme/model-1.0.0.jar!/model/foo/1.0.0/foo.ecore");
		assertEquals("platform:/plugin/com.acme.model/model/foo/1.0.0/foo.ecore",
				EModelEvolutionUtil.toPortableURI(in, PROJECT).toString());
	}

	@Test
	void rewritesAnExplodedFileUriByItsModelTail() {
		URI in = URI.createURI("file:/home/scott/git/proj/target/classes/model/foo/1.0.0/foo.ecore");
		assertEquals("platform:/plugin/com.acme.model/model/foo/1.0.0/foo.ecore",
				EModelEvolutionUtil.toPortableURI(in, PROJECT).toString());
	}

	@Test
	void leavesAnAlreadyPortablePlatformUriUntouched() {
		URI in = URI.createURI("platform:/plugin/com.acme.model/model/library.genmodel");
		assertSame(in, EModelEvolutionUtil.toPortableURI(in, PROJECT));
	}

	@Test
	void leavesAnUnrecognizedUriUntouched() {
		URI in = URI.createURI("http://example.com/whatever");
		assertSame(in, EModelEvolutionUtil.toPortableURI(in, PROJECT));
	}

	@Test
	void fallsBackToAProjectRelativeUriWhenProjectNameIsMissing() {
		URI in = URI.createURI("archive:file:/x/y.jar!/model/foo/1.0.0/foo.ecore");
		assertEquals("model/foo/1.0.0/foo.ecore", EModelEvolutionUtil.toPortableURI(in, null).toString());
		assertEquals("model/foo/1.0.0/foo.ecore", EModelEvolutionUtil.toPortableURI(in, "  ").toString());
	}

	@Test
	void nullUriIsNull() {
		assertNull(EModelEvolutionUtil.toPortableURI(null, PROJECT));
	}
}
