package com.humanfactor.emf.emodel.upgrade.contenthandler;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import javax.xml.parsers.SAXParser;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * Base {@link RootXMLContentHandlerImpl} that, in addition to the usual XMI
 * content-type detection, extracts the model <em>version</em> from a resource's
 * root element &mdash; either from its namespace URI or from root attributes
 * &mdash; and reports it in the content description.
 *
 * <p>
 * On {@link #contentDescription} the extracted version is placed under
 * {@link #MODEL_VERSION} (a {@link com.humanfactor.emf.upgrade.VersionIdentifier})
 * and the root element namespace under {@link #ROOT_ELEMENT_NAMESPACE}; validity
 * is set {@link ContentHandler.Validity#VALID VALID} when a version was
 * extracted. This is the version-detection half of the transparent upgrade
 * pipeline: it lets the framework recognise the source version of an old model
 * file before deciding how far to migrate it.
 * </p>
 *
 * <p>
 * Subclasses supply the extraction strategy via {@link #isApplicable} /
 * {@link #extractVersion}, reading the parsed {@link RootElement}.
 * </p>
 */
public abstract class VersionExtractorContentHandler extends RootXMLContentHandlerImpl {

	/** Description key for the extracted {@code VersionIdentifier}. */
	public static final String MODEL_VERSION = "com.humanfactor.emf.emodel.upgrade.contenthandler:modelVersion";

	/** Description key for the root element's namespace URI ({@link String}). */
	public static final String ROOT_ELEMENT_NAMESPACE = "com.humanfactor.emf.emodel.upgrade.contenthandler:rootElementNamespace";

	public VersionExtractorContentHandler(String contentTypeID, String[] extensions, String kind, String namespace,
			String[] elementNames) {
		super(contentTypeID, extensions, kind, namespace, elementNames);
	}

	public VersionExtractorContentHandler(String contentTypeID, String[] extensions, String kind,
			Pattern namespacePattern, String[] elementNames) {
		super(contentTypeID, extensions, kind, namespacePattern, elementNames);
	}

	@Override
	public Map<String, Object> contentDescription(URI uri, InputStream inputStream, Map<?, ?> options,
			Map<Object, Object> context) throws IOException {
		// Buffer the bytes so the base handler and our own root-element parse both
		// read from the start.
		byte[] bytes = readFully(inputStream);
		Map<String, Object> result = super.contentDescription(uri, new ByteArrayInputStream(bytes), options, context);

		RootElement root = parseRootElement(new ByteArrayInputStream(bytes));
		if (root != null) {
			result.put(ROOT_ELEMENT_NAMESPACE, root.getNamespaceURI());
			Object version = isApplicable(root) ? extractVersion(root) : null;
			if (version != null) {
				result.put(MODEL_VERSION, version);
				result.put(VALIDITY_PROPERTY, ContentHandler.Validity.VALID);
			} else if (result.get(VALIDITY_PROPERTY) == ContentHandler.Validity.VALID) {
				// The bytes are a well-formed XMI of the right shape, but this handler
				// could not pin a version, so it is not authoritative here.
				result.put(VALIDITY_PROPERTY, ContentHandler.Validity.INDETERMINATE);
			}
		}
		return result;
	}

	/**
	 * @return {@code true} if this handler's strategy applies to {@code root} (e.g.
	 *         the namespace matches, or the required attributes are present).
	 */
	protected abstract boolean isApplicable(RootElement root);

	/**
	 * @return the version extracted from {@code root}, or {@code null} if none could
	 *         be extracted.
	 */
	protected abstract Object extractVersion(RootElement root);

	// ---- root-element parsing ----------------------------------------------

	/** The namespace URI and attributes of a resource's root element. */
	public static final class RootElement {
		private final String namespaceURI;
		private final String localName;
		private final Map<String, String> attributes;

		RootElement(String namespaceURI, String localName, Map<String, String> attributes) {
			this.namespaceURI = namespaceURI;
			this.localName = localName;
			this.attributes = attributes;
		}

		public String getNamespaceURI() {
			return namespaceURI;
		}

		public String getLocalName() {
			return localName;
		}

		/** @return the attribute value by local or qualified name, or {@code null}. */
		public String getAttribute(String name) {
			return attributes.get(name);
		}

		public Map<String, String> getAttributes() {
			return attributes;
		}
	}

	private static final class StopParse extends SAXException {
		private static final long serialVersionUID = 1L;
	}

	/**
	 * SAX-parses just the root start element, capturing its namespace URI and
	 * attributes (both local and qualified names are keyed). Returns {@code null}
	 * if the stream is not parseable XML.
	 */
	protected RootElement parseRootElement(InputStream inputStream) {
		final Map<String, String> attributes = new LinkedHashMap<String, String>();
		final String[] rootNamespace = new String[1];
		final String[] rootLocalName = new String[1];
		try {
			// Instance files are untrusted input: parse with XXE/entity-expansion hardening.
			SAXParser parser = com.humanfactor.emf.upgrade.SecureXml.newSAXParserFactory(true).newSAXParser();
			parser.parse(inputStream, new DefaultHandler() {
				@Override
				public void startElement(String uri, String localName, String qName, Attributes atts)
						throws SAXException {
					rootNamespace[0] = (uri == null || uri.length() == 0) ? null : uri;
					rootLocalName[0] = (localName == null || localName.length() == 0) ? qName : localName;
					for (int i = 0; i < atts.getLength(); i++) {
						String value = atts.getValue(i);
						String qn = atts.getQName(i);
						String ln = atts.getLocalName(i);
						if (qn != null && qn.length() > 0) {
							attributes.put(qn, value);
						}
						if (ln != null && ln.length() > 0) {
							attributes.put(ln, value);
						}
					}
					throw new StopParse();
				}
			});
		} catch (StopParse expected) {
			// Reached the root element; stop.
		} catch (Exception e) {
			return null;
		}
		if (rootLocalName[0] == null) {
			return null;
		}
		return new RootElement(rootNamespace[0], rootLocalName[0], attributes);
	}

	private static byte[] readFully(InputStream inputStream) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int read;
		while ((read = inputStream.read(buffer)) != -1) {
			out.write(buffer, 0, read);
		}
		return out.toByteArray();
	}
}
