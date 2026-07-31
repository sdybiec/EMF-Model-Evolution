package com.humanfactor.emf.tools.model;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import com.humanfactor.emf.tools.engine.EvolutionWiringEngine;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * The declarative content of a bundle's {@code plugin.xml} for the framework's purposes — the set of EMF /
 * EModel extensions it declares, modelled as typed records rather than mutated in place. This is the input
 * to {@link PluginXmlRenderer}, which projects a canonical file from it; together they replace the
 * imperative, per-edit surgery in {@code EvolutionWiringEngine} that produced the whitespace, ordering, and
 * double-registration bugs. See {@code docs/EModel-V2-Model-Driven-Generation-Design.md} §5.
 *
 * <p>Four declaration kinds are modelled:
 * <ul>
 * <li>{@link GeneratedPackage} — an {@code org.eclipse.emf.ecore.generated_package} ({@code uri} + {@code
 *     class} + {@code genModel});</li>
 * <li>{@link DynamicPackage} — an {@code org.eclipse.emf.ecore.dynamic_package} ({@code id} + {@code
 *     location} + {@code uri}). Its paired XMI {@code content_parser} is <em>implied</em>: the renderer
 *     always emits one, and {@link #parse} ignores standalone {@code content_parser} extensions, since in
 *     this framework a content_parser exists only to serve a dynamic_package;</li>
 * <li>{@link Migrator} — a {@code com.humanfactor.emf.emodel.emodel_migrator} step;</li>
 * <li>{@link Terminal} — the sole {@code com.humanfactor.emf.emodel.emodel_evolution} resource (the tip),
 *     or {@code null}.</li>
 * </ul>
 *
 * <p>Value-typed: {@link #equals}/{@link #hashCode} compare the declarations as <b>sets</b>, so two models
 * are equal when they declare the same things regardless of order — the right notion for proving a render
 * is faithful. JDK-only. Immutable.
 */
public final class PluginXmlModel {

	/** A generated EPackage registration — {@code <package uri class genModel>}. */
	public record GeneratedPackage(String nsUri, String className, String genModel) {
	}

	/** A dynamic EPackage registration — {@code <extension id><resource location uri>} (+ implied content_parser). */
	public record DynamicPackage(String extensionId, String location, String nsUri) {
	}

	/** A migrator step — {@code <migrator migrator source-package-uri target-package-uri>}. */
	public record Migrator(String migratorClass, String sourcePackageUri, String targetPackageUri) {
	}

	/** The terminal evolution resource — {@code <resource location uri>} under {@code emodel_evolution}. */
	public record Terminal(String location, String nsUri) {
	}

	private final List<GeneratedPackage> generatedPackages;
	private final List<DynamicPackage> dynamicPackages;
	private final List<Migrator> migrators;
	private final Terminal terminal;

	public PluginXmlModel(List<GeneratedPackage> generatedPackages, List<DynamicPackage> dynamicPackages,
			List<Migrator> migrators, Terminal terminal) {
		this.generatedPackages = List.copyOf(generatedPackages);
		this.dynamicPackages = List.copyOf(dynamicPackages);
		this.migrators = List.copyOf(migrators);
		this.terminal = terminal;
	}

	public List<GeneratedPackage> generatedPackages() {
		return generatedPackages;
	}

	public List<DynamicPackage> dynamicPackages() {
		return dynamicPackages;
	}

	public List<Migrator> migrators() {
		return migrators;
	}

	/** The terminal evolution resource, or {@code null} when the bundle declares none. */
	public Terminal terminal() {
		return terminal;
	}

	public boolean isEmpty() {
		return generatedPackages.isEmpty() && dynamicPackages.isEmpty() && migrators.isEmpty() && terminal == null;
	}

	/**
	 * Reads the declarations out of an existing {@code plugin.xml}. Attribute order and formatting are
	 * irrelevant (a DOM read keys off attribute names); standalone {@code content_parser} extensions are
	 * ignored (they are re-implied per dynamic_package on render). The inverse of {@link
	 * PluginXmlRenderer#render}: {@code parse(render(m)).equals(m)} holds for any model.
	 */
	public static PluginXmlModel parse(String content) throws ScaffoldException {
		Document doc = parseXml(content);
		List<GeneratedPackage> generated = new ArrayList<GeneratedPackage>();
		List<DynamicPackage> dynamic = new ArrayList<DynamicPackage>();
		List<Migrator> migrators = new ArrayList<Migrator>();
		Terminal terminal = null;

		NodeList extensions = doc.getElementsByTagName("extension");
		for (int i = 0; i < extensions.getLength(); i++) {
			Element ext = (Element) extensions.item(i);
			String point = ext.getAttribute("point");
			if (EvolutionWiringEngine.GENERATED_PACKAGE_POINT.equals(point)) {
				for (Element pkg : children(ext, "package")) {
					generated.add(new GeneratedPackage(attr(pkg, "uri"), attr(pkg, "class"), attr(pkg, "genModel")));
				}
			} else if (EvolutionWiringEngine.DYNAMIC_PACKAGE_POINT.equals(point)) {
				String id = attr(ext, "id");
				for (Element res : children(ext, "resource")) {
					dynamic.add(new DynamicPackage(id, attr(res, "location"), attr(res, "uri")));
				}
			} else if (EvolutionWiringEngine.MIGRATOR_POINT.equals(point)) {
				for (Element mig : children(ext, "migrator")) {
					migrators.add(new Migrator(attr(mig, "migrator"), attr(mig, "source-package-uri"),
							attr(mig, "target-package-uri")));
				}
			} else if (EvolutionWiringEngine.EVOLUTION_POINT.equals(point)) {
				List<Element> resources = children(ext, "resource");
				if (!resources.isEmpty() && terminal == null) {
					Element res = resources.get(0);
					terminal = new Terminal(attr(res, "location"), attr(res, "uri"));
				}
			}
			// content_parser: intentionally ignored — re-implied per dynamic_package on render.
		}
		return new PluginXmlModel(generated, dynamic, migrators, terminal);
	}

	private static List<Element> children(Element parent, String tag) {
		List<Element> out = new ArrayList<Element>();
		NodeList nodes = parent.getElementsByTagName(tag);
		for (int i = 0; i < nodes.getLength(); i++) {
			Node n = nodes.item(i);
			if (n.getNodeType() == Node.ELEMENT_NODE) {
				out.add((Element) n);
			}
		}
		return out;
	}

	/** An attribute's value, or {@code null} when the attribute is absent (distinct from present-but-empty). */
	private static String attr(Element e, String name) {
		return e.hasAttribute(name) ? e.getAttribute(name) : null;
	}

	private static Document parseXml(String content) throws ScaffoldException {
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			// plugin.xml carries no namespaces; a non-namespace-aware read keeps tag/attr matching simple.
			return factory.newDocumentBuilder()
					.parse(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new ScaffoldException("could not parse plugin.xml: " + e.getMessage());
		}
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof PluginXmlModel other)) {
			return false;
		}
		return new HashSet<GeneratedPackage>(generatedPackages).equals(new HashSet<GeneratedPackage>(other.generatedPackages))
				&& new HashSet<DynamicPackage>(dynamicPackages).equals(new HashSet<DynamicPackage>(other.dynamicPackages))
				&& new HashSet<Migrator>(migrators).equals(new HashSet<Migrator>(other.migrators))
				&& Objects.equals(terminal, other.terminal);
	}

	@Override
	public int hashCode() {
		return Objects.hash(new HashSet<GeneratedPackage>(generatedPackages), new HashSet<DynamicPackage>(dynamicPackages),
				new HashSet<Migrator>(migrators), terminal);
	}

	@Override
	public String toString() {
		return "PluginXmlModel[generated=" + generatedPackages + ", dynamic=" + dynamicPackages
				+ ", migrators=" + migrators + ", terminal=" + terminal + "]";
	}
}
