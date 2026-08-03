package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import javax.xml.parsers.SAXParser;

import org.eclipse.emf.ecore.xmi.XMLResource;
import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Verifies the XXE / entity-expansion hardening: a malicious {@code <!DOCTYPE>}/entity payload is rejected by
 * the hardened parsers (no external fetch, no entity expansion), while well-formed XML still parses.
 */
class SecureXmlTest {

	private static final String XXE = "<?xml version=\"1.0\"?>\n"
			+ "<!DOCTYPE root [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>\n"
			+ "<root>&xxe;</root>";

	// Classic billion-laughs: exponential entity nesting that would exhaust memory if expanded.
	private static final String BILLION_LAUGHS = "<?xml version=\"1.0\"?>\n"
			+ "<!DOCTYPE lolz [\n"
			+ "  <!ENTITY lol \"lol\">\n"
			+ "  <!ENTITY lol2 \"&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;\">\n"
			+ "  <!ENTITY lol3 \"&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;\">\n"
			+ "]>\n<lolz>&lol3;</lolz>";

	private static final String BENIGN = "<?xml version=\"1.0\"?>\n"
			+ "<library xmlns=\"http://www.humanfactor.com/Library/2.4.0\"><book title=\"x\"/></library>";

	@Test
	void hardenedSaxParserRejectsDoctypeSoXxeCannotResolve() throws Exception {
		assertThrows(SAXException.class, () -> parse(XXE), "a DOCTYPE (and thus the external entity) is rejected");
	}

	@Test
	void hardenedSaxParserRejectsEntityExpansionBomb() throws Exception {
		// Rejected at the DOCTYPE, so the entities are never expanded — no memory blow-up.
		assertThrows(SAXException.class, () -> parse(BILLION_LAUGHS), "the entity-expansion bomb is rejected");
	}

	@Test
	void hardenedSaxParserStillParsesWellFormedXml() throws Exception {
		final String[] rootUri = new String[1];
		SAXParser parser = SecureXml.newSAXParserFactory(true).newSAXParser();
		parser.parse(new ByteArrayInputStream(BENIGN.getBytes(StandardCharsets.UTF_8)), new DefaultHandler() {
			@Override
			public void startElement(String uri, String localName, String qName, org.xml.sax.Attributes atts) {
				if (rootUri[0] == null) {
					rootUri[0] = uri;
				}
			}
		});
		assertEquals("http://www.humanfactor.com/Library/2.4.0", rootUri[0], "the happy path is unaffected");
	}

	@Test
	void emfLoadOptionsCarryHardenedParserFeatures() {
		Map<String, Object> options = SecureXml.emfLoadOptions(null);
		Object features = options.get(XMLResource.OPTION_PARSER_FEATURES);
		assertTrue(features instanceof Map, "OPTION_PARSER_FEATURES is present");
		@SuppressWarnings("unchecked")
		Map<String, Boolean> map = (Map<String, Boolean>) features;
		assertEquals(Boolean.TRUE, map.get("http://apache.org/xml/features/disallow-doctype-decl"),
				"DOCTYPE declarations are disallowed for the EMF load");
		assertEquals(Boolean.FALSE, map.get("http://xml.org/sax/features/external-general-entities"),
				"external general entities are off for the EMF load");
	}

	@Test
	void emfLoadOptionsPreserveCallerOptions() {
		Map<String, Object> caller = new java.util.HashMap<String, Object>();
		caller.put("SOME_OPTION", "value");
		Map<String, Object> result = SecureXml.emfLoadOptions(caller);
		assertEquals("value", result.get("SOME_OPTION"), "caller options are preserved");
		assertTrue(result.containsKey(XMLResource.OPTION_PARSER_FEATURES), "hardening is added alongside");
	}

	private static void parse(String xml) throws Exception {
		SAXParser parser = SecureXml.newSAXParserFactory(true).newSAXParser();
		parser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), new DefaultHandler());
		assertFalse(true, "should not reach here — parse must have thrown");
	}
}
