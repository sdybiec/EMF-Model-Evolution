package com.humanfactor.emf.tools.project;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Reads an existing generated EMF model's {@code .ecore} (and optional {@code .genmodel}) and returns
 * the facts a brown-field adoption needs: the nsURI, package name, base Java package, model file
 * base name, whether it is generated, the derived host/nsURI-base, the root class, and any other
 * {@code .ecore} files it references (a multi-package model). JDK-only (DOM read).
 */
public final class ModelIntrospector {

	private ModelIntrospector() {
	}

	/** What an existing model looks like, for adoption. */
	public static final class ModelFacts {
		private final String ecoreFileName;
		private final String modelFileBaseName;
		private final String nsURI;
		private final String nsPrefix;
		private final String packageName;
		private final String modelName;
		private final String basePackage;
		private final boolean generated;
		private final String host;
		private final String nsUriBase;
		private final String rootClassName;
		private final List<String> referencedEcoreFiles;

		ModelFacts(String ecoreFileName, String modelFileBaseName, String nsURI, String nsPrefix, String packageName,
				String modelName, String basePackage, boolean generated, String host, String nsUriBase,
				String rootClassName, List<String> referencedEcoreFiles) {
			this.ecoreFileName = ecoreFileName;
			this.modelFileBaseName = modelFileBaseName;
			this.nsURI = nsURI;
			this.nsPrefix = nsPrefix;
			this.packageName = packageName;
			this.modelName = modelName;
			this.basePackage = basePackage;
			this.generated = generated;
			this.host = host;
			this.nsUriBase = nsUriBase;
			this.rootClassName = rootClassName;
			this.referencedEcoreFiles = referencedEcoreFiles;
		}

		public String getEcoreFileName() {
			return ecoreFileName;
		}

		/** The Ecore file's base name, used as the instance file extension by convention (e.g. {@code foo}). */
		public String getModelFileBaseName() {
			return modelFileBaseName;
		}

		public String getNsURI() {
			return nsURI;
		}

		public String getNsPrefix() {
			return nsPrefix;
		}

		/** The Ecore root {@code EPackage} name (e.g. {@code foo}). */
		public String getPackageName() {
			return packageName;
		}

		/** The model name: the genmodel {@code prefix}, else the capitalized package name (e.g. {@code Foo}). */
		public String getModelName() {
			return modelName;
		}

		/** The generated code's base Java package (from the genmodel), or empty if not generated. */
		public String getBasePackage() {
			return basePackage;
		}

		public boolean isGenerated() {
			return generated;
		}

		/** The nsURI authority (scheme + path stripped), e.g. {@code acme.com}. */
		public String getHost() {
			return host;
		}

		/** Best-effort nsURI base (the nsURI minus its last path segment). */
		public String getNsUriBase() {
			return nsUriBase;
		}

		public String getRootClassName() {
			return rootClassName;
		}

		/** Other {@code .ecore} files this model references (multi-package), excluding itself. */
		public List<String> getReferencedEcoreFiles() {
			return referencedEcoreFiles;
		}
	}

	private static final Pattern ECORE_REF = Pattern.compile("([A-Za-z0-9_.-]+\\.ecore)#");

	/**
	 * @param ecore    the living model's {@code .ecore} (required).
	 * @param genmodel the living model's {@code .genmodel}, or {@code null} if none.
	 */
	public static ModelFacts introspect(Path ecore, Path genmodel) throws ScaffoldException, IOException {
		if (ecore == null || !Files.isRegularFile(ecore)) {
			throw new ScaffoldException("ecore not found: " + ecore);
		}
		String ecoreXml = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		Element pkg = parse(ecoreXml);
		String nsURI = pkg.getAttribute("nsURI");
		String packageName = pkg.getAttribute("name");
		if (nsURI.isEmpty() || packageName.isEmpty()) {
			throw new ScaffoldException("Ecore root EPackage is missing nsURI/name: " + ecore);
		}
		String nsPrefix = pkg.getAttribute("nsPrefix");
		String ecoreFileName = ecore.getFileName().toString();
		String modelFileBaseName = stripExtension(ecoreFileName);
		String rootClassName = firstEClassName(pkg);
		List<String> referenced = referencedEcores(ecoreXml, ecoreFileName);

		String modelName = null;
		String basePackage = "";
		boolean generated = genmodel != null && Files.isRegularFile(genmodel);
		if (generated) {
			Element gm = parse(new String(Files.readAllBytes(genmodel), StandardCharsets.UTF_8));
			Element genPackage = firstChild(gm, "genPackages");
			if (genPackage != null) {
				String prefix = genPackage.getAttribute("prefix");
				if (!prefix.isEmpty()) {
					modelName = prefix;
				}
				basePackage = genPackage.getAttribute("basePackage");
			}
		}
		if (modelName == null || modelName.isEmpty()) {
			modelName = capitalize(packageName);
		}
		if (basePackage.isEmpty()) {
			// No genmodel (a dynamic, Ecore-only model) or a genPackage without basePackage: derive one from the
			// nsURI so the adopt still records a base package and the project reads as an EModel project. For a
			// dynamic model there is no generated code to align with, so any valid base package serves.
			basePackage = deriveBasePackage(nsURI, packageName);
		}

		return new ModelFacts(ecoreFileName, modelFileBaseName, nsURI, nsPrefix, packageName, modelName,
				basePackage, generated, ProjectLayout.corpusHost(dropLastSegment(nsURI)), dropLastSegment(nsURI),
				rootClassName, referenced);
	}

