package com.humanfactor.emf.tools.scaffold;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.humanfactor.emf.tools.identity.PackageCoordinate;

/**
 * Renders the authoring artifacts a brown-field model is missing so the standard flow
 * ({@code freeze-and-bump}, {@code new-migrator}) works against it: the
 * {@code Base<Model>VersionCopier} (the base class every per-step copier extends, matching the
 * default {@link MigratorSpec#getCopierBaseClass()}) and the {@code <Model>EvolutionBuilder} (the
 * scan-derived class that declares the lineage) — neither of which an existing model has yet.
 * JDK-only string rendering, same pattern as {@link MigratorScaffold}.
 */
public final class AdoptionScaffold {

	private AdoptionScaffold() {
	}

	/** The {@code Base<Model>VersionCopier} class name (matches the scaffold default copier base). */
	public static String baseCopierClassName(String modelName) {
		return "Base" + modelName + "VersionCopier";
	}

	/**
	 * Renders the base copier source for {@code modelName} in {@code <basePackage>.upgrade}. Its version
	 * metadata extractor offsets are derived from {@code nsUriVersionPrefix} (the nsURI shared by every
	 * version, minus the version segment), the same way the {@code <Model>EvolutionBuilder} derives
	 * them, so both read the version from the right nsURI segment even for a deeper nsURI path.
	 */
	public static String renderBaseCopier(String modelName, String basePackage, String nsUriVersionPrefix) {
		String className = baseCopierClassName(modelName);
		String packageId = lastSegment(nsUriVersionPrefix);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(basePackage).append(".upgrade;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModel;\n");
		sb.append("import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor;\n");
		sb.append("import com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor."
				+ "TrailingSegmentMetadataExtractor;\n");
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
		sb.append("\t\t\t// Read the version from the nsURI's trailing segments, e.g. ").append(nsUriVersionPrefix)
				.append("/1.0.0 -> packageId '").append(packageId)
				.append("' (second-to-last segment), version '1.0.0' (last segment).\n");
		sb.append("\t\t\textractor = new TrailingSegmentMetadataExtractor();\n");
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
	public static Path generateBaseCopier(String modelName, String basePackage, String nsUriVersionPrefix,
			Path outputDirectory, boolean overwrite) throws IOException {
		Path file = outputDirectory.resolve((basePackage + ".upgrade").replace('.', '/'))
				.resolve(baseCopierClassName(modelName) + ".java");
		if (Files.exists(file) && !overwrite) {
			return null;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, renderBaseCopier(modelName, basePackage, nsUriVersionPrefix).getBytes(StandardCharsets.UTF_8));
		return file.toAbsolutePath();
	}

	/** The {@code <Model>EvolutionBuilder} class name. */
	public static String evolutionBuilderClassName(String modelName) {
		return modelName + "EvolutionBuilder";
	}

	/** The {@code <Model>EvolutionOverlay} class name (the authored option/content-handler overlay). */
	public static String evolutionOverlayClassName(String modelName) {
		return modelName + "EvolutionOverlay";
	}

	/**
	 * Renders the authored {@code <Model>EvolutionOverlay} — the seed with no generated {@code Resource} to
	 * reconcile with (so the overlay owns the save options too). Delegates to
	 * {@link #renderEvolutionOverlay(String, String, boolean)}.
	 */
	public static String renderEvolutionOverlay(String modelName, String basePackage) {
		return renderEvolutionOverlay(modelName, basePackage, false);
	}

	/**
	 * Renders the authored {@code <Model>EvolutionOverlay} in {@code <basePackage>.builder} — the home for the
	 * {@code ResourceFactory} load/save options and any extra pattern content handlers that an EMF project's
	 * metadata cannot express (see {@code docs/EModel-Evolution-Authority-Design.md}). Seeded so behaviour is
	 * sensible until edited, and consumed by the generated {@code <Model>EvolutionBuilder}.
	 *
	 * <p><b>Reconciling with a generated {@code <Model>ResourceImpl}.</b> When {@code generatesResourceClasses}
	 * is true — the genmodel's {@code resource} type is Basic/XML/XMI, so EMF generates a {@code ResourceFactory}
	 * / {@code Resource} the developer may customise — the overlay <em>defers the output options that Resource
	 * owns</em> (encoding etc.) to it: at migration the generated Resource's {@code getDefaultSaveOptions()} apply
	 * as the base and the overlay leaves save options empty rather than clobbering them. The overlay still seeds
	 * the <em>migration-specific</em> load options (tolerate an old instance's dropped features; defer idref),
	 * which the generated Resource would not set. When false — no generated Resource — the overlay is the sole
	 * surface and seeds the save encoding too.
	 */
	public static String renderEvolutionOverlay(String modelName, String basePackage,
			boolean generatesResourceClasses) {
		String cls = evolutionOverlayClassName(modelName);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(basePackage).append(".builder;\n\n");
		for (String imp : new String[] { "java.util.ArrayList", "java.util.Collections", "java.util.List",
				"com.humanfactor.emf.emodel.LoadOptionKeyType",
				"com.humanfactor.emf.emodel.OptionDataType",
				"com.humanfactor.emf.emodel.SaveOptionKeyType",
				"com.humanfactor.emf.emodel.evolutionbuilder.ContentHandlerDefinition",
				"com.humanfactor.emf.emodel.evolutionbuilder.DefaultEvolutionOptionOverlay",
				"com.humanfactor.emf.emodel.evolutionbuilder.EvolutionOverlay",
				"com.humanfactor.emf.emodel.evolutionbuilder.OptionKeyDefinition",
				"com.humanfactor.emf.emodel.evolutionbuilder.SerializationOptionDefinition" }) {
			sb.append("import ").append(imp).append(";\n");
		}
		sb.append("\n/**\n");
		sb.append(" * Authored overlay for the ").append(modelName)
				.append(" evolution: the ResourceFactory load/save options and any\n");
		sb.append(" * extra pattern content handlers that project metadata cannot express. Generated by\n");
		sb.append(" * emodel:adopt seeded with the framework defaults; edit the marked sections to customise.\n");
		sb.append(" * The ").append(evolutionBuilderClassName(modelName)).append(" consumes this overlay.\n */\n");
		sb.append("public class ").append(cls).append(" implements EvolutionOverlay {\n\n");

		sb.append("\t@Override\n");
		sb.append("\tpublic List<OptionKeyDefinition> loadOptionKeys() {\n");
		sb.append("\t\tList<OptionKeyDefinition> keys = new ArrayList<OptionKeyDefinition>(\n");
		sb.append("\t\t\t\tDefaultEvolutionOptionOverlay.INSTANCE.loadOptionKeys());\n");
		sb.append("\t\t// Add or remove load options here to customise this model's ResourceFactory load behaviour.\n");
		sb.append("\t\treturn keys;\n\t}\n\n");

		sb.append("\t@Override\n");
		sb.append("\tpublic List<OptionKeyDefinition> saveOptionKeys() {\n");
		sb.append("\t\tList<OptionKeyDefinition> keys = new ArrayList<OptionKeyDefinition>(\n");
		sb.append("\t\t\t\tDefaultEvolutionOptionOverlay.INSTANCE.saveOptionKeys());\n");
		sb.append("\t\t// Add or remove save options here to customise this model's ResourceFactory save behaviour.\n");
		sb.append("\t\treturn keys;\n\t}\n\n");

		sb.append("\t@Override\n");
		sb.append("\tpublic List<SerializationOptionDefinition> loadOptions() {\n");
		sb.append("\t\tList<SerializationOptionDefinition> options = new ArrayList<SerializationOptionDefinition>();\n");
		sb.append("\t\t// The load options applied when reading each version during migration. These defaults tolerate\n");
		sb.append("\t\t// an older instance's features the schema no longer declares and defer idref resolution; set the\n");
		sb.append("\t\t// value, add options (any LoadOptionKeyType), or clear the list to apply none.\n");
		sb.append("\t\toptions.add(SerializationOptionDefinition.of(\n");
		sb.append("\t\t\t\tLoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, OptionDataType.BOOLEAN, \"true\"));\n");
		sb.append("\t\toptions.add(SerializationOptionDefinition.of(\n");
		sb.append("\t\t\t\tLoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION, OptionDataType.BOOLEAN, \"true\"));\n");
		sb.append("\t\treturn options;\n\t}\n\n");

		sb.append("\t@Override\n");
		sb.append("\tpublic List<SerializationOptionDefinition> saveOptions() {\n");
		sb.append("\t\tList<SerializationOptionDefinition> options = new ArrayList<SerializationOptionDefinition>();\n");
		if (generatesResourceClasses) {
			sb.append("\t\t// This model generates a ").append(modelName)
					.append("ResourceImpl — it owns the save options (e.g. encoding) via its\n");
			sb.append("\t\t// getDefaultSaveOptions(), which apply as the base at migration. The overlay leaves save\n");
			sb.append("\t\t// options empty so it does NOT override your generated Resource; add one here ONLY to\n");
			sb.append("\t\t// override the generated Resource's output specifically during migration.\n");
		} else {
			sb.append("\t\t// The save options applied when writing the migrated resource. Write UTF-8 by default; set the\n");
			sb.append("\t\t// value or add options (any SaveOptionKeyType) here.\n");
			sb.append("\t\toptions.add(SerializationOptionDefinition.of(\n");
			sb.append("\t\t\t\tSaveOptionKeyType.OPTION_ENCODING, OptionDataType.STRING, \"UTF-8\"));\n");
		}
		sb.append("\t\treturn options;\n\t}\n\n");

		sb.append("\t@Override\n");
		sb.append("\tpublic List<ContentHandlerDefinition> contentHandlers() {\n");
		sb.append("\t\t// The builder always registers the primary handler derived from its nsURI pattern; declare\n");
		sb.append("\t\t// any ADDITIONAL pattern content handlers here (e.g. a legacy nsURI read as XML).\n");
		sb.append("\t\treturn Collections.emptyList();\n\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Writes the {@code <Model>EvolutionOverlay} with no generated {@code Resource} to reconcile with.
	 * Delegates to {@link #generateEvolutionOverlay(String, String, Path, boolean, boolean)}.
	 */
	public static Path generateEvolutionOverlay(String modelName, String basePackage, Path outputDirectory,
			boolean overwrite) throws IOException {
		return generateEvolutionOverlay(modelName, basePackage, outputDirectory, overwrite, false);
	}

	/**
	 * Writes the {@code <Model>EvolutionOverlay} under {@code <outputDirectory>/<basePackage>/builder/}, seeding
	 * it per {@link #renderEvolutionOverlay(String, String, boolean) generatesResourceClasses} (whether the
	 * genmodel generates a {@code Resource} whose save options the overlay should defer to). Returns the file
	 * written, or {@code null} if it already existed and {@code overwrite} is false.
	 */
	public static Path generateEvolutionOverlay(String modelName, String basePackage, Path outputDirectory,
			boolean overwrite, boolean generatesResourceClasses) throws IOException {
		Path file = outputDirectory.resolve((basePackage + ".builder").replace('.', '/'))
				.resolve(evolutionOverlayClassName(modelName) + ".java");
		if (Files.exists(file) && !overwrite) {
			return null;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, renderEvolutionOverlay(modelName, basePackage, generatesResourceClasses)
				.getBytes(StandardCharsets.UTF_8));
		return file.toAbsolutePath();
	}

	/**
	 * Renders the scan-derived {@code <Model>EvolutionBuilder} in {@code <basePackage>.builder} — the
	 * class that declares the lineage. It discovers every version from the model directory and every
	 * migrator from {@code <basePackage>.migrator}, so adding a version needs no edit here.
	 *
	 * @param nsUriVersionPrefix the nsURI shared by every version, minus the version segment (e.g.
	 *        {@code http://acme.com/foo}); its last segment is the {@code packageId} the framework reads
	 *        from each nsURI, and the extractor offsets are derived from its depth.
	 * @param projectName        the runtime artifact/bundle that ships the model resources (scanned in
	 *        standalone mode); point it at wherever your model ships.
	 */
	public static String renderEvolutionBuilder(String modelName, String basePackage, String nsUriVersionPrefix,
			String modelFileExtension, String initialVersion, String projectName) {
		return renderEvolutionBuilder(modelName, basePackage, nsUriVersionPrefix, modelFileExtension, initialVersion,
				Collections.singletonList(projectName), false);
	}

	/**
	 * As {@link #renderEvolutionBuilder(String, String, String, String, String, String)}, but the
	 * generated {@code getProjectNames()} lists <b>every</b> project that ships this model's resources —
	 * the living project (the tip) and the legacy project (the frozen snapshots) in an Option B split, so
	 * the runtime scan aggregates the packages across both bundles. See
	 * {@code docs/EModel-Living-Legacy-Split-Design.md}.
	 */
	public static String renderEvolutionBuilder(String modelName, String basePackage, String nsUriVersionPrefix,
			String modelFileExtension, String initialVersion, List<String> projectNames) {
		return renderEvolutionBuilder(modelName, basePackage, nsUriVersionPrefix, modelFileExtension, initialVersion,
				projectNames, false);
	}

	/**
	 * As {@link #renderEvolutionBuilder(String, String, String, String, String, java.util.List)}, but
	 * when {@code versionFreeBaseline} is {@code true} the generated builder declares the living tip's
	 * <em>version-free</em> nsURI ({@code nsUriVersionPrefix} itself) at the baseline {@code
	 * initialVersion} — the brown-field <b>Strategy A</b> case. It wraps the segment extractor in a
	 * {@link com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.BaselineMetadataExtractor}
	 * (so the version-free tip is scanned as the baseline version rather than mis-read from a namespace
	 * with no version segment) and widens the content-handler nsURI pattern to admit the bare tip nsURI
	 * alongside the versioned corpus {@code freeze-and-bump} adds later. Every EModel then carries a
	 * version even though the tip's nsURI does not encode one.
	 */
	public static String renderEvolutionBuilder(String modelName, String basePackage, String nsUriVersionPrefix,
			String modelFileExtension, String initialVersion, List<String> projectNames, boolean versionFreeBaseline) {
		String cls = evolutionBuilderClassName(modelName);
		String packageId = lastSegment(nsUriVersionPrefix);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(basePackage).append(".builder;\n\n");
		List<String> imports = new ArrayList<String>(java.util.Arrays.asList(
				"java.util.ArrayList", "java.util.Collections", "java.util.List",
				"com.humanfactor.emf.emodel.VersionedEPackageDescriptor",
				"com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException",
				"com.humanfactor.emf.emodel.evolutionbuilder.BaseEvolutionBuilder",
				"com.humanfactor.emf.emodel.evolutionbuilder.ContentHandlerDefinition",
				"com.humanfactor.emf.emodel.evolutionbuilder.EvolutionOptionOverlay",
				"com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException",
				"com.humanfactor.emf.emodel.packageevolution.factory.VersionedEPackageEvolutionBuilder",
				"com.humanfactor.emf.emodel.packageevolution.factory.directory.EPackageEvolutionBuilderFactory",
				"com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.MetadataExtractor",
				"com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.TrailingSegmentMetadataExtractor",
				"com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginEPackageEvolutionBuilder",
				"com.humanfactor.emf.emodel.packageevolution.factory.plugin.PluginXMLScanningEPackageEvolutionBuilderFactory",
				"com.humanfactor.emf.upgrade.VersionException",
				"com.humanfactor.emf.upgrade.VersionIdentifier"));
		if (versionFreeBaseline) {
			// Strategy A declares the version-free tip at the baseline via a BaselineMetadataExtractor.
			imports.add("com.humanfactor.emf.emodel.packageevolution.factory.metadataextractor.BaselineMetadataExtractor");
			Collections.sort(imports);
		}
		for (String imp : imports) {
			sb.append("import ").append(imp).append(";\n");
		}
		sb.append("\n/**\n");
		sb.append(" * Builds the EModelEvolution for the ").append(modelName)
				.append(" model - the lineage of versions and the\n");
		sb.append(" * migrators between them. Fully scan-derived: adding a version (add-version + new-migrator)\n");
		sb.append(" * needs no edit here. Generated by emodel:adopt; adjust getProjectNames() to wherever your\n");
		sb.append(" * model resources ship at runtime.\n */\n");
		sb.append("public class ").append(cls).append(" extends BaseEvolutionBuilder {\n\n");
		sb.append("\tprivate static final String PACKAGE_ID = \"").append(packageId).append("\";\n");
		sb.append("\tprivate static final String MIGRATOR_PACKAGE = \"").append(basePackage).append(".migrator\";\n");
		sb.append("\tprivate static final String NS_URI_VERSION_PREFIX = \"").append(nsUriVersionPrefix)
				.append("\";\n");
		sb.append("\tprivate static final String MODEL_FILE_EXTENSION = \"").append(modelFileExtension)
				.append("\";\n");
		if (versionFreeBaseline) {
			sb.append("\t/** Strategy A: the version-free living nsURI (NS_URI_VERSION_PREFIX) is declared as this version. */\n");
			sb.append("\tprivate static final String BASELINE_VERSION = \"").append(initialVersion).append("\";\n");
		}
		sb.append("\n");
		sb.append("\tpublic VersionIdentifier initialVersion;\n\n");
		sb.append("\tpublic ").append(cls).append("() {\n");
		sb.append("\t\ttry {\n");
		sb.append("\t\t\tinitialVersion = new VersionIdentifier(\"").append(initialVersion).append("\");\n");
		sb.append("\t\t} catch (VersionException e) {\n");
		sb.append("\t\t\tthrow new IllegalStateException(\"Bad initial version literal\", e);\n");
		sb.append("\t\t}\n\t}\n\n");
		sb.append("\t/** The authored options / extra content handlers this model declares (edit ")
				.append(evolutionOverlayClassName(modelName)).append("). */\n");
		sb.append("\tprivate final ").append(evolutionOverlayClassName(modelName)).append(" overlay = new ")
				.append(evolutionOverlayClassName(modelName)).append("();\n\n");
		sb.append("\tprivate final EPackageEvolutionBuilderFactory scanningFactory = "
				+ "new PluginXMLScanningEPackageEvolutionBuilderFactory() {\n\n");
		sb.append("\t\t@Override\n");
		sb.append("\t\tpublic List<VersionedEPackageEvolutionBuilder> createPackageEvolutionBuilders(String packageId)\n");
		sb.append("\t\t\t\tthrows EPackageEvolutionFactoryException {\n");
		sb.append("\t\t\tVersionedEPackageEvolutionBuilder builder = new PluginEPackageEvolutionBuilder("
				+ "getProjectNames(),\n");
		sb.append("\t\t\t\t\tgetMetadataExtractor(packageId), packageId);\n");
		sb.append("\t\t\treturn Collections.singletonList(builder);\n\t\t}\n\n");
		sb.append("\t\t@Override\n");
		sb.append("\t\tprotected List<String> getProjectNames() {\n");
		sb.append("\t\t\tList<String> projectNames = new ArrayList<String>();\n");
		for (String projectName : projectNames) {
			sb.append("\t\t\tprojectNames.add(\"").append(projectName).append("\");\n");
		}
		sb.append("\t\t\treturn projectNames;\n\t\t}\n\n");
		sb.append("\t\t@Override\n");
		sb.append("\t\tprotected MetadataExtractor getMetadataExtractor(String packageId) {\n");
		if (versionFreeBaseline) {
			// Declare the version-free tip at BASELINE_VERSION; the trailing-segment extractor handles every
			// versioned corpus nsURI freeze-and-bump adds later, at whatever depth.
			sb.append("\t\t\tMetadataExtractor segments = new TrailingSegmentMetadataExtractor();\n");
			sb.append("\t\t\ttry {\n");
			sb.append("\t\t\t\treturn new BaselineMetadataExtractor(segments, NS_URI_VERSION_PREFIX, BASELINE_VERSION);\n");
			sb.append("\t\t\t} catch (VersionException e) {\n");
			sb.append("\t\t\t\tthrow new IllegalStateException(\"Bad baseline version literal\", e);\n");
			sb.append("\t\t\t}\n\t\t}\n");
		} else {
			sb.append("\t\t\treturn new TrailingSegmentMetadataExtractor();\n\t\t}\n");
		}
		sb.append("\t};\n\n");
		sb.append("\t@Override\n");
		sb.append("\tpublic EPackageEvolutionBuilderFactory getPackageEvolutionBuilderFactory() {\n");
		sb.append("\t\treturn scanningFactory;\n\t}\n\n");
		sb.append("\t@Override\n");
		sb.append("\tprotected String[] getPackageIds() {\n");
		sb.append("\t\treturn new String[] { PACKAGE_ID };\n\t}\n\n");
		sb.append("\t@Override\n");
		sb.append("\tpublic String getNSURIRegExPattern() {\n");
		if (versionFreeBaseline) {
			// Admit the bare (version-free) tip nsURI as well as any versioned corpus entry.
			sb.append("\t\treturn \"(?:\" + java.util.regex.Pattern.quote(NS_URI_VERSION_PREFIX) "
					+ "+ \"(?:/\\\\d+\\\\.\\\\d+\\\\.\\\\d+)?)$\";\n\t}\n\n");
		} else {
			sb.append("\t\treturn NS_URI_VERSION_PREFIX + \"/\\\\d+\\\\.\\\\d+\\\\.\\\\d+$\";\n\t}\n\n");
		}
		sb.append("\t@Override\n");
		sb.append("\tpublic void buildEModels() throws VersionedEPackageException {\n");
		sb.append("\t\tbuildEModelsFromScan(PACKAGE_ID, MIGRATOR_PACKAGE);\n\t}\n\n");
		sb.append("\t@Override\n");
		sb.append("\tprotected String getFileExtension(VersionedEPackageDescriptor descriptor) {\n");
		sb.append("\t\treturn MODEL_FILE_EXTENSION;\n\t}\n\n");
		// Wire the authored overlay: options come from it, and its content handlers are appended to the
		// primary handler the base builder derives from getNSURIRegExPattern().
		sb.append("\t@Override\n");
		sb.append("\tprotected EvolutionOptionOverlay getOptionOverlay() {\n");
		sb.append("\t\treturn overlay;\n\t}\n\n");
		sb.append("\t@Override\n");
		sb.append("\tprotected List<ContentHandlerDefinition> getContentHandlerDefinitions() {\n");
		sb.append("\t\tList<ContentHandlerDefinition> defs = new ArrayList<ContentHandlerDefinition>("
				+ "super.getContentHandlerDefinitions());\n");
		sb.append("\t\tdefs.addAll(overlay.contentHandlers());\n");
		sb.append("\t\treturn defs;\n\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Writes the evolution builder under {@code <outputDirectory>/<basePackage>/builder/}. Returns the
	 * file written, or {@code null} if it already existed and {@code overwrite} is false.
	 */
	public static Path generateEvolutionBuilder(String modelName, String basePackage, String nsUriVersionPrefix,
			String modelFileExtension, String initialVersion, String projectName, Path outputDirectory,
			boolean overwrite) throws IOException {
		return generateEvolutionBuilder(modelName, basePackage, nsUriVersionPrefix, modelFileExtension, initialVersion,
				projectName, outputDirectory, overwrite, false);
	}

	/**
	 * As {@link #generateEvolutionBuilder(String, String, String, String, String, String, Path,
	 * boolean)}, but declares the version-free living tip at {@code initialVersion} (Strategy A) when
	 * {@code versionFreeBaseline} is {@code true}. See
	 * {@link #renderEvolutionBuilder(String, String, String, String, String, java.util.List, boolean)}.
	 */
	public static Path generateEvolutionBuilder(String modelName, String basePackage, String nsUriVersionPrefix,
			String modelFileExtension, String initialVersion, String projectName, Path outputDirectory,
			boolean overwrite, boolean versionFreeBaseline) throws IOException {
		Path file = outputDirectory.resolve((basePackage + ".builder").replace('.', '/'))
				.resolve(evolutionBuilderClassName(modelName) + ".java");
		if (Files.exists(file) && !overwrite) {
			return null;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, renderEvolutionBuilder(modelName, basePackage, nsUriVersionPrefix, modelFileExtension,
				initialVersion, Collections.singletonList(projectName), versionFreeBaseline)
						.getBytes(StandardCharsets.UTF_8));
		return file.toAbsolutePath();
	}

	/** The last path segment of an nsURI (the framework's {@code packageId}), e.g. {@code foo}. */
	public static String lastSegment(String nsUri) {
		String trimmed = nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
		int slash = trimmed.lastIndexOf('/');
		return slash < 0 ? trimmed : trimmed.substring(slash + 1);
	}

	/** Drops a single trailing {@code /} from an nsURI (e.g. {@code http://acme.com/foo/} -&gt; {@code …/foo}). */
	public static String stripTrailingSlash(String nsUri) {
		return nsUri != null && nsUri.endsWith("/") ? nsUri.substring(0, nsUri.length() - 1) : nsUri;
	}

	/**
	 * Whether the model's nsURI is a <b>version-free</b> baseline (Strategy A green-field adoption): its last
	 * path segment does not parse as a {@link Version}. This is the <em>authoritative</em> classification — both
	 * the {@code adopt} mojo and the Adopt wizard must call it so a given model is never classified version-free
	 * by one surface and versioned by the other (previously the wizard used a looser {@code \d+\.\d+\.\d+} regex
	 * that disagreed with {@code Version.parse} on 2-part or qualifier'd versions).
	 */
	public static boolean isVersionFree(String nsUri) {
		return PackageCoordinate.isVersionFree(nsUri);
	}

	/**
	 * The nsURI version prefix the scaffolding keys off: the whole nsURI (minus a trailing slash) when it is a
	 * version-free baseline, else its {@code nsUriBase} (the nsURI with the version segment removed).
	 */
	public static String versionPrefix(String nsUri, String nsUriBase) {
		return isVersionFree(nsUri) ? stripTrailingSlash(nsUri) : nsUriBase;
	}

	/**
	 * The version prefix of a concrete nsURI, derived <b>from the nsURI itself</b>: the nsURI minus a trailing
	 * version segment (kept as-is when the last segment is not a version). Convention-independent — unlike
	 * {@code <nsUriBase>/<modelName>}, it is correct when the nsURI's package segment differs from the model
	 * name (brown-field, e.g. {@code …/extlibrary.ecore/2.0.0} → {@code …/extlibrary.ecore}, whose last segment
	 * {@code extlibrary.ecore} is the runtime {@code packageId}, not the model name {@code EXTLibrary}).
	 */
	public static String nsUriVersionPrefixOf(String nsUri) {
		return PackageCoordinate.versionPrefixOf(nsUri);
	}

	/**
	 * The conventional, versioned nsURI for {@code oldNsUri} at {@code version} under brown-field
	 * Strategy B: the nsURI's {@code <base>/<segment>} with {@code /version} as its last segment
	 * ({@code http://acme.com/foo} + {@code 1.0.0} → {@code http://acme.com/foo/1.0.0}). Any existing
	 * trailing version segment is <b>replaced</b>, not appended to, so re-versioning an already-versioned
	 * nsURI stays well-formed ({@code .../foo/1.0.0} + {@code 2.0.0} → {@code .../foo/2.0.0}, never
	 * {@code .../foo/1.0.0/2.0.0}); a re-version to the same version is a no-op.
	 */
	public static String conventionalNsUri(String oldNsUri, String version) {
		return stripTrailingSlash(PackageCoordinate.versionPrefixOf(oldNsUri)) + "/" + version;
	}

	/**
	 * Re-versions an existing {@code .ecore}'s root {@code EPackage} nsURI (brown-field Strategy B):
	 * rewrites the {@code nsURI="oldNsUri"} attribute to {@code newNsUri} in place. <b>Destructive</b>
	 * to the model's identity (callers must regenerate the model afterward), but idempotent — a no-op
	 * if the file does not contain {@code nsURI="oldNsUri"} (e.g. already re-versioned). Returns
	 * {@code true} if the file was changed.
	 */
	public static boolean rewriteEcoreNsUri(Path ecore, String oldNsUri, String newNsUri) throws IOException {
		String xml = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		String needle = "nsURI=\"" + oldNsUri + "\"";
		if (oldNsUri.equals(newNsUri) || !xml.contains(needle)) {
			return false;
		}
		String updated = xml.replace(needle, "nsURI=\"" + newNsUri + "\"");
		Files.write(ecore, updated.getBytes(StandardCharsets.UTF_8));
		return true;
	}
}
