package com.humanfactor.emf.tools;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.humanfactor.emf.tools.SchemaDelta.Change;
import com.humanfactor.emf.tools.SchemaDelta.ChangeKind;

/**
 * Computes the structural {@link SchemaDelta} between two versions of an Ecore package by
 * comparing them classifier-by-classifier and feature-by-feature (matched by name), and maps
 * each change to the {@link MigrationScenario} it implies.
 *
 * <p>JDK-only (DOM), no EMF dependency — so it lives in {@code emodel-tools-core} beside the
 * scaffolds. It reads the root {@code EPackage} of each Ecore (the common one-package-per-file
 * shape); nested {@code eSubpackages} are not descended into.
 *
 * <p>It matches by name, so it reports a rename as a remove + an add rather than a rename; that
 * is still actionable (both sides show up) and avoids guessing. Deeper rename/move detection is
 * a natural place to bring in EMF Compare later.
 */
public final class SchemaDiffEngine {

	private static final String XSI = "http://www.w3.org/2001/XMLSchema-instance";

	private SchemaDiffEngine() {
	}

	public static SchemaDelta diff(Path sourceEcore, Path targetEcore) throws ScaffoldException, IOException {
		Schema source = read(sourceEcore);
		Schema target = read(targetEcore);
		SchemaDelta delta = new SchemaDelta(source.nsUri, target.nsUri);

		for (String name : union(source.classifiers.keySet(), target.classifiers.keySet())) {
			Classifier s = source.classifiers.get(name);
			Classifier t = target.classifiers.get(name);
			if (s == null) {
				delta.add(added(t));
			} else if (t == null) {
				delta.add(removed(s));
			} else if (!s.kind.equals(t.kind)) {
				delta.add(new Change(ChangeKind.CLASSIFIER_KIND_CHANGED, name, null, s.kind + " -> " + t.kind,
						MigrationScenario.POST_COPY_FIXUP));
			} else if ("EClass".equals(s.kind)) {
				diffClass(name, s, t, delta);
			} else if ("EEnum".equals(s.kind)) {
				diffEnum(name, s, t, delta);
			}
		}
		return delta;
	}

	private static Change added(Classifier c) {
		if ("EEnum".equals(c.kind)) {
			return new Change(ChangeKind.ENUM_ADDED, c.name, null, "added", null);
		}
		if ("EDataType".equals(c.kind)) {
			return new Change(ChangeKind.DATATYPE_ADDED, c.name, null, "added", null);
		}
		// A brand-new class usually has to be populated during migration.
		return new Change(ChangeKind.CLASS_ADDED, c.name, null, "added", MigrationScenario.POST_COPY_FIXUP);
	}

	private static Change removed(Classifier c) {
		ChangeKind kind = "EEnum".equals(c.kind) ? ChangeKind.ENUM_REMOVED
				: "EDataType".equals(c.kind) ? ChangeKind.DATATYPE_REMOVED : ChangeKind.CLASS_REMOVED;
		// Removed classifiers are simply not copied by a name-matching copier — no scenario.
		return new Change(kind, c.name, null, "removed", null);
	}

	private static void diffClass(String className, Classifier s, Classifier t, SchemaDelta delta) {
		if (!s.superTypes.equals(t.superTypes)) {
			delta.add(new Change(ChangeKind.SUPERTYPE_CHANGED, className, null, s.superTypes + " -> " + t.superTypes,
					MigrationScenario.POST_COPY_FIXUP));
		}
		for (String featureName : union(s.features.keySet(), t.features.keySet())) {
			Feature sf = s.features.get(featureName);
			Feature tf = t.features.get(featureName);
			if (sf == null) {
				delta.add(new Change(ChangeKind.FEATURE_ADDED, className, featureName, tf.describe(),
						MigrationScenario.POST_COPY_FIXUP));
			} else if (tf == null) {
				delta.add(new Change(ChangeKind.FEATURE_REMOVED, className, featureName, sf.describe(), null));
			} else {
				diffFeature(className, featureName, sf, tf, delta);
			}
		}
	}

	private static void diffFeature(String className, String featureName, Feature s, Feature t, SchemaDelta delta) {
		if (!s.kind.equals(t.kind)) {
			delta.add(new Change(ChangeKind.FEATURE_KIND_CHANGED, className, featureName, s.kind + " -> " + t.kind,
					MigrationScenario.ATTRIBUTE_TRANSFORM));
		}
		if (!s.type.equals(t.type)) {
			delta.add(new Change(ChangeKind.FEATURE_TYPE_CHANGED, className, featureName, s.type + " -> " + t.type,
					MigrationScenario.ATTRIBUTE_TRANSFORM));
		}
		if (!s.multiplicity().equals(t.multiplicity())) {
			MigrationScenario scenario = "reference".equals(t.kind) ? MigrationScenario.CONTAINMENT_RESTRUCTURE
					: MigrationScenario.ATTRIBUTE_TRANSFORM;
			delta.add(new Change(ChangeKind.FEATURE_MULTIPLICITY_CHANGED, className, featureName,
					s.multiplicity() + " -> " + t.multiplicity(), scenario));
		}
		if (s.containment != t.containment) {
			delta.add(new Change(ChangeKind.FEATURE_CONTAINMENT_CHANGED, className, featureName,
					"containment " + s.containment + " -> " + t.containment, MigrationScenario.CONTAINMENT_RESTRUCTURE));
		}
	}

