package com.humanfactor.emf.tools.render;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies a {@link GenmodelModel}'s framework-managed stamps to a frozen {@code .genmodel} — the genmodel
 * analogue of {@link ManifestRenderer} / {@link BuildPropertiesRenderer}. Because a genmodel is a heavily
 * developer-owned file (the "hard case", design §13.4), there is no green-field {@code render}: {@link
 * #reconcile} makes only the targeted edits the model declares (genPackage-reference renames, the {@code
 * modelDirectory}, and the {@code modelPluginID} / {@code complianceLevel} attributes), preserving every other
 * byte. Purely textual, JDK-only — no EMF genmodel API (which would reflow the whole file). Idempotent for the
 * attribute stamps; the rename edits are applied once per freeze against the just-renamed packages.
 */
public final class GenmodelRenderer {

	private GenmodelRenderer() {
	}

	/** Applies the model's stamps to {@code genmodelXml} in a fixed order, returning the edited XML. */
	public static String reconcile(String genmodelXml, GenmodelModel model) {
		String xml = genmodelXml;
		xml = retargetGenPackageRefs(xml, model.genPackageRenames());
		xml = setAttribute(xml, "modelDirectory", model.modelDirectory());
		xml = setAttribute(xml, "modelPluginID", model.modelPluginID());
		xml = setAttribute(xml, "complianceLevel", model.complianceLevel());
		return xml;
	}

	/**
	 * Re-points a genmodel's package-qualified intra-references to the frozen packages' new names. A genmodel
	 * names a {@code GenFeature}/{@code GenClass} inside itself by a fragment that paths through the
	 * <em>gen-package</em> name (which mirrors the Ecore package name) — e.g. {@code
	 * labelFeature="#//extlibrary/Book/title"}. After the frozen Ecore's root package is renamed ({@code
	 * extlibrary} → {@code extlibrary210}), those references still name the old package and would not resolve.
	 * This rewrites each bare {@code #//<oldName>} fragment (anchored on the opening quote, so a {@code
	 * <file>.ecore#//Class} reference — whose fragment is a class name, not a package name — is left untouched)
	 * to {@code #//<newName>}.
	 */
	private static String retargetGenPackageRefs(String genmodelXml, Map<String, String> renames) {
		String xml = genmodelXml;
		for (Map.Entry<String, String> rename : renames.entrySet()) {
			xml = xml.replace("\"#//" + rename.getKey() + "/", "\"#//" + rename.getValue() + "/");
			xml = xml.replace("\"#//" + rename.getKey() + "\"", "\"#//" + rename.getValue() + "\"");
		}
		return xml;
	}

	/**
	 * Sets a {@code GenModel} attribute (e.g. {@code modelDirectory}, {@code modelPluginID}, {@code
	 * complianceLevel}) to {@code value}: replaces the existing {@code attr="..."} if present, else inserts it
	 * into the {@code <genmodel:GenModel>} open tag. Returns the XML unchanged when {@code value} is null/blank.
	 */
	private static String setAttribute(String genmodelXml, String attr, String value) {
		if (value == null || value.trim().isEmpty()) {
			return genmodelXml;
		}
		String v = value.trim();
		Matcher existing = Pattern.compile(attr + "=\"[^\"]*\"").matcher(genmodelXml);
		if (existing.find()) {
			return existing.replaceFirst(Matcher.quoteReplacement(attr + "=\"" + v + "\""));
		}
		Matcher root = Pattern.compile("<genmodel:GenModel\\b").matcher(genmodelXml);
		if (root.find()) {
			int at = root.end();
			return genmodelXml.substring(0, at) + " " + attr + "=\"" + v + "\"" + genmodelXml.substring(at);
		}
		return genmodelXml;
	}
}
