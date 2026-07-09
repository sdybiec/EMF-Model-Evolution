package com.humanfactor.emf.tools;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Generates a minimal, valid XMI instance of a version's root class from its Ecore — the sample
 * fixture you feed a migration test. It emits one root object with a sample value for each scalar
 * {@code EAttribute} of a built-in Ecore datatype (String/Int/Boolean/…); multi-valued features,
 * references, and enum/custom-typed attributes are skipped so the result is always loadable as-is.
 * Edit it to add the specific shape your test needs.
 *
 * <p>JDK-only (DOM read, string build).
 */
public final class SampleInstanceEngine {

	private SampleInstanceEngine() {
	}

	private static final String ECORE_DT = "http://www.eclipse.org/emf/2002/Ecore#//";

	/** The generated fixture plus the root class and nsURI it was built for. */
	public static final class Result {
		private final String xmi;
		private final String rootClass;
		private final String nsUri;
		private final int attributeCount;

		Result(String xmi, String rootClass, String nsUri, int attributeCount) {
			this.xmi = xmi;
			this.rootClass = rootClass;
			this.nsUri = nsUri;
			this.attributeCount = attributeCount;
		}

		public String getXmi() {
			return xmi;
		}

		public String getRootClass() {
			return rootClass;
		}

		public String getNsUri() {
			return nsUri;
		}

		/** How many scalar attributes were populated (skipped ones are not counted). */
		public int getAttributeCount() {
			return attributeCount;
		}
	}

	/** Builds a sample instance of the Ecore's root class (the class named {@code preferredRoot}, or the first). */
	public static Result generate(String ecoreXml, String preferredRoot) throws ScaffoldException {
		Element pkg = parse(ecoreXml).getDocumentElement();
		String nsUri = pkg.getAttribute("nsURI");
		String nsPrefix = pkg.getAttribute("nsPrefix");
		if (nsUri.isEmpty()) {
			throw new ScaffoldException("Ecore root EPackage is missing nsURI");
		}
		if (nsPrefix.isEmpty()) {
			nsPrefix = pkg.getAttribute("name");
		}
		if (nsPrefix.isEmpty()) {
			nsPrefix = "model";
		}

		Element root = pickRootClass(pkg, preferredRoot);
		if (root == null) {
			throw new ScaffoldException("no concrete EClass found in the Ecore to sample");
		}
		String rootClass = root.getAttribute("name");

		Map<String, String> attrs = new LinkedHashMap<String, String>();
		NodeList features = root.getElementsByTagName("eStructuralFeatures");
		for (int i = 0; i < features.getLength(); i++) {
			Element feature = (Element) features.item(i);
			if (!"ecore:EAttribute".equals(feature.getAttribute("xsi:type"))) {
				continue;
			}
			String upper = feature.getAttribute("upperBound");
			if (!upper.isEmpty() && !"1".equals(upper)) {
				continue; // multi-valued — not an XML attribute
			}
			String sample = sampleValue(feature.getAttribute("eType"), feature.getAttribute("name"));
			if (sample != null) {
				attrs.put(feature.getAttribute("name"), sample);
			}
		}

		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append('<').append(nsPrefix).append(':').append(rootClass);
		sb.append(" xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"");
		sb.append(" xmlns:").append(nsPrefix).append("=\"").append(nsUri).append('"');
		for (Map.Entry<String, String> attr : attrs.entrySet()) {
			sb.append(' ').append(attr.getKey()).append("=\"").append(xmlEscape(attr.getValue())).append('"');
		}
		sb.append("/>\n");
		return new Result(sb.toString(), rootClass, nsUri, attrs.size());
	}

	/** Builds a sample instance of the Ecore's first concrete class. */
	public static Result generate(String ecoreXml) throws ScaffoldException {
		return generate(ecoreXml, null);
	}

	/** The class named {@code preferred} (case-insensitive), else the first non-abstract EClass. */
	private static Element pickRootClass(Element pkg, String preferred) {
		NodeList classifiers = pkg.getElementsByTagName("eClassifiers");
		Element firstConcrete = null;
		for (int i = 0; i < classifiers.getLength(); i++) {
			Node node = classifiers.item(i);
			if (!(node instanceof Element)) {
				continue;
			}
			Element classifier = (Element) node;
			if (!"ecore:EClass".equals(classifier.getAttribute("xsi:type"))) {
				continue;
			}
			if ("true".equals(classifier.getAttribute("abstract")) || "true".equals(classifier.getAttribute("interface"))) {
				continue;
			}
			if (preferred != null && preferred.equalsIgnoreCase(classifier.getAttribute("name"))) {
				return classifier;
			}
			if (firstConcrete == null) {
				firstConcrete = classifier;
			}
		}
		return firstConcrete;
	}

	/** A sample value for a built-in Ecore datatype, or {@code null} to skip (enum/custom/reference). */
	private static String sampleValue(String eType, String attrName) {
		if (eType == null || !eType.contains(ECORE_DT)) {
			return null;
		}
		String leaf = eType.substring(eType.indexOf(ECORE_DT) + ECORE_DT.length()).trim();
		switch (leaf) {
			case "EString":
				return "sample-" + attrName;
			case "EBoolean":
			case "EBooleanObject":
				return "true";
			case "EInt":
			case "EIntegerObject":
			case "EInteger":
			case "EShort":
			case "EByte":
			case "ELong":
			case "EBigInteger":
				return "1";
			case "EFloat":
			case "EDouble":
			case "EBigDecimal":
				return "1.0";
			case "EChar":
			case "ECharacterObject":
				return "A";
			default:
				return null;
		}
	}

	private static String xmlEscape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	private static Document parse(String xml) throws ScaffoldException {
		try {
			// Namespace-unaware so xsi:type / eType are readable as literal attributes.
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			return factory.newDocumentBuilder()
					.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new ScaffoldException("could not parse Ecore XML: " + e.getMessage());
		}
	}
}
