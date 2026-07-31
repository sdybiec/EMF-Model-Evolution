package com.humanfactor.emf.tools.engine;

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

import com.humanfactor.emf.tools.detect.SchemaDelta.Change;
import com.humanfactor.emf.tools.detect.SchemaDelta.ChangeKind;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.ScaffoldException;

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

	/** Name-matching diff (renames appear as remove + add). */
	public static SchemaDelta diff(Path sourceEcore, Path targetEcore) throws ScaffoldException, IOException {
		return diff(sourceEcore, targetEcore, false);
	}

	/**
	 * @param detectRenames when true, a post-pass pairs unambiguous remove/add sets into
	 *        renames (a class or feature renamed in place) and moves (a feature relocated to
	 *        another class), so the report shows {@code Author -> Writer} rather than an
	 *        unrelated add and remove.
	 */
	public static SchemaDelta diff(Path sourceEcore, Path targetEcore, boolean detectRenames)
			throws ScaffoldException, IOException {
		Schema source = read(sourceEcore);
		Schema target = read(targetEcore);
		SchemaDelta delta = new SchemaDelta(source.nsUri, target.nsUri);

		List<Change> raw = new ArrayList<Change>();
		for (String name : union(source.classifiers.keySet(), target.classifiers.keySet())) {
			Classifier s = source.classifiers.get(name);
			Classifier t = target.classifiers.get(name);
			if (s == null) {
				raw.add(added(t));
			} else if (t == null) {
				raw.add(removed(s));
			} else if (!s.kind.equals(t.kind)) {
				raw.add(new Change(ChangeKind.CLASSIFIER_KIND_CHANGED, name, null, s.kind + " -> " + t.kind,
						MigrationScenario.POST_COPY_FIXUP));
			} else if ("EClass".equals(s.kind)) {
				diffClass(name, s, t, raw);
			} else if ("EEnum".equals(s.kind)) {
				diffEnum(name, s, t, raw);
			}
		}

		for (Change change : detectRenames ? detectRenamesAndMoves(raw, source, target) : raw) {
			delta.add(change);
		}
		return delta;
	}

	/**
	 * Reclassifies unambiguous remove/add pairs into renames and moves. Conservative: it only
	 * pairs when the match is 1:1 (so a containment <i>merge</i> — two removed, one added of the
	 * same signature — stays a merge, not a rename). Feature signature = its {@code describe()}
	 * (type + multiplicity + containment).
	 */
	private static List<Change> detectRenamesAndMoves(List<Change> raw, Schema source, Schema target) {
		Set<Change> consumed = new java.util.HashSet<Change>();
		List<Change> extra = new ArrayList<Change>();

		List<Change> removedFeatures = byKind(raw, ChangeKind.FEATURE_REMOVED);
		List<Change> addedFeatures = byKind(raw, ChangeKind.FEATURE_ADDED);

		// Feature MOVE: same feature name + signature, different owning class (pull-up / push-down).
		for (Change removed : removedFeatures) {
			for (Change added : addedFeatures) {
				if (consumed.contains(removed) || consumed.contains(added)) {
					continue;
				}
				if (!removed.getClassifier().equals(added.getClassifier())
						&& removed.getMember().equals(added.getMember())
						&& removed.getDetail().equals(added.getDetail())) {
					consumed.add(removed);
					consumed.add(added);
					extra.add(new Change(ChangeKind.FEATURE_MOVED, added.getClassifier(), added.getMember(),
							"moved from " + removed.getClassifier(), MigrationScenario.FEATURE_MOVE));
					break;
				}
			}
		}

		// Feature RENAME: within one class, exactly one removed and one added of the same
		// signature (class + type/multiplicity/containment). Keyed so a merge (two removed, one
		// added of one signature) has count 2 vs 1 and is left alone.
		Map<String, List<Change>> removedBySignature = groupBySignature(removedFeatures, consumed);
		Map<String, List<Change>> addedBySignature = groupBySignature(addedFeatures, consumed);
		for (Map.Entry<String, List<Change>> entry : removedBySignature.entrySet()) {
			List<Change> removedForSig = entry.getValue();
			List<Change> addedForSig = addedBySignature.get(entry.getKey());
			if (removedForSig.size() == 1 && addedForSig != null && addedForSig.size() == 1) {
				Change removed = removedForSig.get(0);
				Change added = addedForSig.get(0);
				if (!removed.getMember().equals(added.getMember())) {
					consumed.add(removed);
					consumed.add(added);
					extra.add(new Change(ChangeKind.FEATURE_RENAMED, added.getClassifier(), added.getMember(),
							"renamed from " + removed.getMember(), null));
				}
			}
		}

		// Class RENAME: a removed class and an added class with an identical, non-empty feature set.
		for (Change removed : byKind(raw, ChangeKind.CLASS_REMOVED)) {
			if (consumed.contains(removed)) {
				continue;
			}
			for (Change added : byKind(raw, ChangeKind.CLASS_ADDED)) {
				if (consumed.contains(added)) {
					continue;
				}
				if (sameFeatureSet(source.classifiers.get(removed.getClassifier()),
						target.classifiers.get(added.getClassifier()))) {
					consumed.add(removed);
					consumed.add(added);
					extra.add(new Change(ChangeKind.CLASS_RENAMED, added.getClassifier(), null,
							"renamed from " + removed.getClassifier(), null));
					break;
				}
			}
		}

		List<Change> result = new ArrayList<Change>();
		for (Change change : raw) {
			if (!consumed.contains(change)) {
				result.add(change);
			}
		}
		result.addAll(extra);
		return result;
	}

	/** Groups feature changes by {@code classifier|signature}, skipping any already consumed. */
	private static Map<String, List<Change>> groupBySignature(List<Change> changes, Set<Change> consumed) {
		Map<String, List<Change>> out = new LinkedHashMap<String, List<Change>>();
		for (Change change : changes) {
			if (consumed.contains(change)) {
				continue;
			}
			String key = change.getClassifier() + "|" + change.getDetail();
			List<Change> list = out.get(key);
			if (list == null) {
				list = new ArrayList<Change>();
				out.put(key, list);
			}
			list.add(change);
		}
		return out;
	}

	private static boolean sameFeatureSet(Classifier a, Classifier b) {
		if (a == null || b == null || a.features.isEmpty() || !"EClass".equals(a.kind) || !"EClass".equals(b.kind)) {
			return false;
		}
		if (a.features.size() != b.features.size()) {
			return false;
		}
		for (Map.Entry<String, Feature> entry : a.features.entrySet()) {
			Feature other = b.features.get(entry.getKey());
			if (other == null || !entry.getValue().describe().equals(other.describe())) {
				return false;
			}
		}
		return true;
	}

	private static List<Change> byKind(List<Change> changes, ChangeKind kind) {
		List<Change> out = new ArrayList<Change>();
		for (Change change : changes) {
			if (change.getKind() == kind) {
				out.add(change);
			}
		}
		return out;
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

	private static void diffClass(String className, Classifier s, Classifier t, List<Change> out) {
		if (!s.superTypes.equals(t.superTypes)) {
			out.add(new Change(ChangeKind.SUPERTYPE_CHANGED, className, null, s.superTypes + " -> " + t.superTypes,
					MigrationScenario.SUPERCLASS_EXTRACTION));
		}
		for (String featureName : union(s.features.keySet(), t.features.keySet())) {
			Feature sf = s.features.get(featureName);
			Feature tf = t.features.get(featureName);
			if (sf == null) {
				out.add(new Change(ChangeKind.FEATURE_ADDED, className, featureName, tf.describe(),
						MigrationScenario.POST_COPY_FIXUP));
			} else if (tf == null) {
				out.add(new Change(ChangeKind.FEATURE_REMOVED, className, featureName, sf.describe(), null));
			} else {
				diffFeature(className, featureName, sf, tf, out);
			}
		}
	}

	private static void diffFeature(String className, String featureName, Feature s, Feature t, List<Change> out) {
		if (!s.kind.equals(t.kind)) {
			out.add(new Change(ChangeKind.FEATURE_KIND_CHANGED, className, featureName, s.kind + " -> " + t.kind,
					MigrationScenario.ATTRIBUTE_TRANSFORM));
		}
		if (!s.type.equals(t.type)) {
			out.add(new Change(ChangeKind.FEATURE_TYPE_CHANGED, className, featureName, s.type + " -> " + t.type,
					MigrationScenario.ATTRIBUTE_TRANSFORM));
		}
		if (!s.multiplicity().equals(t.multiplicity())) {
			// A reference multiplicity change is a containment-restructure; an attribute one is a
			// straight single<->many value adjustment.
			MigrationScenario scenario = "reference".equals(t.kind) ? MigrationScenario.CONTAINMENT_RESTRUCTURE
					: MigrationScenario.MULTIPLICITY_CHANGE;
			out.add(new Change(ChangeKind.FEATURE_MULTIPLICITY_CHANGED, className, featureName,
					s.multiplicity() + " -> " + t.multiplicity(), scenario));
		}
		if (s.containment != t.containment) {
			out.add(new Change(ChangeKind.FEATURE_CONTAINMENT_CHANGED, className, featureName,
					"containment " + s.containment + " -> " + t.containment, MigrationScenario.CONTAINMENT_RESTRUCTURE));
		}
	}

	private static void diffEnum(String enumName, Classifier s, Classifier t, List<Change> out) {
		for (String literal : union(s.literals, t.literals)) {
			boolean inSource = s.literals.contains(literal);
			boolean inTarget = t.literals.contains(literal);
			if (!inSource) {
				out.add(new Change(ChangeKind.ENUM_LITERAL_ADDED, enumName, literal, null, null));
			} else if (!inTarget) {
				// A removed literal that instances still use needs remapping.
				out.add(new Change(ChangeKind.ENUM_LITERAL_REMOVED, enumName, literal, null,
						MigrationScenario.ENUM_LITERAL_REMAP));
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