	/**
	 * A best-effort Java base package for a model whose genmodel does not supply one: the nsURI's authority in
	 * reverse-domain order (a leading {@code www} dropped) followed by its path segments <em>except the last</em>
	 * (which names the package/version), each lower-cased and reduced to a valid identifier — segments that can't
	 * be (e.g. a bare {@code 2002}) are dropped. E.g. {@code http://www.eclipse.org/emf/2002/Java} →
	 * {@code org.eclipse.emf}. Falls back to the root package name when nothing usable can be derived, so the
	 * result is always a non-empty, valid package.
	 */
	public static String deriveBasePackage(String nsURI, String packageName) {
		List<String> segments = new ArrayList<String>();
		String withoutScheme = nsURI.contains("://") ? nsURI.substring(nsURI.indexOf("://") + 3) : nsURI;
		String[] slashParts = withoutScheme.split("/");
		if (slashParts.length > 0 && !slashParts[0].isEmpty()) {
			String[] authority = slashParts[0].split("\\.");
			for (int i = authority.length - 1; i >= 0; i--) {
				String seg = identifierSegment(authority[i]);
				if (seg != null && !"www".equals(seg)) {
					segments.add(seg);
				}
			}
		}
		// Path segments between the authority and the last part (the last names the package/model or a version).
		for (int i = 1; i < slashParts.length - 1; i++) {
			String seg = identifierSegment(slashParts[i]);
			if (seg != null) {
				segments.add(seg);
			}
		}
		if (segments.isEmpty()) {
			String seg = identifierSegment(packageName);
			return seg == null ? "model" : seg;
		}
		return String.join(".", segments);
	}

	/** {@code s} lower-cased and reduced to a valid Java identifier segment, or {@code null} if it can't be. */
	private static String identifierSegment(String s) {
		if (s == null) {
			return null;
		}
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = Character.toLowerCase(s.charAt(i));
			if (Character.isJavaIdentifierPart(c)) {
				sb.append(c);
			}
		}
		if (sb.length() == 0 || !Character.isJavaIdentifierStart(sb.charAt(0))) {
			return null; // empty, or starts with a digit (e.g. "2002") — not a usable package segment
		}
		return sb.toString();
	}

	private static String firstEClassName(Element pkg) {
		NodeList classifiers = pkg.getElementsByTagName("eClassifiers");
		for (int i = 0; i < classifiers.getLength(); i++) {
			Element classifier = (Element) classifiers.item(i);
			if ("ecore:EClass".equals(classifier.getAttribute("xsi:type"))
					&& !"true".equals(classifier.getAttribute("abstract"))) {
				return classifier.getAttribute("name");
			}
		}
		return null;
	}

	/**
	 * The names of the model's concrete (non-abstract) {@code EClass}es, in declaration order. Empty if the
	 * Ecore is unreadable or declares none — callers that want a concrete generated class to reference fall
	 * back accordingly.
	 */
	public static List<String> concreteEClassNames(Path ecore) throws ScaffoldException, IOException {
		List<String> names = new ArrayList<String>();
		if (ecore == null || !Files.isRegularFile(ecore)) {
			return names;
		}
		Element pkg = parse(new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8));
		NodeList classifiers = pkg.getElementsByTagName("eClassifiers");
		for (int i = 0; i < classifiers.getLength(); i++) {
			Element classifier = (Element) classifiers.item(i);
			if ("ecore:EClass".equals(classifier.getAttribute("xsi:type"))
					&& !"true".equals(classifier.getAttribute("abstract"))) {
				String name = classifier.getAttribute("name");
				if (!name.isEmpty()) {
					names.add(name);
				}
			}
		}
		return names;
	}

	private static List<String> referencedEcores(String ecoreXml, String selfFileName) {
		Set<String> refs = new LinkedHashSet<String>();
		Matcher m = ECORE_REF.matcher(ecoreXml);
		while (m.find()) {
			String file = m.group(1);
			if (!file.equals(selfFileName)) {
				refs.add(file);
			}
		}
		return new ArrayList<String>(refs);
	}

	private static Element firstChild(Element parent, String tag) {
		NodeList children = parent.getElementsByTagName(tag);
		for (int i = 0; i < children.getLength(); i++) {
			Node node = children.item(i);
			if (node instanceof Element) {
				return (Element) node;
			}
		}
		return null;
	}

	/** The nsURI with its last path segment removed, e.g. {@code http://acme.com/foo} -> {@code http://acme.com}. */
	private static String dropLastSegment(String nsUri) {
		String trimmed = nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
		int slash = trimmed.lastIndexOf('/');
		return slash > trimmed.indexOf("://") + 2 ? trimmed.substring(0, slash) : trimmed;
	}

	private static String capitalize(String s) {
		return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private static String stripExtension(String name) {
		int dot = name.lastIndexOf('.');
		return dot < 0 ? name : name.substring(0, dot);
	}

	private static Element parse(String xml) throws ScaffoldException {
		try {
			// Namespace-unaware so xsi:type / prefix attributes are readable literally.
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			return factory.newDocumentBuilder()
					.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
					.getDocumentElement();
		} catch (Exception e) {
			throw new ScaffoldException("could not parse XML: " + e.getMessage());
		}
	}
}
