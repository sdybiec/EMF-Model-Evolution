package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Renders the authoring artifacts a brown-field model is missing so the standard flow
 * ({@code freeze-and-bump}, {@code new-migrator}) works against it. Today that is the
 * {@code Base<Model>VersionCopier} — the base class every per-step copier extends, matching the
 * default {@link MigratorSpec#getCopierBaseClass()} — which an existing model has no reason to have
 * yet. JDK-only string rendering, same pattern as {@link MigratorScaffold}.
 */
public final class AdoptionScaffold {

	private AdoptionScaffold() {
	}

	/** The {@code Base<Model>VersionCopier} class name (matches the scaffold default copier base). */
	public static String baseCopierClassName(String modelName) {
		return "Base" + modelName + "VersionCopier";
	}

	/** Renders the base copier source for {@code modelName} in {@code <basePackage>.upgrade}. */
	public static String renderBaseCopier(String modelName, String basePackage) {
		String className = baseCopierClassName(modelName);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(basePackage).append(".upgrade;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
		sb.append("import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;\n");
		sb.append("import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.URISegmentMetadataExtractor;\n");
		sb.append("import com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier;\n\n");
		sb.append("/**\n");
		sb.append(" * Base copier for ").append(modelName).append(" version steps. It matches source and target\n");
		sb.append(" * features by name and reads the version from the root nsURI. Each per-step copier extends\n");
		sb.append(" * this and overrides only the hooks its schema delta requires (copyAttribute, copyContainment,\n");
		sb.append(" * finalize, getTargetEPackage).\n");
		sb.append(" */\n");
		sb.append("public abstract class ").append(className).append(" extends NameMatchingVersionCopier {\n\n");
		sb.append("\tprivate static final long serialVersionUID = 1L;\n\n");
		sb.append("\tprivate MetadataExtractor extractor;\n\n");
		sb.append("\tpublic ").append(className).append("(EModel targetEModel) {\n");
		sb.append("\t\tsuper(targetEModel);\n");
		sb.append("\t}\n\n");
		sb.append("\t@Override\n");
		sb.append("\tprotected MetadataExtractor getMetadataExtractor() {\n");
		sb.append("\t\tif (extractor == null) {\n");
		sb.append("\t\t\t// Read the version from URI path segment 1, e.g. .../").append(modelName)
				.append("/1.0.0 -> 1.0.0\n");
		sb.append("\t\t\textractor = new URISegmentMetadataExtractor(0, 0, 1, \"http\");\n");
		sb.append("\t\t}\n");
		sb.append("\t\treturn extractor;\n");
		sb.append("\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Writes the base copier under {@code <outputDirectory>/<basePackage>/upgrade/}. Returns the file
	 * written, or {@code null} if it already existed and {@code overwrite} is false (idempotent,
	 * non-destructive).
	 */
	public static Path generateBaseCopier(String modelName, String basePackage, Path outputDirectory,
			boolean overwrite) throws IOException {
		Path file = outputDirectory.resolve((basePackage + ".upgrade").replace('.', '/'))
				.resolve(baseCopierClassName(modelName) + ".java");
		if (Files.exists(file) && !overwrite) {
			return null;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, renderBaseCopier(modelName, basePackage).getBytes(StandardCharsets.UTF_8));
		return file.toAbsolutePath();
	}
}