	private static void diffEnum(String enumName, Classifier s, Classifier t, SchemaDelta delta) {
		for (String literal : union(s.literals, t.literals)) {
			boolean inSource = s.literals.contains(literal);
			boolean inTarget = t.literals.contains(literal);
			if (!inSource) {
				delta.add(new Change(ChangeKind.ENUM_LITERAL_ADDED, enumName, literal, null, null));
			} else if (!inTarget) {
				// A removed literal that instances still use needs remapping.
				delta.add(new Change(ChangeKind.ENUM_LITERAL_REMOVED, enumName, literal, null,
						MigrationScenario.ATTRIBUTE_TRANSFORM));
			}
		}
	}

	// --- extraction ---

	private static final class Schema {
		String nsUri;
		final Map<String, Classifier> classifiers = new LinkedHashMap<String, Classifier>();
	}

	private static final class Classifier {
		String name;
		String kind; // EClass | EEnum | EDataType
		final Map<String, Feature> features = new LinkedHashMap<String, Feature>();
		final List<String> literals = new ArrayList<String>();
		final Set<String> superTypes = new LinkedHashSet<String>();
	}

	private static final class Feature {
		String name;
		String kind; // attribute | reference
		String type; // normalized simple type name
		String lower;
		String upper;
		boolean containment;

		String multiplicity() {
			return "[" + lower + ".." + ("-1".equals(upper) ? "*" : upper) + "]";
		}

		String describe() {
			return type + " " + multiplicity() + ("reference".equals(kind) && containment ? " containment" : "");
		}
	}

	private static Schema read(Path ecore) throws ScaffoldException, IOException {
		if (ecore == null || !Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		Element root = parse(Files.readAllBytes(ecore));
		Schema schema = new Schema();
		schema.nsUri = root.getAttribute("nsURI");
		for (Element classifierElement : children(root, "eClassifiers")) {
			Classifier classifier = new Classifier();
			classifier.name = classifierElement.getAttribute("name");
			classifier.kind = localType(classifierElement); // EClass | EEnum | EDataType
			if ("EClass".equals(classifier.kind)) {
				for (String superType : classifierElement.getAttribute("eSuperTypes").trim().split("\\s+")) {
					if (!superType.isEmpty()) {
						classifier.superTypes.add(normalizeType(superType));
					}
				}
				for (Element featureElement : children(classifierElement, "eStructuralFeatures")) {
					Feature feature = readFeature(featureElement);
					classifier.features.put(feature.name, feature);
				}
			} else if ("EEnum".equals(classifier.kind)) {
				for (Element literalElement : children(classifierElement, "eLiterals")) {
					classifier.literals.add(literalElement.getAttribute("name"));
				}
			}
			if (!classifier.name.isEmpty()) {
				schema.classifiers.put(classifier.name, classifier);
			}
		}
		return schema;
	}

	private static Feature readFeature(Element element) {
		Feature feature = new Feature();
		feature.name = element.getAttribute("name");
		feature.kind = "EReference".equals(localType(element)) ? "reference" : "attribute";
		feature.type = normalizeType(element.getAttribute("eType"));
		feature.lower = orDefault(element.getAttribute("lowerBound"), "0");
		feature.upper = orDefault(element.getAttribute("upperBound"), "1");
		feature.containment = "true".equals(element.getAttribute("containment"));
		return feature;
	}

	/** The local name of the {@code xsi:type} (e.g. {@code EClass} from {@code ecore:EClass}). */
	private static String localType(Element element) {
		String xsiType = element.getAttributeNS(XSI, "type");
		int colon = xsiType.lastIndexOf(':');
		return colon >= 0 ? xsiType.substring(colon + 1) : xsiType;
	}

	/** Simple type name: the part after the last {@code #//} (e.g. {@code EString}, {@code Person}). */
	static String normalizeType(String eType) {
		if (eType == null || eType.trim().isEmpty()) {
			return "?";
		}
		int at = eType.lastIndexOf("#//");
		return at >= 0 ? eType.substring(at + 3) : eType.trim();
	}

	private static String orDefault(String value, String fallback) {
		return value == null || value.isEmpty() ? fallback : value;
	}

	private static List<Element> children(Element parent, String localName) {
		List<Element> out = new ArrayList<Element>();
		NodeList nodes = parent.getChildNodes();
		for (int i = 0; i < nodes.getLength(); i++) {
			Node node = nodes.item(i);
			if (node.getNodeType() == Node.ELEMENT_NODE) {
				String name = node.getLocalName() != null ? node.getLocalName() : node.getNodeName();
				if (localName.equals(name)) {
					out.add((Element) node);
				}
			}
		}
		return out;
	}

	private static Element parse(byte[] xml) throws ScaffoldException {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(true);
			return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml)).getDocumentElement();
		} catch (Exception e) {
			throw new ScaffoldException("could not parse Ecore XML: " + e.getMessage());
		}
	}

	/** Union of two key sets, preserving source-then-target-only order for stable output. */
	private static Set<String> union(Set<String> a, Set<String> b) {
		Set<String> out = new LinkedHashSet<String>(a);
		out.addAll(b);
		return out;
	}

	private static Set<String> union(List<String> a, List<String> b) {
		Set<String> out = new LinkedHashSet<String>(a);
		out.addAll(b);
		return out;
	}
}
