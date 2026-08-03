package com.humanfactor.emf.emodel.upgrade.contenthandler;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.junit.jupiter.api.Test;

/**
 * The instance-detection layer must not resolve entities from an untrusted instance. A file carrying a
 * {@code <!DOCTYPE>}/external entity is rejected during version detection (returns no root element, so the
 * pipeline never upgrades it), while a well-formed instance is detected normally.
 */
class VersionExtractorHardeningTest {

	private static VersionExtractorContentHandler handler() {
		return new NamespaceVersionExtractorContentHandler(null, new String[] { "library" },
				RootXMLContentHandlerImpl.XMI_KIND,
				Pattern.compile("http://www.humanfactor.com/Library/\\d+\\.\\d+\\.\\d+$"), null, "\\d+\\.\\d+\\.\\d+");
	}

	@Test
	void doctypeInstanceIsRejectedDuringVersionDetection() {
		String xxe = "<?xml version=\"1.0\"?>\n"
				+ "<!DOCTYPE library [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]>\n"
				+ "<library xmlns=\"http://www.humanfactor.com/Library/2.4.0\">&xxe;</library>";
		VersionExtractorContentHandler.RootElement root =
				handler().parseRootElement(new ByteArrayInputStream(xxe.getBytes(StandardCharsets.UTF_8)));
		assertNull(root, "a DOCTYPE-bearing instance yields no root element (the external entity is never resolved)");
	}

	@Test
	void wellFormedInstanceIsStillDetected() {
		String ok = "<?xml version=\"1.0\"?>\n"
				+ "<library xmlns=\"http://www.humanfactor.com/Library/2.4.0\"><book title=\"x\"/></library>";
		VersionExtractorContentHandler.RootElement root =
				handler().parseRootElement(new ByteArrayInputStream(ok.getBytes(StandardCharsets.UTF_8)));
		assertNotNull(root, "the happy path still detects the root element");
	}
}
