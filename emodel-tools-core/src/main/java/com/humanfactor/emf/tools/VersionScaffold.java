package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates the model-side skeleton for a new EModel version — the versioned
 * {@code .ecore} (and, for a generated version, the matching {@code .genmodel}) —
 * under the corpus directory layout
 * {@code <host>/<ModelName>/<version>/<base>.ecore} (see
 * docs/Library-Evolution-Test-Cases.md §4, step 1-2).
 *
 * <p>The skeleton is a minimal <b>valid</b> package: one root {@code EClass} with a
 * {@code name} attribute, carrying the conventional {@code name}/{@code nsURI}/
 * {@code nsPrefix}. The developer edits the Ecore to add the real schema, then (for a
 * generated version) reloads the genmodel and regenerates. The generated genmodel
 * matches the skeleton exactly so it codegens as-is before any edits.
 *
 * <p>UI-agnostic: no Maven, Eclipse, or EMF dependency, so the same engine backs the
 * Maven {@code add-version} goal and (later) an Eclipse wizard.
 */
public final class VersionScaffold {

	private VersionScaffold() {
	}

	/**
	 * Writes the Ecore (and optional genmodel) under {@code modelRoot}.
	 *
	 * @param spec      the (validated) inputs.
	 * @param modelRoot the corpus model root (e.g. {@code test.model/src/main/resources/model}).
	 * @param overwrite overwrite existing files instead of skipping them.
	 * @return the files written (absolute paths); files skipped because they exist and
	 *         {@code overwrite} is false are not included.
	 * @throws ScaffoldException on invalid input.
	 * @throws IOException       on a write failure.
	 */
	public static List<Path> generate(VersionSpec spec, Path modelRoot, boolean overwrite)
			throws ScaffoldException, IOException {

		Version version = Version.parse(spec.getVersion());
		validate(spec);

		Path versionDir = modelRoot.resolve(spec.getHost()).resolve(spec.getModelName()).resolve(version.toString());
		String base = spec.getModelFileBaseName();

		List<Path> written = new ArrayList<Path>();
		written.addAll(write(versionDir, base + ".ecore", renderEcore(spec), overwrite));
		if (spec.isGenerated()) {
			written.addAll(write(versionDir, base + ".genmodel", renderGenModel(spec), overwrite));
		}
		return written;
	}

	private static void validate(VersionSpec spec) throws ScaffoldException {
		requireIdentifierish("modelName", spec.getModelName());
		requireIdentifierish("rootClassName", spec.getRootClassName());
		if (spec.isGenerated()) {
			requirePackage("basePackage", spec.getBasePackage());
		}
	}

	// --- templates ---

	private static String renderEcore(VersionSpec spec) throws ScaffoldException {
		String rootClass = spec.getRootClassName();
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"")
				.append(" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"")
				.append(spec.getPackageName()).append("\" nsURI=\"").append(spec.getNsUri()).append("\"\n");
		sb.append("    nsPrefix=\"").append(spec.getNsPrefix()).append("\">\n");
		sb.append("  <eClassifiers xsi:type=\"ecore:EClass\" name=\"").append(rootClass).append("\">\n");
		sb.append("    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\"")
				.append(" eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n");
		sb.append("  </eClassifiers>\n");
		sb.append("</ecore:EPackage>\n");
		return sb.toString();
	}

	private static String renderGenModel(VersionSpec spec) throws ScaffoldException {
		String rootClass = spec.getRootClassName();
		String base = spec.getModelFileBaseName();
		String modelPluginID = spec.getBasePackage();
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<genmodel:GenModel xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"")
				.append(" xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\"\n");
		sb.append("    xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\" modelDirectory=\"/")
				.append(modelPluginID).append("/src\"\n");
		sb.append("    modelPluginID=\"").append(modelPluginID).append("\" modelName=\"").append(spec.getModelName())
				.append("\" importerID=\"org.eclipse.emf.importer.ecore\"\n");
		sb.append("    complianceLevel=\"5.0\" copyrightFields=\"false\">\n");
		sb.append("  <foreignModel>").append(base).append(".ecore</foreignModel>\n");
		sb.append("  <genPackages prefix=\"").append(spec.getModelName()).append("\" basePackage=\"")
				.append(spec.getBasePackage()).append("\" resource=\"XMI\"\n");
		sb.append("      disposableProviderFactory=\"true\" ecorePackage=\"").append(base).append(".ecore#/\">\n");
		sb.append("    <genClasses ecoreClass=\"").append(base).append(".ecore#//").append(rootClass).append("\">\n");
		sb.append("      <genFeatures createChild=\"false\" ecoreFeature=\"ecore:EAttribute ").append(base)
				.append(".ecore#//").append(rootClass).append("/name\"/>\n");
		sb.append("    </genClasses>\n");
		sb.append("  </genPackages>\n");
		sb.append("</genmodel:GenModel>\n");
		return sb.toString();
	}

	// --- file helpers ---

	private static List<Path> write(Path dir, String fileName, String content, boolean overwrite) throws IOException {
		Path file = dir.resolve(fileName);
		List<Path> written = new ArrayList<Path>();
		if (Files.exists(file) && !overwrite) {
			return written; // create-if-absent: never clobber hand edits
		}
		Files.createDirectories(dir);
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file.toAbsolutePath());
		return written;
	}

	private static void requireIdentifierish(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches("[A-Za-z_][A-Za-z0-9_]*")) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid identifier");
		}
	}

	private static void requirePackage(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid Java package name");
		}
	}
}
