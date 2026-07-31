package com.humanfactor.emf.tools.engine;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Generates a valid XMI instance of a version's model from its Ecore — the sample data you feed a
 * migration test, benchmark, or leak check. Two levels:
 * <ul>
 * <li>{@link #generate(String, String) generate}: a <b>minimal</b> single-root object with a sample
 * value for each scalar {@code EAttribute} of a built-in datatype (the tiny fixture a functional test
 * starts from).</li>
 * <li>{@link #generateSized(String, String, int, long) generateSized}: a <b>size-parameterized</b>,
 * deep, reference-populated, <b>deterministic</b> (seeded) instance — enough objects to exercise
 * performance and memory. It populates scalar attributes and enums on every object, expands
 * containment references into nested children scaled toward the requested object count (bounded in
 * depth), resolves abstract types to a concrete subtype, and wires each required non-containment
 * reference to an existing compatible object by {@code xmi:id}.</li>
 * </ul>
 *
 * <p>JDK-only (DOM read, string build), so it needs no EMF runtime. Best on single-package models;
 * a feature whose type lives in another Ecore (a cross-file {@code href}) can't be instantiated from
 * one file, so such containments are skipped and such required references are left unset — edit the
 * result for those. A pathological schema (a <em>required</em> self-containment) is bounded by the
 * depth cap rather than recursing forever.
 */
public final class SampleInstanceEngine {

	private SampleInstanceEngine() {
	}

	private static final String ECORE_DT = "http://www.eclipse.org/emf/2002/Ecore#//";
	private static final int MAX_DEPTH = 4;

	/** The generated fixture plus the root class and nsURI it was built for. */
	public static final class Result {
		private final String xmi;
		private final String rootClass;
		private final String nsUri;
		private final int attributeCount;
		private final int objectCount;

		Result(String xmi, String rootClass, String nsUri, int attributeCount, int objectCount) {
			this.xmi = xmi;
			this.rootClass = rootClass;
			this.nsUri = nsUri;
			this.attributeCount = attributeCount;
			this.objectCount = objectCount;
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

		/** How many scalar attributes were populated on the root (minimal generate). */
		public int getAttributeCount() {
			return attributeCount;
		}

		/** Total number of objects (elements) in the generated instance. */
		public int getObjectCount() {
			return objectCount;
		}
	}

	// ---- minimal single-root fixture (unchanged behavior) ---------------------------------------

	/** Builds a sample instance of the Ecore's root class (the class named {@code preferredRoot}, or the first). */
	public static Result generate(String ecoreXml, String preferredRoot) throws ScaffoldException {
		Package model = readPackage(ecoreXml);
		ClassInfo root = pickRoot(model, preferredRoot);
		Map<String, String> attrs = new LinkedHashMap<String, String>();
		for (Feature feature : root.allFeatures(model)) {
			if (feature.kind != Kind.ATTRIBUTE || feature.upper != 1) {
				continue;
			}
			String sample = scalarValue(model, feature);
			if (sample != null) {
				attrs.put(feature.name, sample);
			}
		}
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append('<').append(model.nsPrefix).append(':').append(root.name);
		sb.append(" xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"");
		sb.append(" xmlns:").append(model.nsPrefix).append("=\"").append(model.nsUri).append('"');
		for (Map.Entry<String, String> attr : attrs.entrySet()) {
			sb.append(' ').append(attr.getKey()).append("=\"").append(xmlEscape(attr.getValue())).append('"');
		}
		sb.append("/>\n");
		return new Result(sb.toString(), root.name, model.nsUri, attrs.size(), 1);
	}

	/** Builds a sample instance of the Ecore's first concrete class. */
	public static Result generate(String ecoreXml) throws ScaffoldException {
		return generate(ecoreXml, null);
	}

	// ---- size-parameterized, deep, seeded instance ----------------------------------------------

	/**
	 * Builds a deterministic instance of roughly {@code size} objects, deep and reference-populated.
	 * Same {@code (ecore, preferredRoot, size, seed)} always yields the same XMI, so failures and
	 * golden diffs are reproducible.
	 */
	public static Result generateSized(String ecoreXml, String preferredRoot, int size, long seed)
			throws ScaffoldException {
		Package model = readPackage(ecoreXml);
		ClassInfo root = pickRoot(model, preferredRoot);
		Random rng = new Random(seed);
		int breadth = Math.max(1, (int) Math.ceil(Math.pow(Math.max(1, size), 1.0 / MAX_DEPTH)));

		Builder builder = new Builder(model, size, breadth, rng);
		Instance rootInstance = builder.build(root.name, 0);
		builder.resolveReferences();

		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		emit(sb, rootInstance, model.nsPrefix + ':' + rootInstance.type, model, true, 0);
		return new Result(sb.toString(), root.name, model.nsUri, rootInstance.attrs.size(), builder.instances.size());
	}

	/** Recursively expands one object's containments and records required references for pass 2. */
	private static final class Builder {
		private final Package model;
		private final int size;
		private final int breadth;
		private final Random rng;
		final List<Instance> instances = new ArrayList<Instance>();
		private int idCounter = 0;

		Builder(Package model, int size, int breadth, Random rng) {
			this.model = model;
			this.size = size;
			this.breadth = breadth;
			this.rng = rng;
		}

		Instance build(String declaredType, int depth) {
			ClassInfo concrete = model.pickConcrete(declaredType, rng);
			Instance node = new Instance("_" + (idCounter++), concrete.name);
			instances.add(node);
			for (Feature feature : concrete.allFeatures(model)) {
				switch (feature.kind) {
					case ATTRIBUTE:
						String value = scalarValue(model, feature);
						if (value != null && feature.upper == 1) {
							node.attrs.put(feature.name, value);
						}
						break;
					case CONTAINMENT:
						ClassInfo childType = model.pickConcreteOrNull(feature.typeName, rng);
						if (childType == null || depth >= MAX_DEPTH) {
							break; // cross-file type, or depth-capped: leave for the developer to fill
						}
						int required = Math.max(0, feature.lower);
						int count = required > 0 ? required : optionalCount(feature);
						for (int k = 0; k < count; k++) {
							node.containments.add(new Object[] { feature.name, build(childType.name, depth + 1) });
						}
						break;
					case REFERENCE:
						if (feature.lower >= 1 && model.pickConcreteOrNull(feature.typeName, rng) != null) {
							node.pendingRefs.add(new Object[] { feature.name, feature.typeName, feature.upper != 1 });
						}
						break;
					default:
						break;
				}
			}
			return node;
		}

		private int optionalCount(Feature feature) {
			if (instances.size() >= size) {
				return 0; // hit the target object count — stop optional expansion
			}
			int wanted = feature.upper == 1 ? (rng.nextBoolean() ? 1 : 0) : breadth;
			if (feature.upper > 1) {
				wanted = Math.min(wanted, feature.upper);
			}
			return wanted;
		}

		/** Wires each recorded required reference to an existing compatible object by xmi:id. */
		void resolveReferences() {
			for (Instance node : instances) {
				for (Object[] pending : node.pendingRefs) {
					String feature = (String) pending[0];
					String targetType = (String) pending[1];
					boolean multi = (Boolean) pending[2];
					List<String> ids = new ArrayList<String>();
					for (Instance candidate : instances) {
						if (candidate != node && model.isAssignable(candidate.type, targetType)) {
							ids.add(candidate.id);
							if (!multi) {
								break;
							}
						}
					}
					if (!ids.isEmpty()) {
						node.refs.put(feature, String.join(" ", ids));
					}
				}
			}
		}
	}

	private static void emit(StringBuilder sb, Instance node, String elementName, Package model, boolean root,
			int depth) {
		String indent = repeat("  ", depth);
		sb.append(indent).append('<').append(elementName);
		if (root) {
			sb.append(" xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"");
			sb.append(" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"");
			sb.append(" xmlns:").append(model.nsPrefix).append("=\"").append(model.nsUri).append('"');
		} else {
			sb.append(" xsi:type=\"").append(model.nsPrefix).append(':').append(node.type).append('"');
		}
		sb.append(" xmi:id=\"").append(node.id).append('"');
		for (Map.Entry<String, String> attr : node.attrs.entrySet()) {
			sb.append(' ').append(attr.getKey()).append("=\"").append(xmlEscape(attr.getValue())).append('"');
		}
		for (Map.Entry<String, String> ref : node.refs.entrySet()) {
			sb.append(' ').append(ref.getKey()).append("=\"").append(xmlEscape(ref.getValue())).append('"');
		}
		if (node.containments.isEmpty()) {
			sb.append("/>\n");
			return;
		}
		sb.append(">\n");
		for (Object[] child : node.containments) {
			emit(sb, (Instance) child[1], (String) child[0], model, false, depth + 1);
		}
		sb.append(indent).append("</").append(elementName).append(">\n");
	}

	// ---- Ecore model (parsed once) --------------------------------------------------------------

	private enum Kind {
		ATTRIBUTE, CONTAINMENT, REFERENCE, IGNORED
	}

	private static final class Instance {
		final String id;
		final String type;
		final Map<String, String> attrs = new LinkedHashMap<String, String>();
		final List<Object[]> containments = new ArrayList<Object[]>(); // {featureName, Instance}
		final List<Object[]> pendingRefs = new ArrayList<Object[]>(); // {featureName, targetType, multi}
		final Map<String, String> refs = new LinkedHashMap<String, String>();

		Instance(String id, String type) {
			this.id = id;
			this.type = type;
		}
	}

	private static final class Feature {
		String name;
		Kind kind;
		String typeName; // in-package class/enum name, or built-in datatype leaf
		boolean datatype;
		boolean enumType;
		int lower;
		int upper; // -1 = unbounded
	}

	private static final class ClassInfo {
		String name;
		boolean concrete;
		final List<String> superTypes = new ArrayList<String>();
		final List<Feature> ownFeatures = new ArrayList<Feature>();

		List<Feature> allFeatures(Package model) {
			List<Feature> all = new ArrayList<Feature>();
			collectFeatures(model, this, all, new ArrayList<String>());
			return all;
		}

		private static void collectFeatures(Package model, ClassInfo ci, List<Feature> out, List<String> seen) {
			if (ci == null || seen.contains(ci.name)) {
				return;
			}
			seen.add(ci.name);
			for (String superType : ci.superTypes) {
				collectFeatures(model, model.classes.get(superType), out, seen);
			}
			out.addAll(ci.ownFeatures);
		}
	}

	private static final class Package {
		String nsUri;
		String nsPrefix;
		final Map<String, ClassInfo> classes = new LinkedHashMap<String, ClassInfo>();
		final Map<String, String> enumFirstLiteral = new LinkedHashMap<String, String>();

		/** Whether {@code type} is (transitively) {@code target}. */
		boolean isAssignable(String type, String target) {
			return isAssignable(type, target, new ArrayList<String>());
		}

		private boolean isAssignable(String type, String target, List<String> seen) {
			if (type == null || seen.contains(type)) {
				return false;
			}
			if (type.equals(target)) {
				return true;
			}
			seen.add(type);
			ClassInfo ci = classes.get(type);
			if (ci != null) {
				for (String superType : ci.superTypes) {
					if (isAssignable(superType, target, seen)) {
						return true;
					}
				}
			}
			return false;
		}

		/** A concrete class for {@code declaredType} — itself if concrete, else a concrete subtype. */
		ClassInfo pickConcrete(String declaredType, Random rng) {
			ClassInfo picked = pickConcreteOrNull(declaredType, rng);
			return picked != null ? picked : classes.get(declaredType);
		}

		ClassInfo pickConcreteOrNull(String declaredType, Random rng) {
			ClassInfo declared = classes.get(declaredType);
			if (declared == null) {
				return null; // unknown / cross-file type
			}
			if (declared.concrete) {
				return declared;
			}
			List<ClassInfo> concreteSubs = new ArrayList<ClassInfo>();
			for (ClassInfo ci : classes.values()) {
				if (ci.concrete && isAssignable(ci.name, declaredType)) {
					concreteSubs.add(ci);
				}
			}
			if (concreteSubs.isEmpty()) {
				return null;
			}
			return concreteSubs.get(rng.nextInt(concreteSubs.size()));
		}
	}

	private static Package readPackage(String ecoreXml) throws ScaffoldException {
		Element pkg = parse(ecoreXml).getDocumentElement();
		Package model = new Package();
		model.nsUri = pkg.getAttribute("nsURI");
		if (model.nsUri.isEmpty()) {
			throw new ScaffoldException("Ecore root EPackage is missing nsURI");
		}
		model.nsPrefix = firstNonEmpty(pkg.getAttribute("nsPrefix"), pkg.getAttribute("name"), "model");

		for (Element classifier : directChildren(pkg, "eClassifiers")) {
			String xsiType = classifier.getAttribute("xsi:type");
			String name = classifier.getAttribute("name");
			if ("ecore:EEnum".equals(xsiType)) {
				List<Element> literals = directChildren(classifier, "eLiterals");
				if (!literals.isEmpty()) {
					model.enumFirstLiteral.put(name, literals.get(0).getAttribute("name"));
				}
			} else if ("ecore:EClass".equals(xsiType)) {
				ClassInfo ci = new ClassInfo();
				ci.name = name;
				ci.concrete = !"true".equals(classifier.getAttribute("abstract"))
						&& !"true".equals(classifier.getAttribute("interface"));
				for (String superType : classifier.getAttribute("eSuperTypes").trim().split("\\s+")) {
					String leaf = leafType(superType);
					if (leaf != null) {
						ci.superTypes.add(leaf);
					}
				}
				for (Element feature : directChildren(classifier, "eStructuralFeatures")) {
					ci.ownFeatures.add(readFeature(feature));
				}
				model.classes.put(name, ci);
			}
		}
		return model;
	}

	private static Feature readFeature(Element element) {
		Feature feature = new Feature();
		feature.name = element.getAttribute("name");
		String eType = element.getAttribute("eType");
		feature.lower = parseInt(element.getAttribute("lowerBound"), 0);
		feature.upper = parseInt(element.getAttribute("upperBound"), 1);
		if ("ecore:EReference".equals(element.getAttribute("xsi:type"))) {
			feature.kind = "true".equals(element.getAttribute("containment")) ? Kind.CONTAINMENT : Kind.REFERENCE;
			feature.typeName = leafType(eType);
		} else {
			feature.kind = Kind.ATTRIBUTE;
			feature.datatype = eType != null && eType.contains(ECORE_DT);
			feature.typeName = feature.datatype ? eType.substring(eType.indexOf(ECORE_DT) + ECORE_DT.length()).trim()
					: leafType(eType);
		}
		return feature;
	}

	private static ClassInfo pickRoot(Package model, String preferred) throws ScaffoldException {
		ClassInfo first = null;
		for (ClassInfo ci : model.classes.values()) {
			if (!ci.concrete) {
				continue;
			}
			if (preferred != null && preferred.equalsIgnoreCase(ci.name)) {
				return ci;
			}
			if (first == null) {
				first = ci;
			}
		}
		if (first == null) {
			throw new ScaffoldException("no concrete EClass found in the Ecore to sample");
		}
		return first;
	}

	/** A scalar value for a feature: an enum literal, or a sample for a built-in datatype; else null. */
	private static String scalarValue(Package model, Feature feature) {
		if (feature.enumType || (feature.typeName != null && model.enumFirstLiteral.containsKey(feature.typeName))) {
			return model.enumFirstLiteral.get(feature.typeName);
		}
		if (!feature.datatype) {
			return null;
		}
		switch (feature.typeName) {
			case "EString":
				return "sample-" + feature.name;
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

	/** The in-package leaf name of a {@code #//Name} type reference, or null for a cross-file/absent type. */
	private static String leafType(String eType) {
		if (eType == null || eType.trim().isEmpty()) {
			return null;
		}
		int at = eType.lastIndexOf("#//");
		if (at < 0) {
			return null;
		}
		String tail = eType.substring(at + 3).trim();
		// A same-package simple name has no path/space; a cross-file href or nested path is left alone.
		return tail.indexOf('/') < 0 && tail.indexOf(' ') < 0 && !tail.isEmpty() ? tail : null;
	}

	private static String firstNonEmpty(String... values) {
		for (String value : values) {
			if (value != null && !value.isEmpty()) {
				return value;
			}
		}
		return "model";
	}

	private static int parseInt(String value, int fallback) {
		if (value == null || value.isEmpty()) {
			return fallback;
		}
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static String repeat(String unit, int times) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < times; i++) {
			sb.append(unit);
		}
		return sb.toString();
	}

	private static String xmlEscape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}

	/** Direct {@code localName} children (not descendants), so nested classes don't leak features. */
	private static List<Element> directChildren(Element parent, String localName) {
		List<Element> out = new ArrayList<Element>();
		NodeList nodes = parent.getChildNodes();
		for (int i = 0; i < nodes.getLength(); i++) {
			Node node = nodes.item(i);
			if (node.getNodeType() == Node.ELEMENT_NODE && localName.equals(node.getNodeName())) {
				out.add((Element) node);
			}
		}
		return out;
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
