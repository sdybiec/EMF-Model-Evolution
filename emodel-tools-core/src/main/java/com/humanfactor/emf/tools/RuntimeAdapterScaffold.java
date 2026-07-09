package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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
		sb.append("\tpublic static final String FILE_EXTENSION = \"").append(fileExtension).append("\";\n\n");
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
		sb.append("\t\tEModelRegistrySetup.initialize(resourceSet);\n");
		sb.append("\t\tEModelEvolution evolution = evolution();\n");
		sb.append("\t\tregisterPackages(resourceSet, evolution);\n");
		sb.append("\t\tresourceSet.setURIConverter(converter(resourceSet, evolution, policy));\n\t}\n\n");

		sb.append("\t/** Builds the evolution from the generated ").append(simpleName(evolutionBuilderFqn))
				.append(" (declares every version + migrator). */\n");
		sb.append("\tpublic static EModelEvolution evolution() throws Exception {\n");
		sb.append("\t\treturn new EModelEvolutionBuilderFactory(new ").append(simpleName(evolutionBuilderFqn))
				.append("()).createEModelEvolution();\n\t}\n\n");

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
		sb.append("\t\t}\n\t}\n\n");

		sb.append("\t/** The terminal EModel — the newest version in the lineage. */\n");
		sb.append("\tprivate static EModel terminal(EModelEvolution evolution) {\n");
		sb.append("\t\tEModel terminal = null;\n");
		sb.append("\t\tfor (EModel model : evolution.getModels()) {\n");
		sb.append("\t\t\tif (terminal == null || model.getVersionId().compareTo(terminal.getVersionId()) > 0) {\n");
		sb.append("\t\t\t\tterminal = model;\n");
		sb.append("\t\t\t}\n");
		sb.append("\t\t}\n");
		sb.append("\t\treturn terminal;\n\t}\n");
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
		List<Path> written = new ArrayList<Path>();
		Path pkgDir = outputDirectory.resolve((basePackage + ".runtime").replace('.', '/'));
		write(pkgDir.resolve(facadeClassName(modelName) + ".java"),
				renderFacade(modelName, basePackage, nsURI, fileExtension, evolutionBuilderFqn), overwrite, written);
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
}
