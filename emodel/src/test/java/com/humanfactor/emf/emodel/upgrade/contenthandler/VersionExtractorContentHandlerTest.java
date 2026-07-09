package com.humanfactor.emf.emodel.upgrade.contenthandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.junit.jupiter.api.Test;

import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Verifies each version-extractor content handler pulls the right
 * {@link VersionIdentifier} out of a resource's root element and reports it under
 * {@link VersionExtractorContentHandler#MODEL_VERSION} with
 * {@link ContentHandler.Validity#VALID}.
 */
class VersionExtractorContentHandlerTest {

	private static final URI URI_ = URI.createURI("gutenberg.library");

	private Map<String, Object> describe(VersionExtractorContentHandler handler, String xml) throws Exception {
		InputStream in = new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
		return handler.contentDescription(URI_, in, Collections.emptyMap(), new HashMap<Object, Object>());
	}

	@Test
	void versionInNamespace() throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<library:Library xmlns:library=\"http://www.humanfactor.com/Library/1.4.0\"/>";
		VersionExtractorContentHandler handler = new NamespaceVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND,
				Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$"), null, "\\d+\\.\\d+\\.\\d+");

		Map<String, Object> desc = describe(handler, xml);
		assertEquals(new VersionIdentifier("1.4.0"), desc.get(VersionExtractorContentHandler.MODEL_VERSION));
		assertEquals("http://www.humanfactor.com/Library/1.4.0",
				desc.get(VersionExtractorContentHandler.ROOT_ELEMENT_NAMESPACE));
		assertEquals(ContentHandler.Validity.VALID, desc.get(ContentHandler.VALIDITY_PROPERTY));
	}

	@Test
	void versionInSingleAttribute() throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<library:Library xmlns:library=\"http://www.humanfactor.com/Library\" version=\"0.5.0\"/>";
		VersionExtractorContentHandler handler = new SingleAttributeVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, "http://www.humanfactor.com/Library",
				null, "version");

		Map<String, Object> desc = describe(handler, xml);
		assertEquals(new VersionIdentifier("0.5.0"), desc.get(VersionExtractorContentHandler.MODEL_VERSION));
		assertEquals("http://www.humanfactor.com/Library",
				desc.get(VersionExtractorContentHandler.ROOT_ELEMENT_NAMESPACE));
		assertEquals(ContentHandler.Validity.VALID, desc.get(ContentHandler.VALIDITY_PROPERTY));
	}

	@Test
	void versionInMultipleAttributes() throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<library:Library xmlns:library=\"http://www.humanfactor.com/Library\""
				+ " version=\"0\" release=\"6\" modification=\"0\"/>";
		VersionExtractorContentHandler handler = new MultipleAttributeVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, "http://www.humanfactor.com/Library",
				null, "version", "release", "modification");

		Map<String, Object> desc = describe(handler, xml);
		assertEquals(new VersionIdentifier(0, 6, 0), desc.get(VersionExtractorContentHandler.MODEL_VERSION));
		assertEquals(ContentHandler.Validity.VALID, desc.get(ContentHandler.VALIDITY_PROPERTY));
	}

	@Test
	void versionFromTheEvolutionMapForAVersionFreeBaselineNsUri() throws Exception {
		// Strategy A: the baseline instance keeps a version-free nsURI, declared as 1.0.0.
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<foo:Foo xmlns:foo=\"http://acme.com/foo\"/>";
		Map<String, VersionIdentifier> byNsUri = new HashMap<String, VersionIdentifier>();
		byNsUri.put("http://acme.com/foo", new VersionIdentifier("1.0.0"));       // baseline, version-free
		byNsUri.put("http://acme.com/foo/2.0.0", new VersionIdentifier("2.0.0")); // a later versioned nsURI
		VersionExtractorContentHandler handler = new EvolutionVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, byNsUri, null);

		Map<String, Object> desc = describe(handler, xml);
		assertEquals(new VersionIdentifier("1.0.0"), desc.get(VersionExtractorContentHandler.MODEL_VERSION));
		assertEquals("http://acme.com/foo", desc.get(VersionExtractorContentHandler.ROOT_ELEMENT_NAMESPACE));
		assertEquals(ContentHandler.Validity.VALID, desc.get(ContentHandler.VALIDITY_PROPERTY));
	}

	@Test
	void noVersionWhenNamespaceIsNotDeclaredInTheEvolution() throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<foo:Foo xmlns:foo=\"http://acme.com/unknown\"/>";
		Map<String, VersionIdentifier> byNsUri = new HashMap<String, VersionIdentifier>();
		byNsUri.put("http://acme.com/foo", new VersionIdentifier("1.0.0"));
		VersionExtractorContentHandler handler = new EvolutionVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, byNsUri, null);

		Map<String, Object> desc = describe(handler, xml);
		assertNull(desc.get(VersionExtractorContentHandler.MODEL_VERSION));
	}

	@Test
	void noVersionWhenAttributeAbsent() throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<library:Library xmlns:library=\"http://www.humanfactor.com/Library\"/>";
		VersionExtractorContentHandler handler = new SingleAttributeVersionExtractorContentHandler(null,
				new String[] { "library" }, RootXMLContentHandlerImpl.XMI_KIND, "http://www.humanfactor.com/Library",
				null, "version");

		Map<String, Object> desc = describe(handler, xml);
		assertNull(desc.get(VersionExtractorContentHandler.MODEL_VERSION));
	}
}
