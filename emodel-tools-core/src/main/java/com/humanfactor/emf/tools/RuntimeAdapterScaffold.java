package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Renders a model's <b>runtime adapter</b>: a {@code <Model>Upgrade} facade that collapses the
 * upgrade wiring (bootstrap, evolution build, {@code UpgradingURIConverter}, version detection) into
 * a few calls, and a {@code <Model>BatchUpgradeConfigurer} that reuses it for {@code batch-upgrade}.
 * The facade is thin and regenerable — it defaults the seam the runtime tutorials teach, it does not
 * hide it. The wiring mirrors the tested corpus {@code LibraryBatchUpgradeConfigurer}.
 *
 * <p>JDK-only string rendering, same pattern as {@link MigratorScaffold}. It emits source that
 * compiles against the {@code emodel} runtime; the generated types themselves need the app's
 * classpath (framework runtime + the model's generated packages + its evolution builder).
 */
public final class RuntimeAdapterScaffold {

	private RuntimeAdapterScaffold() {
	}

	public static String facadeClassName(String modelName) {
		return modelName + "Upgrade";
	}

	public static String configurerClassName(String modelName) {
		return modelName + "BatchUpgradeConfigurer";
	}

	/**
	 * Renders {@code <Model>Upgrade} in {@code <basePackage>.runtime}. {@code evolutionBuilderFqn} is
	 * the model's generated evolution builder (e.g. {@code <basePackage>.upgrade.<Model>EvolutionBuilder})
	 * — the class that declares every version and migrator in the lineage.
	 */
	public static String renderFacade(String modelName, String basePackage, String nsURI, String fileExtension,
			String evolutionBuilderFqn) {
		return renderFacade(modelName, basePackage, nsURI, fileExtension, evolutionBuilderFqn,
				Collections.<String, String>emptyMap());
	}

	/**
	 * As {@link #renderFacade(String, String, String, String, String)}, plus a <b>legacy bridge</b>
	 * for brown-field Strategy B (re-versioning): {@code legacyNsUriToVersion} maps each pre-reversion
	 * nsURI (e.g. the old version-free {@code http://acme.com/foo}) to the version string it now
	 * resolves to (e.g. {@code 1.0.0}). The facade then (a) aliases each legacy nsURI to that version's
	 * package in the registry so old instances still parse, and (b) feeds each into the version
	 * extractor so they are detected and upgraded. Empty map ⇒ no bridge (Strategy A / green-field).
	 */
	public static String renderFacade(String modelName, String basePackage, String nsURI, String fileExtension,
			String evolutionBuilderFqn, Map<String, String> legacyNsUriToVersion) {
		boolean hasLegacy = legacyNsUriToVersion != null && !legacyNsUriToVersion.isEmpty();
		String cls = facadeClassName(modelName);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(basePackage).append(".runtime;\n\n");
		for (String imp : new String[] {
				"java.util.LinkedHashMap", "java.util.Map",
				"org.eclipse.emf.ecore.resource.Resource",
				"org.eclipse.emf.ecore.resource.ResourceSet",
				"org.eclipse.emf.ecore.resource.impl.ResourceSetImpl",
				"org.eclipse.emf.ecore.xmi.impl.RootXMLContentHandlerImpl",
				"com.humanfactor.emf.emodel.EModel",
				"com.humanfactor.emf.emodel.EModelEvolution",
				"com.humanfactor.emf.emodel.ResourceDescriptor",
				"com.humanfactor.emf.emodel.VersionedEPackageDescriptor",
				"com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory",
				"com.humanfactor.emf.emodel.registry.ClasspathMigratorScanner",
				"com.humanfactor.emf.emodel.registry.IMigrator",
				"com.humanfactor.emf.emodel.util.EModelEvolutionUtil",
				"com.humanfactor.emf.emodel.util.ResourceEvolutionSource",
				"com.humanfactor.emf.emodel.upgrade.EModelEvolutionModelUpgrader",
				"com.humanfactor.emf.emodel.upgrade.contenthandler.EvolutionVersionExtractorContentHandler",
				"com.humanfactor.emf.upgrade.IModelUpgrader",
				"com.humanfactor.emf.upgrade.UpgradingURIConverter",
				"com.humanfactor.emf.upgrade.ValidationPolicy",
				"com.humanfactor.emf.upgrade.VersionIdentifier",
				"com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup" }) {
			sb.append("import ").append(imp).append(";\n");
		}
		sb.append("import ").append(evolutionBuilderFqn).append(";\n\n");

		sb.append("/**\n * Runtime adapter for the ").append(modelName)
				.append(" model: turns a stock ResourceSet into one that transparently upgrades\n")
				.append(" * older-version instances to the current version on load. Generated — regenerate as the\n")
				.append(" * evolution grows. Drops to the raw UpgradingURIConverter seam under the hood.\n */\n");
		sb.append("public final class ").append(cls).append(" {\n\n");
		sb.append("\tpublic static final String NS_URI = \"").append(nsURI).append("\";\n");
		sb.append("\tpublic static final String FILE_EXTENSION = \"").append(fileExtension).append("\";\n");
		sb.append("\tprivate static final String MIGRATOR_PACKAGE = \"").append(basePackage).append(".migrator\";\n");
		sb.append("\t/**\n");
		sb.append("\t * Set {@code -D").append(basePackage).append(".evolution.resource=<classpath .evolution>} to\n");
		sb.append("\t * build the lineage by READING that resource instead of scanning the classpath — an opt-in for\n");
		sb.append("\t * large classpaths where the bundle scan is expensive. Unset (default): scan, unchanged.\n");
		sb.append("\t */\n");
		sb.append("\tpublic static final String EVOLUTION_RESOURCE_PROPERTY = \"").append(basePackage)
				.append(".evolution.resource\";\n\n");
		if (hasLegacy) {
			sb.append("\t/** Pre-reversion (Strategy B) nsURIs mapped to the version they now resolve to. */\n");
			sb.append("\tpublic static final Map<String, String> LEGACY_NS_URIS;\n");
			sb.append("\tstatic {\n");
			sb.append("\t\tMap<String, String> legacy = new LinkedHashMap<String, String>();\n");
			for (Map.Entry<String, String> alias : legacyNsUriToVersion.entrySet()) {
				sb.append("\t\tlegacy.put(\"").append(escape(alias.getKey())).append("\", \"")
						.append(escape(alias.getValue())).append("\");\n");
			}
			sb.append("\t\tLEGACY_NS_URIS = java.util.Collections.unmodifiableMap(legacy);\n");
			sb.append("\t}\n\n");
		}
		sb.append("\tprivate ").append(cls).append("() {\n\t}\n\n");

		sb.append("\t/** A fully-wired ResourceSet: getResource(oldUri, true) returns current-version objects. */\n");
		sb.append("\tpublic static ResourceSet upgradingResourceSet() throws Exception {\n");
		sb.append("\t\tResourceSet resourceSet = new ResourceSetImpl();\n");
		sb.append("\t\tinstall(resourceSet);\n");
		sb.append("\t\treturn resourceSet;\n\t}\n\n");

		sb.append("\t/** Wraps an existing, app-built ResourceSet in place so its loads upgrade (WARN policy). */\n");
		sb.append("\tpublic static void install(ResourceSet resourceSet) throws Exception {\n");
		sb.append("\t\tinstall(resourceSet, ValidationPolicy.WARN);\n\t}\n\n");

		sb.append("\tpublic static void install(ResourceSet resourceSet, ValidationPolicy policy) throws Exception {\n");
		sb.append("\t\tEModelEvolution evolution = evolution();\n");
		sb.append("\t\tif (System.getProperty(EVOLUTION_RESOURCE_PROPERTY) != null) {\n");
		sb.append("\t\t\t// Resource mode: no classpath scan. evolution() (ResourceEvolutionSource.load) already\n");
		sb.append("\t\t\t// wired the migrators from the class names in the .evolution file, and registerPackages()\n");
		sb.append("\t\t\t// below wires packages + resource factories. Only a pre-stage-2 file with no recorded\n");
		sb.append("\t\t\t// class names still needs the narrow migrator-package scan.\n");
		sb.append("\t\t\tif (ResourceEvolutionSource.needsMigratorScan(evolution)) {\n");
		sb.append("\t\t\t\twireMigrators();\n");
		sb.append("\t\t\t}\n");
		sb.append("\t\t} else {\n");
		sb.append("\t\t\tEModelRegistrySetup.initialize(resourceSet);\n");
		sb.append("\t\t}\n");
		sb.append("\t\tregisterPackages(resourceSet, evolution);\n");
		sb.append("\t\tresourceSet.setURIConverter(converter(resourceSet, evolution, policy));\n\t}\n\n");

		sb.append("\t/** Resource fallback only: register the migrator copiers from the migrator package (a single\n");
		sb.append("\t *  package scan, not the whole classpath), for a pre-stage-2 .evolution file that records no\n");
		sb.append("\t *  migrator class names. A current file wires them by name; scan mode uses the evolution builder. */\n");
		sb.append("\tprivate static void wireMigrators() {\n");
		sb.append("\t\tfor (IMigrator migrator : ClasspathMigratorScanner.scan(MIGRATOR_PACKAGE)) {\n");
		sb.append("\t\t\tIMigrator.Registry.INSTANCE.put(migrator.getSourceEModelPackageURI(), migrator);\n");
		sb.append("\t\t}\n\t}\n\n");

		sb.append("\t/** Builds the evolution from the generated ").append(simpleName(evolutionBuilderFqn))
				.append(" (declares every version + migrator). */\n");
		sb.append("\tpublic static EModelEvolution evolution() throws Exception {\n");
		sb.append("\t\tString resource = System.getProperty(EVOLUTION_RESOURCE_PROPERTY);\n");
		sb.append("\t\tif (resource != null && !resource.isEmpty()) {\n");
		sb.append("\t\t\treturn ResourceEvolutionSource.loadFromClasspath(resource, ").append(cls)
				.append(".class.getClassLoader());\n");
		sb.append("\t\t}\n");
		sb.append("\t\treturn new EModelEvolutionBuilderFactory(new ").append(simpleName(evolutionBuilderFqn))
				.append("()).createEModelEvolution();\n\t}\n\n");

		sb.append("\t/**\n");
		sb.append("\t * Re-emits the scanned evolution to {@code outputFile} (e.g.\n");
		sb.append("\t * {@code \"src/main/resources/").append(fileExtension).append(".evolution\"}) with portable\n");
		sb.append("\t * platform:/plugin URIs. Run it after add-version / freeze-and-bump so a committed\n");
		sb.append("\t * &lt;model&gt;.evolution resource stays valid on any machine as the lineage grows.\n");
		sb.append("\t */\n");
		sb.append("\tpublic static void writeEvolutionResource(String outputFile) throws Exception {\n");
		sb.append("\t\tEModelEvolutionUtil.savePortableEModelEvolution(evolution(), outputFile);\n\t}\n\n");

		sb.append("\t/** The upgrading converter — shared by install() and the BatchUpgradeConfigurer. */\n");
		sb.append("\tpublic static UpgradingURIConverter converter(ResourceSet resourceSet, EModelEvolution evolution,\n");
		sb.append("\t\t\tValidationPolicy policy) {\n");
		sb.append("\t\tEModelEvolutionModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);\n");
		sb.append("\t\tupgrader.setResourceSet(resourceSet);\n");
		sb.append("\t\tupgrader.setValidationPolicy(policy);\n");
		sb.append("\t\tUpgradingURIConverter converter = new UpgradingURIConverter((IModelUpgrader) upgrader);\n");
		sb.append("\t\t// Detect a resource's version by nsURI via the evolution's declared descriptors,\n");
		sb.append("\t\t// so a version-free baseline nsURI resolves correctly (Strategy A).\n");
		sb.append("\t\tMap<String, VersionIdentifier> byNsUri = new LinkedHashMap<String, VersionIdentifier>();\n");
		sb.append("\t\tfor (EModel model : evolution.getModels()) {\n");
		sb.append("\t\t\tbyNsUri.put(model.getRootEPackage().getNsURI(), model.getVersionId());\n");
		sb.append("\t\t}\n");
		if (hasLegacy) {
			sb.append("\t\t// Strategy B legacy bridge: pre-reversion nsURIs resolve to their new version,\n");
			sb.append("\t\t// so instances written before the nsURI was re-versioned are still detected.\n");
			sb.append("\t\tfor (Map.Entry<String, String> alias : LEGACY_NS_URIS.entrySet()) {\n");
			sb.append("\t\t\tEModel model = modelForVersion(evolution, alias.getValue());\n");
			sb.append("\t\t\tif (model != null) {\n");
			sb.append("\t\t\t\tbyNsUri.put(alias.getKey(), model.getVersionId());\n");
			sb.append("\t\t\t}\n");
			sb.append("\t\t}\n");
		}
		sb.append("\t\tconverter.getContentHandlers().add(new EvolutionVersionExtractorContentHandler(null,\n");
		sb.append("\t\t\t\tnew String[] { FILE_EXTENSION }, RootXMLContentHandlerImpl.XMI_KIND, byNsUri, null));\n");
		sb.append("\t\treturn converter;\n\t}\n\n");

		sb.append("\t/** The content type every instance upgrades to (the terminal version). */\n");
		sb.append("\tpublic static String targetContentType() throws Exception {\n");
		sb.append("\t\treturn terminal(evolution()).getResourceDescriptor().getContentType();\n\t}\n\n");

		sb.append("\tprivate static void registerPackages(ResourceSet resourceSet, EModelEvolution evolution) {\n");
		sb.append("\t\tfor (EModel model : evolution.getModels()) {\n");
		sb.append("\t\t\tfor (VersionedEPackageDescriptor descriptor : model.getDependentEPackages()) {\n");
		sb.append("\t\t\t\tresourceSet.getPackageRegistry().put(descriptor.getNsURI(), descriptor);\n");
		sb.append("\t\t\t}\n");
		sb.append("\t\t\tResourceDescriptor rd = model.getResourceDescriptor();\n");
		sb.append("\t\t\tresourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap()\n");
		sb.append("\t\t\t\t\t.put(rd.getContentType(), rd.getFactoryDescriptor());\n");
		sb.append("\t\t\t// Throwaway ResourceSets deep in the migration pipeline fall back to the\n");
		sb.append("\t\t\t// global registry, which nothing else populates in standalone mode.\n");
		sb.append("\t\t\tResource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap()\n");
		sb.append("\t\t\t\t\t.put(rd.getContentType(), rd.getFactoryDescriptor());\n");
		sb.append("\t\t}\n");
		if (hasLegacy) {
			sb.append("\t\t// Strategy B legacy bridge: alias each pre-reversion nsURI to its version's\n");
			sb.append("\t\t// package, so instances written with the old nsURI still parse into it.\n");
			sb.append("\t\tfor (Map.Entry<String, String> alias : LEGACY_NS_URIS.entrySet()) {\n");
			sb.append("\t\t\tEModel model = modelForVersion(evolution, alias.getValue());\n");
			sb.append("\t\t\tif (model != null) {\n");
			sb.append("\t\t\t\tresourceSet.getPackageRegistry().put(alias.getKey(), model.getRootEPackage());\n");
			sb.append("\t\t\t}\n");
			sb.append("\t\t}\n");
		}
		sb.append("\t}\n\n");

		sb.append("\t/** The terminal EModel — the newest version in the lineage. */\n");
		sb.append("\tprivate static EModel terminal(EModelEvolution evolution) {\n");
		sb.append("\t\tEModel terminal = null;\n");
		sb.append("\t\tfor (EModel model : evolution.getModels()) {\n");
		sb.append("\t\t\tif (terminal == null || model.getVersionId().compareTo(terminal.getVersionId()) > 0) {\n");
		sb.append("\t\t\t\tterminal = model;\n");
		sb.append("\t\t\t}\n");
		sb.append("\t\t}\n");
		sb.append("\t\treturn terminal;\n\t}\n");
		if (hasLegacy) {
			sb.append("\n\t/** The EModel whose version equals {@code versionString}, or null if none. */\n");
			sb.append("\tprivate static EModel modelForVersion(EModelEvolution evolution, String versionString) {\n");
			sb.append("\t\tfor (EModel model : evolution.getModels()) {\n");
			sb.append("\t\t\tif (model.getVersionId().toString().equals(versionString)) {\n");
			sb.append("\t\t\t\treturn model;\n");
			sb.append("\t\t\t}\n");
			sb.append("\t\t}\n");
			sb.append("\t\treturn null;\n\t}\n");
		}
		sb.append("}\n");
		return sb.toString();
	}

	/** Renders {@code <Model>BatchUpgradeConfigurer} delegating to the facade. */
	public static String renderConfigurer(String modelName, String basePackage, String fileExtension) {
		String cls = configurerClassName(modelName);
		String facade = facadeClassName(modelName);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(basePackage).append(".runtime;\n\n");
		sb.append("import org.eclipse.emf.ecore.resource.ResourceSet;\n");
		sb.append("import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModelEvolution;\n");
		sb.append("import com.humanfactor.emf.upgrade.BatchUpgradeConfigurer;\n");
		sb.append("import com.humanfactor.emf.upgrade.UpgradingURIConverter;\n");
		sb.append("import com.humanfactor.emf.upgrade.ValidationPolicy;\n");
		sb.append("import com.humanfactor.emf.util.projectmap.standalone.EModelRegistrySetup;\n\n");
		sb.append("/**\n * Wires {@code batch-upgrade} to the ").append(modelName)
				.append(" evolution by reusing ").append(facade).append(". Public no-arg ctor for the CLI.\n */\n");
		sb.append("public class ").append(cls).append(" implements BatchUpgradeConfigurer {\n\n");
		sb.append("\tpublic UpgradingURIConverter createConverter(ValidationPolicy policy) throws Exception {\n");
		sb.append("\t\tResourceSet resourceSet = new ResourceSetImpl();\n");
		sb.append("\t\tEModelRegistrySetup.initialize(resourceSet);\n");
		sb.append("\t\tEModelEvolution evolution = ").append(facade).append(".evolution();\n");
		sb.append("\t\treturn ").append(facade).append(".converter(resourceSet, evolution, policy);\n\t}\n\n");
		sb.append("\tpublic String getTargetContentType() {\n");
		sb.append("\t\ttry {\n");
		sb.append("\t\t\treturn ").append(facade).append(".targetContentType();\n");
		sb.append("\t\t} catch (Exception e) {\n");
		sb.append("\t\t\tthrow new IllegalStateException(\"Failed to resolve the ").append(modelName)
				.append(" target content type\", e);\n");
		sb.append("\t\t}\n\t}\n\n");
		sb.append("\tpublic String getFileExtension() {\n");
		sb.append("\t\treturn \"").append(fileExtension).append("\";\n\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	/**
	 * Writes both files under {@code <outputDirectory>/<basePackage>/runtime/}. Returns the files
	 * written (skips existing ones unless {@code overwrite}).
	 */
	public static List<Path> generate(String modelName, String basePackage, String nsURI, String fileExtension,
			String evolutionBuilderFqn, Path outputDirectory, boolean overwrite) throws IOException {
		return generate(modelName, basePackage, nsURI, fileExtension, evolutionBuilderFqn, outputDirectory, overwrite,
				Collections.<String, String>emptyMap());
	}

	/** As {@link #generate}, threading the Strategy B legacy nsURI bridge into the facade. */
	public static List<Path> generate(String modelName, String basePackage, String nsURI, String fileExtension,
			String evolutionBuilderFqn, Path outputDirectory, boolean overwrite, Map<String, String> legacyNsUriToVersion)
			throws IOException {
		List<Path> written = new ArrayList<Path>();
		Path pkgDir = outputDirectory.resolve((basePackage + ".runtime").replace('.', '/'));
		write(pkgDir.resolve(facadeClassName(modelName) + ".java"),
				renderFacade(modelName, basePackage, nsURI, fileExtension, evolutionBuilderFqn, legacyNsUriToVersion),
				overwrite, written);
		write(pkgDir.resolve(configurerClassName(modelName) + ".java"),
				renderConfigurer(modelName, basePackage, fileExtension), overwrite, written);
		return written;
	}

	private static void write(Path file, String content, boolean overwrite, List<Path> written) throws IOException {
		if (Files.exists(file) && !overwrite) {
			return;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file.toAbsolutePath());
	}

	private static String simpleName(String fqn) {
		int dot = fqn.lastIndexOf('.');
		return dot < 0 ? fqn : fqn.substring(dot + 1);
	}

	/** Escapes a string literal for embedding in generated Java source. */
	private static String escape(String s) {
		return s.replace("\\", "\\\\").replace("\"", "\\\"");
	}
}
