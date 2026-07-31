package com.humanfactor.emf.tools.engine;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * A <b>schema-shape lint</b> for migration performance: it scans an Ecore for structural shapes that
 * make large-instance migration superlinear, so an author is warned before shipping a version that
 * introduces one. The concrete, documented hazard is the <b>{@code FeatureMap}</b> (mixed content,
 * XSD {@code group}/{@code choice} wildcards): computing an object's URI fragment inside a
 * feature-map containment is O(container size), so any per-object URI/ID work over a large one is
 * O(n²) — see {@code docs/EModel-Migration-Performance.md}.
 * <p>
 * It intentionally flags only feature-map-backed shapes (feature-map-typed features, {@code group}/
 * {@code elementWildcard} features, and {@code mixed} classes), not every unbounded containment,
 * because a large container is a runtime property and normal EMF — over-flagging would train authors
 * to ignore it. {@link #lintNew(Path, Path) Diff mode} narrows further to only the shapes a version
 * <em>adds</em>. DOM-based, dependency-free, same style as {@link SchemaDiffEngine}.
 */
public final class SchemaShapeLintEngine {

	private static final String EXTENDED_METADATA = "http:///org/eclipse/emf/ecore/util/ExtendedMetaData";

	private SchemaShapeLintEngine() {
	}

	/** The kind of performance-risky shape found. */
	public enum Shape {
		/** A feature-map-backed feature: typed {@code EFeatureMapEntry}, or an XSD {@code group}/wildcard. */
		FEATURE_MAP("feature-map feature"),
		/** A mixed-content class, whose text/element content is stored in a feature map. */
		MIXED_CONTENT("mixed-content class (feature-map backed)");

		private final String label;

		Shape(String label) {
			this.label = label;
		}

		public String label() {
			return label;
		}
	}

	/** One risky shape at a location in the schema. */
	public static final class Finding {
		private final Shape shape;
		private final String classifier;
		private final String member; // null for a class-level finding

		Finding(Shape shape, String classifier, String member) {
			this.shape = shape;
			this.classifier = classifier;
			this.member = member;
		}

		public Shape getShape() {
			return shape;
		}

		public String getClassifier() {
			return classifier;
		}

		/** The feature name, or {@code null} for a class-level finding. */
		public String getMember() {
			return member;
		}

		/** Stable key for de-duplication and diffing. */
		String key() {
			return classifier + "#" + (member == null ? "" : member) + "#" + shape.name();
		}

		public String location() {
			return member == null ? classifier : classifier + "." + member;
		}

		@Override
		public String toString() {
			return location() + " — " + shape.label();
		}
	}

	/** The result of linting one Ecore (optionally against a baseline). */
	public static final class LintReport {
		private final String ecoreName;
		private final String baselineName; // null unless diff mode
		private final List<Finding> findings;

		LintReport(String ecoreName, String baselineName, List<Finding> findings) {
			this.ecoreName = ecoreName;
			this.baselineName = baselineName;
			this.findings = findings;
		}

		public List<Finding> getFindings() {
			return findings;
		}

		public boolean isEmpty() {
			return findings.isEmpty();
		}

		public String render() {
			StringBuilder sb = new StringBuilder();
			sb.append("Schema-shape lint: ").append(ecoreName);
			if (baselineName != null) {
				sb.append(" (new vs ").append(baselineName).append(')');
			}
			sb.append('\n');
			if (findings.isEmpty()) {
				sb.append("  no performance-risky shapes found.\n");
				return sb.toString();
			}
			for (Finding finding : findings) {
				sb.append("  WARN ").append(finding.location()).append(": ").append(finding.getShape().label())
						.append('\n');
			}
			sb.append("FeatureMap-backed shapes make per-object URI/ID work O(n) per access, so large-instance\n");
			sb.append("migration can be O(n^2). Prefer plain containment where the schema allows; keep copier\n");
			sb.append("finalize hooks O(n). See docs/EModel-Migration-Performance.md.\n");
			return sb.toString();
		}
	}

	/** Lints one Ecore, reporting every performance-risky shape it contains. */
	public static LintReport lint(Path ecore) throws ScaffoldException, IOException {
		return new LintReport(ecore.getFileName().toString(), null, findShapes(ecore));
	}

	/**
	 * Lints {@code targetEcore}, reporting only shapes it introduces that are <em>not</em> present in
	 * {@code baselineEcore} — i.e. the performance risks a version <b>adds</b>.
	 */
	public static LintReport lintNew(Path baselineEcore, Path targetEcore) throws ScaffoldException, IOException {
		Set<String> baseline = new LinkedHashSet<String>();
		for (Finding finding : findShapes(baselineEcore)) {
			baseline.add(finding.key());
		}
		List<Finding> fresh = new ArrayList<Finding>();
		for (Finding finding : findShapes(targetEcore)) {
			if (!baseline.contains(finding.key())) {
				fresh.add(finding);
			}
		}
		return new LintReport(targetEcore.getFileName().toString(), baselineEcore.getFileName().toString(), fresh);
	}

	private static List<Finding> findShapes(Path ecore) throws ScaffoldException, IOException {
		if (!Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		Element root = parse(Files.readAllBytes(ecore));
		List<Finding> findings = new ArrayList<Finding>();
		Set<String> seen = new LinkedHashSet<String>();
		for (Element classifier : children(root, "eClassifiers")) {
			if (!"EClass".equals(localType(classifier))) {
				continue;
			}
			String className = classifier.getAttribute("name");
			if (hasExtendedMetaData(classifier, "kind", "mixed") || hasExtendedMetaData(classifier, "name", ":mixed")) {
				add(findings, seen, new Finding(Shape.MIXED_CONTENT, className, null));
			}
			for (Element feature : children(classifier, "eStructuralFeatures")) {
				String featureName = feature.getAttribute("name");
				String type = normalizeType(feature.getAttribute("eType"));
				// A feature is feature-map-backed if it is typed EFeatureMapEntry (the direct case) or
				// carries an XSD group/wildcard ExtendedMetaData kind (which EMF stores in a feature map).
				if (type.endsWith("EFeatureMapEntry") || hasExtendedMetaData(feature, "kind", "group")
						|| hasExtendedMetaData(feature, "kind", "elementWildcard")) {
					add(findings, seen, new Finding(Shape.FEATURE_MAP, className, featureName));
				}
			}
		}
		return findings;
	}

	private static void add(List<Finding> findings, Set<String> seen, Finding finding) {
		if (seen.add(finding.key())) {
			findings.add(finding);
		}
	}

	/** Whether {@code element} has an ExtendedMetaData annotation with a {@code key=value} detail. */
	private static boolean hasExtendedMetaData(Element element, String key, String value) {
		for (Element annotation : children(element, "eAnnotations")) {
			if (!EXTENDED_METADATA.equals(annotation.getAttribute("source"))) {
				continue;
			}
			for (Element detail : children(annotation, "details")) {
				if (key.equals(detail.getAttribute("key")) && value.equals(detail.getAttribute("value"))) {
					return true;
				}
			}
		}
		return false;
	}

	private static String localType(Element element) {
		String xsiType = element.getAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "type");
		int colon = xsiType.lastIndexOf(':');
		return colon >= 0 ? xsiType.substring(colon + 1) : xsiType;
	}

	private static String normalizeType(String eType) {
		if (eType == null || eType.trim().isEmpty()) {
			return "?";
		}
		int at = eType.lastIndexOf("#//");
		return at >= 0 ? eType.substring(at + 3) : eType.trim();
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
			throw new ScaffoldException("could not parse ecore: " + e.getMessage());
		}
	}
}
