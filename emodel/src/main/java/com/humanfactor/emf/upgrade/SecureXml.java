package com.humanfactor.emf.upgrade;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;

import org.eclipse.emf.ecore.xmi.XMLResource;

/**
 * XXE / entity-expansion hardening for every place the framework parses XML from a model instance. Instance
 * files are untrusted input: without hardening, a {@code <!DOCTYPE>} with an external or nested entity is an
 * XML-external-entity (file read / SSRF) and billion-laughs (memory-exhaustion DoS) vector.
 *
 * <p>The controls, applied best-effort (a parser that does not recognize a feature is left at its default
 * rather than failing to construct): secure processing on, DOCTYPE declarations disallowed (which alone
 * blocks both XXE and entity expansion, since there are no entities without a DOCTYPE), external
 * general/parameter entities off, and external DTD loading off. Well-formed XMI carries no DOCTYPE, so the
 * happy path is unaffected.
 *
 * <ul>
 * <li>{@link #newSAXParserFactory(boolean)} / {@link #newDocumentBuilderFactory()} — hardened JAXP factories
 * for the framework's own parsing (version detection, {@code plugin.xml} scanning).</li>
 * <li>{@link #emfLoadOptions(Map)} — merges {@link XMLResource#OPTION_PARSER_FEATURES} into an EMF resource
 * load-option map, so the full XMI load done by EMF is hardened the same way.</li>
 * </ul>
 */
public final class SecureXml {

	private static final String DISALLOW_DOCTYPE = "http://apache.org/xml/features/disallow-doctype-decl";
	private static final String EXTERNAL_GENERAL_ENTITIES = "http://xml.org/sax/features/external-general-entities";
	private static final String EXTERNAL_PARAMETER_ENTITIES = "http://xml.org/sax/features/external-parameter-entities";
	private static final String LOAD_EXTERNAL_DTD = "http://apache.org/xml/features/nonvalidating/load-external-dtd";

	private SecureXml() {
	}

	/** A hardened {@link SAXParserFactory}. */
	public static SAXParserFactory newSAXParserFactory(boolean namespaceAware) {
		SAXParserFactory factory = SAXParserFactory.newInstance();
		factory.setNamespaceAware(namespaceAware);
		setFactoryFeature(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true);
		setFactoryFeature(factory, DISALLOW_DOCTYPE, true);
		setFactoryFeature(factory, EXTERNAL_GENERAL_ENTITIES, false);
		setFactoryFeature(factory, EXTERNAL_PARAMETER_ENTITIES, false);
		setFactoryFeature(factory, LOAD_EXTERNAL_DTD, false);
		return factory;
	}

	/** A hardened {@link DocumentBuilderFactory}. */
	public static DocumentBuilderFactory newDocumentBuilderFactory() {
		DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
		setFactoryFeature(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true);
		setFactoryFeature(factory, DISALLOW_DOCTYPE, true);
		setFactoryFeature(factory, EXTERNAL_GENERAL_ENTITIES, false);
		setFactoryFeature(factory, EXTERNAL_PARAMETER_ENTITIES, false);
		setFactoryFeature(factory, LOAD_EXTERNAL_DTD, false);
		factory.setXIncludeAware(false);
		factory.setExpandEntityReferences(false);
		return factory;
	}

	/** The SAX feature map to hand EMF as {@link XMLResource#OPTION_PARSER_FEATURES}. */
	public static Map<String, Boolean> parserFeatures() {
		Map<String, Boolean> features = new LinkedHashMap<String, Boolean>();
		features.put(XMLConstants.FEATURE_SECURE_PROCESSING, Boolean.TRUE);
		features.put(DISALLOW_DOCTYPE, Boolean.TRUE);
		features.put(EXTERNAL_GENERAL_ENTITIES, Boolean.FALSE);
		features.put(EXTERNAL_PARAMETER_ENTITIES, Boolean.FALSE);
		features.put(LOAD_EXTERNAL_DTD, Boolean.FALSE);
		return features;
	}

	/**
	 * Returns a load-option map with the hardened parser features merged in — a fresh map when {@code options}
	 * is {@code null}, otherwise the same map with {@link XMLResource#OPTION_PARSER_FEATURES} added if absent.
	 */
	public static Map<String, Object> emfLoadOptions(Map<String, Object> options) {
		Map<String, Object> result = (options != null) ? options : new LinkedHashMap<String, Object>();
		if (!result.containsKey(XMLResource.OPTION_PARSER_FEATURES)) {
			result.put(XMLResource.OPTION_PARSER_FEATURES, parserFeatures());
		}
		return result;
	}

	private static void setFactoryFeature(SAXParserFactory factory, String feature, boolean value) {
		try {
			factory.setFeature(feature, value);
		} catch (Exception ignored) {
			// A parser that does not recognize this feature keeps its default; disallow-doctype alone,
			// supported by the JDK's Xerces, is sufficient to block the entity vectors.
		}
	}

	private static void setFactoryFeature(DocumentBuilderFactory factory, String feature, boolean value) {
		try {
			factory.setFeature(feature, value);
		} catch (ParserConfigurationException ignored) {
			// See above.
		}
	}
}
