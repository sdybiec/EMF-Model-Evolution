package com.humanfactor.emf.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Scaffolds a brand-new EModel project — the JDK-only engine behind the Eclipse <b>New EModel
 * Project</b> wizard and a headless equivalent. It writes the same layout the Maven archetype does
 * (initial Ecore [+ genmodel], {@code Base<Model>VersionCopier}, {@code <Model>EvolutionBuilder},
 * {@code pom.xml}, README) plus the IDE files that make it EModel-managed ({@code .project} with the
 * nature + builder, {@code .classpath}, {@code .settings}). The copier and builder are rendered by
 * {@link AdoptionScaffold}, so a new project and an adopted one share one code path.
 */
public final class ProjectScaffold {

	/** The EModel project nature id (declared by the {@code com.humanfactor.emf.emodel.ui} bundle's
	 *  plugin.xml). MUST include the {@code .ui} segment, or Eclipse rejects the {@code .project}
	 *  nature as unregistered. */
	public static final String NATURE_ID = "com.humanfactor.emf.emodel.ui.nature";

	/** The EModel incremental builder id (declared by the {@code com.humanfactor.emf.emodel.ui}
	 *  bundle's plugin.xml). MUST include the {@code .ui} segment to match the registry. */
	public static final String BUILDER_ID = "com.humanfactor.emf.emodel.ui.builder";

	private ProjectScaffold() {
	}

	/**
	 * Writes the project under {@code projectRoot} (which need not exist yet). Returns the files
	 * written, in a stable order. Non-destructive: existing files are left untouched.
	 */
	public static List<Path> generate(EModelProjectSpec spec, Path projectRoot) throws IOException {
		if (spec.isSplit()) {
			// Option B: a three-module living/legacy/migration reactor (its own isolated writer, so the
			// single-project and example paths below are untouched).
			return generateSplit(spec, projectRoot);
		}
		List<Path> written = new ArrayList<Path>();
		String pkgPath = spec.getBasePackage().replace('.', '/');
		boolean example = spec.isExample();
		// The example is a multi-module reactor: the model ships as an OSGi bundle that a separate
		// consumer module depends on and upgrades at runtime. The model artifacts live under model/; a
		// plain (or brown-field) project stays a single module at the root.
		Path modelRoot = example ? projectRoot.resolve("model") : projectRoot;

		String ecoreDir = "src/main/resources/model/" + spec.getHost() + "/" + spec.getModelName() + "/"
				+ spec.getInitialVersion();
		String initialEcore = example ? renderExampleEcore(spec, spec.getInitialVersion(), false) : renderEcore(spec);
		write(modelRoot.resolve(ecoreDir + "/" + spec.getModelFileBaseName() + ".ecore"), initialEcore, written);
		// The example is a dynamic model (compiles without codegen), so it never ships a genmodel.
		if (spec.isGenerated() && !example) {
			write(modelRoot.resolve(ecoreDir + "/" + spec.getModelFileBaseName() + ".genmodel"),
					renderGenmodel(spec), written);
		}

		write(modelRoot.resolve("src/main/java/" + pkgPath + "/upgrade/"
				+ AdoptionScaffold.baseCopierClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderBaseCopier(spec.getModelName(), spec.getBasePackage(), spec.nsUriVersionPrefix()),
				written);
		write(modelRoot.resolve("src/main/java/" + pkgPath + "/builder/"
				+ AdoptionScaffold.evolutionOverlayClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderEvolutionOverlay(spec.getModelName(), spec.getBasePackage()),
				written);
		write(modelRoot.resolve("src/main/java/" + pkgPath + "/builder/"
				+ AdoptionScaffold.evolutionBuilderClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderEvolutionBuilder(spec.getModelName(), spec.getBasePackage(),
						spec.nsUriVersionPrefix(), spec.getModelFileBaseName(), spec.getInitialVersion(),
						modelArtifactId(spec)),
				written);

		// The model module's pom: a plain jar for a normal project; an OSGi bundle (Bundle-SymbolicName
		// = the model module's artifactId, carrying plugin.xml) for the example, so a consumer discovers
		// + upgrades it.
		write(modelRoot.resolve("pom.xml"), example ? renderModelBundlePom(spec) : renderPom(spec), written);
		write(modelRoot.resolve(EModelSettings.SETTINGS_PATH), renderSettings(spec), written);
		// The Eclipse project name. For the reactor, the model lives in the model/ folder, so name the
		// project after its folder rather than its artifactId, which would otherwise show a "model" folder
		// whose .project reads as the whole project. A plain single-module project keeps the artifactId
		// (its folder is the artifactId). The name is cosmetic for the model: m2e import names projects by
		// artifactId, the EModel builder checks by directory, and a consumer resolves the model by its
		// bundle symbolic name — none consult this <name>.
		String eclipseProjectName = example ? "model" : spec.getArtifactId();
		write(modelRoot.resolve(".project"), renderDotProject(eclipseProjectName), written);
		write(modelRoot.resolve(".classpath"), renderDotClasspath(), written);
		write(modelRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);

		if (example) {
			writeExampleStep(spec, modelRoot, written);
			// The runtime contributions that make the model consumable standalone: dynamic_package +
			// content_parser for each version. Discovered by the framework's classpath scan.
			write(modelRoot.resolve("src/main/resources/plugin.xml"), renderExamplePluginXml(spec), written);
			// The generated <Model>Upgrade facade (generate-runtime output): a typed, discoverable entry
			// point over EModelUpgrades that the consumer demonstrates alongside the raw framework helper.
			written.addAll(RuntimeAdapterScaffold.generate(spec.getModelName(), spec.getBasePackage(),
					spec.nsUriVersionPrefix() + "/" + spec.getInitialVersion(), spec.getModelFileBaseName(),
					spec.getBasePackage() + ".builder." + AdoptionScaffold.evolutionBuilderClassName(spec.getModelName()),
					modelRoot.resolve("src/main/java"), false));
			// The reactor: parent aggregator + the consumer module (round-trip test) + top-level README.
			write(projectRoot.resolve("pom.xml"), renderParentPom(spec), written);
			// The aggregator's own .project (a pom module: m2e nature only, no Java/EModel), so the whole
			// reactor imports as plain projects (File > Import > Existing Projects into Workspace, "Search
			// for nested projects") with no Maven import step. Named after the project (the artifactId).
			write(projectRoot.resolve(".project"), renderDotProject(spec.getArtifactId(), false, false), written);
			write(projectRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
			write(projectRoot.resolve("README.md"), renderReadme(spec), written);
			writeConsumerModule(spec, projectRoot.resolve("consumer"), written);
		} else {
			write(modelRoot.resolve("README.md"), renderReadme(spec), written);
		}
		return written;
	}

	/** The example's consumer module: a round-trip test that loads a v1 instance and asserts the upgrade. */
	private static void writeConsumerModule(EModelProjectSpec spec, Path consumerRoot, List<Path> written)
			throws IOException {
		String pkgPath = spec.getBasePackage().replace('.', '/');
		write(consumerRoot.resolve("pom.xml"), renderConsumerPom(spec), written);
		write(consumerRoot.resolve("src/test/java/" + pkgPath + "/Consume" + spec.getModelName() + "Test.java"),
				renderConsumerTest(spec), written);
		// The consumer's IDE files (a plain Java module: m2e + JDT natures, no EModel), so it too imports as
		// a plain project. Named after its folder, matching the model module's convention.
		write(consumerRoot.resolve(".project"), renderDotProject("consumer", true, false), written);
		write(consumerRoot.resolve(".classpath"), renderConsumerDotClasspath(), written);
		write(consumerRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
	}

	/**
	 * Adds the example's second version ({@code <initial+minor>}) — an additive change that adds
	 * {@code Item.quantity} — and the generated migrator for the step (via {@link MigratorScaffold}, the
	 * same engine the New Migrator wizard uses). Purely additive, so the name-matching copier needs no
	 * hand-written hooks and the whole thing compiles as a dynamic model.
	 */
	private static void writeExampleStep(EModelProjectSpec spec, Path projectRoot, List<Path> written)
			throws IOException {
		String nextVersion = nextMinorVersion(spec.getInitialVersion());
		String versionDir = "src/main/resources/model/" + spec.getHost() + "/" + spec.getModelName() + "/"
				+ nextVersion;
		write(projectRoot.resolve(versionDir + "/" + spec.getModelFileBaseName() + ".ecore"),
				renderExampleEcore(spec, nextVersion, true), written);

		try {
			// A completed copier for the additive step: it defaults the new Item.quantity, so the step is
			// clean (no TODO stub, and the change is "addressed"). Written first, so the MigratorScaffold
			// call below only adds the migrator — its create-if-absent write skips this existing copier.
			String suffix = Version.parse(spec.getInitialVersion()).classSuffix();
			String copierClass = spec.getModelName() + "UpgradeNameMatchingCopier" + suffix;
			String copierDir = "src/main/java/" + (spec.getBasePackage() + ".upgrade").replace('.', '/');
			write(projectRoot.resolve(copierDir + "/" + copierClass + ".java"),
					renderExampleCopier(spec, spec.getInitialVersion(), nextVersion, copierClass), written);

			MigratorSpec migrator = new MigratorSpec()
					.setModelName(spec.getModelName())
					.setSourceVersion(spec.getInitialVersion())
					.setTargetVersion(nextVersion)
					.setBasePackage(spec.getBasePackage())
					.setNsUriBase(spec.getNsUriBase());
			written.addAll(MigratorScaffold.generate(migrator, projectRoot.resolve("src/main/java"), false));
		} catch (ScaffoldException e) {
			throw new IOException("example step generation failed: " + e.getMessage(), e);
		}
	}

	/**
	 * The example step's copier — a completed (not stubbed) copier for the additive
	 * {@code Item.quantity} change. The base copier copies every other feature by name; this one only
	 * defaults the newly-added attribute (whose schema default would be 0) to a sensible {@code 1}, so
	 * the check engine sees the change addressed and no {@code TODO} stub remains.
	 */
	static String renderExampleCopier(EModelProjectSpec spec, String source, String target, String className) {
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(spec.getBasePackage()).append(".upgrade;\n\n");
		sb.append("import org.eclipse.emf.ecore.EObject;\n");
		sb.append("import org.eclipse.emf.ecore.EStructuralFeature;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModel;\n\n");
		sb.append("/**\n");
		sb.append(" * Upgrades ").append(spec.getModelName()).append(" instances from v").append(source)
				.append(" to v").append(target).append(".\n");
		sb.append(" *\n");
		sb.append(" * <p>The only schema change is the added {@code Item.quantity}; the base copier copies every\n");
		sb.append(" * other feature by name, so this copier just gives a copied item a sensible default quantity.\n");
		sb.append(" */\n");
		sb.append("public class ").append(className).append(" extends Base").append(spec.getModelName())
				.append("VersionCopier {\n\n");
		sb.append("\tprivate static final long serialVersionUID = 1L;\n\n");
		sb.append("\tpublic ").append(className).append("(EModel targetEModel) {\n");
		sb.append("\t\tsuper(targetEModel);\n");
		sb.append("\t}\n\n");
		sb.append("\tpublic void finalize(EObject sourceEObject, EObject copiedEObject) {\n");
		sb.append("\t\t// v").append(target).append(" added Item.quantity; default every copied Item to 1 ")
				.append("(the schema default would be 0).\n");
		sb.append("\t\t// finalize runs once on the copied root, so walk its contents to reach the Items.\n");
		sb.append("\t\tfor (java.util.Iterator<EObject> it = copiedEObject.eAllContents(); it.hasNext();) {\n");
		sb.append("\t\t\tEObject object = it.next();\n");
		sb.append("\t\t\tEStructuralFeature quantity = object.eClass().getEStructuralFeature(\"quantity\");\n");
		sb.append("\t\t\tif (quantity != null) {\n");
		sb.append("\t\t\t\tobject.eSet(quantity, 1);\n");
		sb.append("\t\t\t}\n");
		sb.append("\t\t}\n");
		sb.append("\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	/** The next minor version ({@code major.minor+1.0}), e.g. {@code 1.0.0 -> 1.1.0}; a distinct fallback otherwise. */
	static String nextMinorVersion(String version) {
		try {
			String[] parts = version.trim().split("\\.");
			int major = parts.length > 0 ? Integer.parseInt(parts[0].trim()) : 1;
			int minor = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : 0;
			return major + "." + (minor + 1) + ".0";
		} catch (NumberFormatException e) {
			return version + ".1";
		}
	}

	/**
	 * A small, concrete example package for {@code version}: a {@code <Model>} with a {@code name} and
	 * contained {@code Item}s (each with a {@code label}); when {@code withQuantity}, {@code Item} also
	 * has a {@code quantity} — the additive delta the example's second version introduces.
	 */
	static String renderExampleEcore(EModelProjectSpec spec, String version, boolean withQuantity) {
		String pkg = spec.getModelName().toLowerCase();
		String nsUri = spec.nsUriVersionPrefix() + "/" + version;
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"").append(pkg)
				.append("\" nsURI=\"").append(nsUri).append("\"\n");
		sb.append("    nsPrefix=\"").append(pkg).append("\">\n");
		sb.append("  <eClassifiers xsi:type=\"ecore:EClass\" name=\"").append(spec.getModelName()).append("\">\n");
		sb.append("    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" "
				+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n");
		sb.append("    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"items\" upperBound=\"-1\" "
				+ "eType=\"#//Item\" containment=\"true\"/>\n");
		sb.append("  </eClassifiers>\n");
		sb.append("  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Item\">\n");
		sb.append("    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"label\" "
				+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n");
		if (withQuantity) {
			sb.append("    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"quantity\" "
					+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt\"/>\n");
		}
		sb.append("  </eClassifiers>\n");
		sb.append("</ecore:EPackage>\n");
		return sb.toString();
	}

	static String renderEcore(EModelProjectSpec spec) {
		String pkg = spec.getModelName().toLowerCase();
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"").append(pkg)
				.append("\" nsURI=\"").append(spec.initialNsUri()).append("\"\n");
		sb.append("    nsPrefix=\"").append(pkg).append("\">\n");
		sb.append("  <eClassifiers xsi:type=\"ecore:EClass\" name=\"").append(spec.getModelName()).append("\">\n");
		sb.append("    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" "
				+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n");
		sb.append("  </eClassifiers>\n");
		sb.append("</ecore:EPackage>\n");
		return sb.toString();
	}

	static String renderGenmodel(EModelProjectSpec spec) {
		String base = spec.getModelFileBaseName();
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<genmodel:GenModel xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n");
		sb.append("    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" "
				+ "xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\"\n");
		sb.append("    modelDirectory=\"/").append(modelArtifactId(spec)).append("/").append(moduleJavaDir(spec))
				.append("\" modelPluginID=\"").append(spec.getBasePackage()).append("\"\n");
		sb.append("    modelName=\"").append(spec.getModelName())
				.append("\" complianceLevel=\"17.0\" copyrightFields=\"false\">\n");
		sb.append("  <foreignModel>").append(base).append(".ecore</foreignModel>\n");
		sb.append("  <genPackages prefix=\"").append(spec.getModelName()).append("\" basePackage=\"")
				.append(spec.getBasePackage()).append("\" disposableProviderFactory=\"true\" ecorePackage=\"")
				.append(base).append(".ecore#/\"/>\n");
		sb.append("</genmodel:GenModel>\n");
		return sb.toString();
	}

	static String renderSettings(EModelProjectSpec spec) {
		return new EModelSettings()
				.set(EModelSettings.MODEL_NAME, spec.getModelName())
				.set(EModelSettings.BASE_PACKAGE, spec.getBasePackage())
				.set(EModelSettings.NS_URI_BASE, spec.getNsUriBase())
				.set(EModelSettings.HOST, spec.getHost())
				.set(EModelSettings.MODEL_FILE_BASE_NAME, spec.getModelFileBaseName())
				.set(EModelSettings.MODEL_DIRECTORY, "src/main/resources/model")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src/main/java")
				.set(EModelSettings.PROJECT_NAME, modelArtifactId(spec))
				.render();
	}

	/** The EModel model module's {@code .project}: m2e + JDT + EModel natures and their builders. */
	static String renderDotProject(String projectName) {
		return renderDotProject(projectName, true, true);
	}

	/**
	 * A reactor module's {@code .project}, so the whole reactor imports as plain projects (File &gt;
	 * Import &gt; Existing Projects into Workspace) without a Maven import — every module carries the m2e
	 * nature + builder. {@code java} adds the JDT nature + builder (a jar module; a {@code pom} aggregator
	 * omits it); {@code emodel} adds the EModel nature + builder (only the model module is EModel-managed).
	 */
	static String renderDotProject(String projectName, boolean java, boolean emodel) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<projectDescription>\n");
		sb.append("\t<name>").append(projectName).append("</name>\n");
		sb.append("\t<comment></comment>\n");
		sb.append("\t<projects></projects>\n");
		sb.append("\t<buildSpec>\n");
		if (java) {
			sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.jdt.core.javabuilder</name>\n"
					+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		}
		// The m2e builder, so importing the project (even as a plain folder, not via Maven import) gives it
		// a configured Maven classpath container with no "Update Project" round-trip.
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.m2e.core.maven2Builder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		if (emodel) {
			sb.append("\t\t<buildCommand>\n\t\t\t<name>").append(BUILDER_ID)
					.append("</name>\n\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		}
		sb.append("\t</buildSpec>\n");
		// m2e nature first (so m2e owns the Maven classpath container on import), then the JDT and EModel
		// natures. Pre-baking the m2e nature saves the developer the Configure > Convert-to-Maven step.
		sb.append("\t<natures>\n");
		sb.append("\t\t<nature>org.eclipse.m2e.core.maven2Nature</nature>\n");
		if (java) {
			sb.append("\t\t<nature>org.eclipse.jdt.core.javanature</nature>\n");
		}
		if (emodel) {
			sb.append("\t\t<nature>").append(NATURE_ID).append("</nature>\n");
		}
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}

	/** The workspace-preferences file that pins a project's default text encoding. */
	static final String RESOURCES_PREFS_PATH = ".settings/org.eclipse.core.resources.prefs";

	/**
	 * Pins the generated project's default text encoding to UTF-8, so Eclipse does not warn "Project has
	 * no explicit encoding set" and the sources are read the same everywhere. {@code encoding/<project>}
	 * (a literal token) sets the project resource's own default charset.
	 */
	static String renderResourcesPrefs() {
		return "eclipse.preferences.version=1\n"
				+ "encoding/<project>=UTF-8\n";
	}

	/** The model module's {@code .classpath}: main sources + the JRE and Maven containers. */
	static String renderDotClasspath() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<classpath>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src/main/java\"/>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src/main/resources\"/>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.jdt.launching.JRE_CONTAINER\"/>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.m2e.MAVEN2_CLASSPATH_CONTAINER\"/>\n"
				+ "\t<classpathentry kind=\"output\" path=\"target/classes\"/>\n"
				+ "</classpath>\n";
	}

	/** The consumer module's {@code .classpath}: its test sources + the JRE and Maven containers. */
	static String renderConsumerDotClasspath() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<classpath>\n"
				+ "\t<classpathentry kind=\"src\" output=\"target/test-classes\" path=\"src/test/java\">\n"
				+ "\t\t<attributes>\n"
				+ "\t\t\t<attribute name=\"test\" value=\"true\"/>\n"
				+ "\t\t</attributes>\n"
				+ "\t</classpathentry>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.jdt.launching.JRE_CONTAINER\"/>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.m2e.MAVEN2_CLASSPATH_CONTAINER\"/>\n"
				+ "\t<classpathentry kind=\"output\" path=\"target/classes\"/>\n"
				+ "</classpath>\n";
	}

	static String renderReadme(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("# ").append(spec.getModelName()).append(" EModel project\n\n");
		sb.append("A model that evolves across versions with the EModel framework. Initial version ")
				.append(spec.getInitialVersion()).append(" (`").append(spec.initialNsUri()).append("`).\n\n");
		if (spec.isExample()) {
			appendExampleReadme(sb, spec);
			return sb.toString();
		}
		sb.append("## Evolve\n\n");
		sb.append("```bash\n");
		sb.append("mvn emodel:freeze-and-bump -Demf.newVersion=<next>   # cut the next version + migrator\n");
		sb.append("mvn emodel:generate-all                              # generate the versioned types\n");
		sb.append("mvn emodel:status                                    # lineage health\n");
		sb.append("```\n\n");
		sb.append("Model constants live in the pom `<configuration>` and `.settings`; the goals need only "
				+ "what varies.\n");
		return sb.toString();
	}

	/**
	 * The example reactor's top-level README: it explains the {@code model} + {@code consumer} layout,
	 * the worked evolution, and — the last mile — that {@code mvn verify} builds the model bundle and
	 * runs the consumer's upgrade-on-load round-trip test.
	 */
	private static void appendExampleReadme(StringBuilder sb, EModelProjectSpec spec) {
		String model = spec.getModelName();
		String v1 = spec.getInitialVersion();
		String next = nextMinorVersion(v1);
		String ext = spec.getModelFileBaseName();
		String prefix = spec.nsUriVersionPrefix();

		sb.append("## A worked, runnable example\n\n");
		sb.append("This is a **multi-module reactor** with the two halves of an evolvable model:\n\n");
		sb.append("- **`model/`** — the evolvable `").append(model).append("` (an OSGi bundle). A `").append(model)
				.append("` contains `Item`s; a **second version ").append(next).append("** adds `Item.quantity` ")
				.append("with a migrator whose copier defaults it to 1. It is a *dynamic* (`.ecore`-only) model, so it ")
				.append("builds with no codegen. This half is the EModel project the Cambium tooling manages.\n");
		sb.append("- **`consumer/`** — a *separate* application module that depends on the model and shows the ")
				.append("**read side**: `Consume").append(model).append("Test` persists a v").append(v1)
				.append(" instance, then reads it back at v").append(next)
				.append(" with `Item.quantity == 1` — upgraded on load.\n\n");
		sb.append("Build the model bundle and run the round-trip in one command:\n\n");
		sb.append("```bash\n");
		sb.append("mvn verify\n");
		sb.append("```\n\n");
		sb.append("(`verify` matters: the consumer resolves the model as its **packaged bundle** — its `plugin.xml` ")
				.append("runtime contributions on the classpath — which is how a real application consumes it. `mvn ")
				.append("test` alone would run the consumer against the model's unpackaged classes and the runtime ")
				.append("scan would not find it.)\n\n");

		sb.append("### Five ways to consume the model\n\n");
		sb.append("All five turn `getResource(oldUri, true)` into a call that returns **current-version** objects; ")
				.append("`Consume").append(model).append("Test` exercises each. Pick by how much you want to hide.\n\n");
		sb.append("**1. `UpgradingResourceSet` — the framework's all-in-one `ResourceSet`.** A `ResourceSet` ")
				.append("subclass that wires *itself* from the evolution (upgrader + URI converter + registries, with ")
				.append("its own isolated resource-factory registry). Construct it, `init()`, done:\n\n");
		sb.append("```java\n");
		sb.append("EModelEvolution evolution = new EModelEvolutionBuilderFactory(new ").append(model)
				.append("EvolutionBuilder()).createEModelEvolution();\n");
		sb.append("UpgradingResourceSet rs = new UpgradingResourceSet(evolution);\n");
		sb.append("rs.init();\n");
		sb.append("EObject current = rs.getResource(oldUri, true).getContents().get(0);   // v").append(next)
				.append("\n");
		sb.append("```\n\n");
		sb.append("**2. The framework helper — one line, wire an existing `ResourceSet`.** When the app already ")
				.append("owns a `ResourceSet` (its own factories, options), install the upgrade onto it in place:\n\n");
		sb.append("```java\n");
		sb.append("ResourceSet rs = EModelUpgrades.install(myResourceSet, new ").append(model)
				.append("EvolutionBuilder());\n");
		sb.append("EObject current = rs.getResource(oldUri, true).getContents().get(0);   // v").append(next)
				.append("\n");
		sb.append("```\n\n");
		sb.append("**3. The generated `").append(model).append("Upgrade` facade** — a typed, discoverable name ")
				.append("over the two above (its `upgradingResourceSet()` returns the same `UpgradingResourceSet` as ")
				.append("option 1; regenerate with `emodel:generate-runtime` as the lineage grows):\n\n");
		sb.append("```java\n");
		sb.append("ResourceSet rs = ").append(model).append("Upgrade.upgradingResourceSet();\n");
		sb.append("// or wrap an existing, app-built ResourceSet in place:  ").append(model)
				.append("Upgrade.install(rs);\n");
		sb.append("```\n\n");
		sb.append("**4. Global \"it just works\"** — one call at start-up, then a plain `ResourceSet` upgrades on ")
				.append("load with no per-`ResourceSet` wiring. Convenient for an app entry point; it mutates EMF's ")
				.append("global registries, so prefer options 1–3 inside libraries and tests:\n\n");
		sb.append("```java\n");
		sb.append(model).append("Upgrade.installGlobally();                 // once\n");
		sb.append("ResourceSet rs = new ResourceSetImpl();       // plain, unwired\n");
		sb.append("EObject current = rs.getResource(oldUri, true).getContents().get(0);   // still v").append(next)
				.append("\n");
		sb.append("```\n\n");
		sb.append("**5. Registry discovery — no reference to the generated code at all.** The framework scans the ")
				.append("classpath and publishes each model's whole evolution into the global `EModelEvolution.Registry` ")
				.append("(in Eclipse the platform does, from the model's extensions). Read it back by a nsURI the app ")
				.append("already knows and hand it to the all-in-one ResourceSet:\n\n");
		sb.append("```java\n");
		sb.append("EModelUpgrades.registerScannedEvolutions();   // framework assembles evolutions from the scan\n");
		sb.append("EModelEvolution evolution = EModelEvolution.Registry.INSTANCE\n");
		sb.append("        .getEModelEvolution(\"").append(prefix).append("/").append(v1).append("\");\n");
		sb.append("UpgradingResourceSet rs = new UpgradingResourceSet(evolution);\n");
		sb.append("rs.init();\n");
		sb.append("EObject current = rs.getResource(oldUri, true).getContents().get(0);   // v").append(next)
				.append("\n");
		sb.append("```\n\n");
		sb.append("This is the most decoupled style and the closest to EMF's design: the registries (packages, ")
				.append("migration classes, evolution) are *populated* — by the Eclipse runtime from extension ")
				.append("points, or standalone by the framework's bootstrap — and the consumer just reads what it ")
				.append("needs, needing only the model bundle on the classpath and a namespace string.\n\n");

		sb.append("### Author the evolution (in `model/`)\n\n");
		sb.append("```bash\n");
		sb.append("cd model\n");
		sb.append("mvn emodel:status                                    # the ").append(v1).append(" -> ").append(next)
				.append(" lineage, badged\n");
		sb.append("mvn emodel:freeze-and-bump -Demf.newVersion=<next>   # cut the next version + migrator\n");
		sb.append("```\n\n");
		sb.append("The Cambium Lineage view badges the ").append(v1).append(" -> ").append(next)
				.append(" step OK. When you add a version, regenerate the facade with `emodel:generate-runtime` ")
				.append("(consumers 2–3 pick up the new terminal automatically), then `mvn verify` again.\n\n");
		sb.append("The rest of the consumption story — the raw `URIConverter` seam under `EModelUpgrades`, ")
				.append("validation policies, the scan-free `.evolution` read mode, and bulk `emodel:batch-upgrade` ")
				.append("of files on disk — is in the framework's **Runtime Integration** guides (Java SE and ")
				.append("Eclipse/OSGi). The instance file extension for this model is `.").append(ext).append("`.\n");
	}

	/** The example reactor's parent (aggregator) pom: the model + consumer modules and shared properties. */
	/**
	 * The model module's artifactId — which is also its OSGi {@code Bundle-SymbolicName} and the project
	 * name the evolution builder / classpath scan match on. In the example reactor the parent aggregator
	 * takes the plain project name (the artifactId the user gave), so the model bundle is suffixed
	 * {@code -model} to disambiguate; a plain single-module project keeps the artifactId as-is.
	 */
	static String modelArtifactId(EModelProjectSpec spec) {
		if (spec.isPde()) {
			return livingBsn(spec);
		}
		return spec.isExample() || spec.isSplit() ? spec.getArtifactId() + "-model" : spec.getArtifactId();
	}

	/**
	 * The living project's Bundle-SymbolicName used as the base for the native-PDE dotted naming (its
	 * legacy/migration siblings become {@code <livingBsn>.legacy} / {@code .migration}, dir = BSN). The
	 * preserved original's name when set, else the artifactId. Only consulted for {@code PackagingStyle.PDE}.
	 */
	static String livingBsn(EModelProjectSpec spec) {
		String name = spec.getLivingProjectName();
		return name != null && !name.trim().isEmpty() ? name.trim() : spec.getArtifactId();
	}

	// --- module layout: native PDE uses the canonical src/ + model/ layout; Maven/Tycho use the Maven one. ---

	/** The module-relative Java source folder ({@code src} for native PDE, else {@code src/main/java}). */
	static String moduleJavaDir(EModelProjectSpec spec) {
		return spec.isPde() ? "src" : "src/main/java";
	}

	/** The module-relative corpus (Ecore) folder ({@code model} for native PDE, else {@code src/main/resources/model}). */
	static String moduleModelDir(EModelProjectSpec spec) {
		return spec.isPde() ? "model" : "src/main/resources/model";
	}

	/** The module-relative resource root — the bundle root ({@code ""}) for native PDE, else {@code src/main/resources}. */
	static String moduleResourceDir(EModelProjectSpec spec) {
		return spec.isPde() ? "" : "src/main/resources";
	}

	/**
	 * Option B: the legacy module's Bundle-SymbolicName / artifactId. Native PDE uses the dotted convention
	 * ({@code <livingBsn>.legacy}); Maven/Tycho use {@code <project>-legacy}.
	 */
	static String legacyArtifactId(EModelProjectSpec spec) {
		return spec.isPde() ? livingBsn(spec) + ".legacy" : spec.getArtifactId() + "-legacy";
	}

	/** Option B: the migration module's BSN/artifactId — {@code <livingBsn>.migration} (PDE) or {@code <project>-migration}. */
	static String migrationArtifactId(EModelProjectSpec spec) {
		return spec.isPde() ? livingBsn(spec) + ".migration" : spec.getArtifactId() + "-migration";
	}

	/** Option B: the runtime adapter module's BSN/artifactId — {@code <livingBsn>.runtime} (PDE) or {@code <project>-runtime}. */
	static String runtimeArtifactId(EModelProjectSpec spec) {
		return spec.isPde() ? livingBsn(spec) + ".runtime" : spec.getArtifactId() + "-runtime";
	}

	/**
	 * The Java base package the migration project's scaffold code lives under: the migration bundle's own
	 * name for a native-PDE split (packages track the BSN, e.g. {@code
	 * org.eclipse.emf.examples.library.migration.builder}), else the shared model {@code basePackage}.
	 */
	static String migrationBasePackage(EModelProjectSpec spec) {
		return spec.isPde() ? migrationArtifactId(spec) : spec.getBasePackage();
	}

	/** The directory name for a split module — the BSN for native PDE (dir = BSN), else the generic role folder. */
	static String moduleDirName(EModelProjectSpec spec, String role) {
		if (!spec.isPde()) {
			return role;
		}
		return "model".equals(role) ? modelArtifactId(spec)
				: "legacy".equals(role) ? legacyArtifactId(spec) : migrationArtifactId(spec);
	}

	/** The native-PDE releng project ({@code <livingBsn>.releng}) that holds the shared {@code .target} + {@code category.xml}. */
	static String relengProjectName(EModelProjectSpec spec) {
		return livingBsn(spec) + ".releng";
	}

	static String renderParentPom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
		sb.append("  <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("  <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("  <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  <packaging>pom</packaging>\n\n");
		sb.append("  <name>").append(spec.getModelName()).append(" EModel example (reactor)</name>\n\n");
		sb.append("  <properties>\n");
		sb.append("    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n");
		sb.append("    <maven.compiler.release>17</maven.compiler.release>\n");
		sb.append("    <emodelVersion>").append(spec.getEmodelVersion()).append("</emodelVersion>\n");
		sb.append("  </properties>\n\n");
		sb.append("  <modules>\n");
		sb.append("    <module>model</module>\n");
		sb.append("    <module>consumer</module>\n");
		sb.append("  </modules>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The example model module's pom: an OSGi bundle whose {@code Bundle-SymbolicName} is the model
	 * module's artifactId ({@code <project>-model}), which the framework's runtime classpath scan matches
	 * against the evolution builder's project name.
	 * The bundle carries {@code plugin.xml} + the {@code .ecore}s (from {@code src/main/resources}), so a
	 * consumer that depends on it can discover the versions and upgrade instances.
	 */
	static String renderModelBundlePom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
		sb.append("  <parent>\n");
		sb.append("    <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("    <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("    <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  </parent>\n\n");
		sb.append("  <artifactId>").append(modelArtifactId(spec)).append("</artifactId>\n");
		sb.append("  <packaging>bundle</packaging>\n\n");
		sb.append("  <name>").append(spec.getModelName()).append(" model (OSGi bundle)</name>\n\n");
		sb.append("  <dependencies>\n");
		dep(sb, "com.humanfactor.emf", "emodel", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder.projectmap", "${emodelVersion}",
				null);
		sb.append("  </dependencies>\n\n");
		sb.append("  <build>\n    <plugins>\n");
		sb.append("      <plugin>\n");
		sb.append("        <groupId>org.apache.felix</groupId>\n");
		sb.append("        <artifactId>maven-bundle-plugin</artifactId>\n");
		sb.append("        <version>5.1.9</version>\n");
		sb.append("        <extensions>true</extensions>\n");
		sb.append("        <configuration>\n          <instructions>\n");
		sb.append("            <Bundle-SymbolicName>").append(modelArtifactId(spec)).append("</Bundle-SymbolicName>\n");
		sb.append("            <Import-Package>*;resolution:=optional</Import-Package>\n");
		sb.append("          </instructions>\n        </configuration>\n");
		sb.append("      </plugin>\n");
		sb.append("      <plugin>\n        <groupId>com.humanfactor.emf</groupId>\n");
		sb.append("        <artifactId>emodel-maven-plugin</artifactId>\n");
		sb.append("        <version>${emodelVersion}</version>\n");
		sb.append("        <configuration>\n");
		sb.append("          <modelName>").append(spec.getModelName()).append("</modelName>\n");
		sb.append("          <basePackage>").append(spec.getBasePackage()).append("</basePackage>\n");
		sb.append("          <nsUriBase>").append(spec.getNsUriBase()).append("</nsUriBase>\n");
		sb.append("          <modelFileBaseName>").append(spec.getModelFileBaseName()).append("</modelFileBaseName>\n");
		sb.append("        </configuration>\n      </plugin>\n");
		sb.append("    </plugins>\n  </build>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The example model bundle's {@code plugin.xml}: a {@code dynamic_package} + a stock XMI
	 * {@code content_parser} for each version, plus an {@code emodel_migrator} for the upgrade step.
	 * These are the runtime contributions the framework's classpath scan reads (in Eclipse, the platform)
	 * to populate the global registries — so a consumer can discover the whole model (its versions AND
	 * the migrators between them) from the registries alone. The model is purely dynamic, so the parser
	 * is the stock {@code XMIResourceFactoryImpl}.
	 */
	static String renderExamplePluginXml(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<?eclipse version=\"3.0\"?>\n");
		sb.append("<plugin>\n");
		appendDynamicPackage(sb, spec, spec.getInitialVersion());
		appendDynamicPackage(sb, spec, nextMinorVersion(spec.getInitialVersion()));
		appendMigratorDeclaration(sb, spec);
		sb.append("</plugin>\n");
		return sb.toString();
	}

	/**
	 * The {@code emodel_migrator} contribution for the example's one step — the framework's "global
	 * registry for migration classes". Declaring it (alongside the packages) is what lets the scan
	 * populate {@code IMigrator.Registry}, so the whole evolution is discoverable from the registries.
	 */
	private static void appendMigratorDeclaration(StringBuilder sb, EModelProjectSpec spec) {
		String source = spec.getInitialVersion();
		String target = nextMinorVersion(source);
		// The generated migrator class is <Model>MigratorV<major_minor_patch> (Version.classSuffix).
		String migratorFqn = spec.getBasePackage() + ".migrator." + spec.getModelName() + "MigratorV"
				+ source.replace('.', '_');
		sb.append("   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n");
		sb.append("      <migrator id=\"").append(spec.getModelName()).append("-migrator-").append(source)
				.append("\" migrator=\"").append(migratorFqn).append("\" source-package-uri=\"")
				.append(spec.nsUriVersionPrefix()).append("/").append(source).append("\" target-package-uri=\"")
				.append(spec.nsUriVersionPrefix()).append("/").append(target).append("\"/>\n");
		sb.append("   </extension>\n");
	}

	private static void appendDynamicPackage(StringBuilder sb, EModelProjectSpec spec, String version) {
		appendDynamicPackageAt(sb, spec, version, versionedEcoreLocation(spec, version));
	}

	/** The jar-relative location of a frozen version's ecore ({@code model/<host>/<Model>/<version>/<base>.ecore}). */
	static String versionedEcoreLocation(EModelProjectSpec spec, String version) {
		return "model/" + spec.getHost() + "/" + spec.getModelName() + "/" + version + "/"
				+ spec.getModelFileBaseName() + ".ecore";
	}

	/** The jar-relative location of the living tip's flat ecore ({@code model/<base>.ecore}). */
	static String livingEcoreLocation(EModelProjectSpec spec) {
		return "model/" + spec.getModelFileBaseName() + ".ecore";
	}

	/**
	 * A {@code dynamic_package} + a stock XMI {@code content_parser} for {@code version}, resolving the ecore
	 * at {@code location} (jar-relative). Split legacy bundles ship frozen versions at their versioned path;
	 * the living bundle ships its tip flat — hence the caller-supplied location.
	 */
	static void appendDynamicPackageAt(StringBuilder sb, EModelProjectSpec spec, String version, String location) {
		String nsUri = spec.nsUriVersionPrefix() + "/" + version;
		sb.append("   <extension id=\"").append(spec.getModelName()).append("-").append(version)
				.append("\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n");
		sb.append("      <resource location=\"").append(location).append("\" uri=\"").append(nsUri).append("\"/>\n");
		sb.append("   </extension>\n");
		sb.append("   <extension point=\"org.eclipse.emf.ecore.content_parser\">\n");
		sb.append("      <parser class=\"org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl\" "
				+ "contentTypeIdentifier=\"").append(nsUri).append("\"/>\n");
		sb.append("   </extension>\n");
	}

	/**
	 * The split living (model) bundle's {@code plugin.xml}: one {@code dynamic_package} + {@code content_parser}
	 * for the live tip, whose ecore ships flat at {@code model/<base>.ecore} and whose nsURI carries {@code
	 * version} (freeze-and-bump advances it). This is what makes the tip discoverable by the standalone
	 * classpath scan (and the Eclipse platform registry), the same way {@link #renderExamplePluginXml} does for
	 * the single-project example.
	 */
	static String renderLivingPluginXml(EModelProjectSpec spec, String version) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<?eclipse version=\"3.0\"?>\n");
		sb.append("<plugin>\n");
		appendDynamicPackageAt(sb, spec, version, livingEcoreLocation(spec));
		sb.append("</plugin>\n");
		return sb.toString();
	}

	/**
	 * An empty {@code plugin.xml} for a split's legacy/migration bundle — freeze-and-bump fills it in
	 * (the legacy bundle accrues a {@code dynamic_package} per frozen version; the migration bundle accrues an
	 * {@code emodel_migrator} per step). Shipping it empty from the start gives PDE's {@code bin.includes} a
	 * file to include and gives the wiring engine a document to append to.
	 */
	static String renderEmptyPluginXml() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n</plugin>\n";
	}

	/**
	 * Where a split module's {@code plugin.xml} lives: the bundle root for native PDE (listed in {@code
	 * bin.includes}), else {@code src/main/resources/} (copied to the jar root by Maven/Tycho, the same route
	 * the model's {@code .ecore}s take).
	 */
	static Path splitPluginXmlPath(Path moduleRoot, EModelProjectSpec spec) {
		return spec.isPde() ? moduleRoot.resolve("plugin.xml")
				: moduleRoot.resolve("src/main/resources/plugin.xml");
	}

	/**
	 * Writes the envelope of a dedicated native-PDE <b>runtime</b> bundle at {@code runtimeRoot} — the plain
	 * PDE plug-in (MANIFEST, {@code build.properties}, {@code .project}, {@code .classpath}, empty {@code src/})
	 * that holds the generated {@code <Model>Upgrade} facade + configurer. It requires the framework + the
	 * {@code migrationBsn} bundle (importing its exported evolution builder) and exports {@code
	 * facadeBasePackage.runtime}. Non-destructive: existing files are left as-is, so re-running Generate Runtime
	 * Adapter only refreshes the generated Java (written by {@link RuntimeAdapterScaffold}), not the envelope.
	 * The facade sources themselves are written separately, under {@code runtimeRoot/src}.
	 */
	public static List<Path> writeRuntimeBundleEnvelope(Path runtimeRoot, String runtimeBsn, String migrationBsn,
			String facadeBasePackage) throws IOException {
		List<Path> written = new ArrayList<Path>();
		write(runtimeRoot.resolve("META-INF/MANIFEST.MF"),
				PdeScaffold.runtimeManifest(runtimeBsn, migrationBsn, facadeBasePackage), written);
		write(runtimeRoot.resolve("build.properties"), PdeScaffold.runtimeBuildProperties(), written);
		write(runtimeRoot.resolve(".project"), PdeScaffold.dotProject(runtimeBsn, false), written);
		write(runtimeRoot.resolve(".classpath"), PdeScaffold.dotClasspath(), written);
		Files.createDirectories(runtimeRoot.resolve("src"));
		return written;
	}

	/** The example consumer module's pom: depends on the model bundle + the standalone runtime; runs the test. */
	static String renderConsumerPom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
		sb.append("  <parent>\n");
		sb.append("    <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("    <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("    <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  </parent>\n\n");
		sb.append("  <artifactId>").append(spec.getArtifactId()).append("-consumer</artifactId>\n");
		sb.append("  <packaging>jar</packaging>\n\n");
		sb.append("  <name>").append(spec.getModelName()).append(" consumer (upgrade-on-load round-trip)</name>\n\n");
		sb.append("  <dependencies>\n");
		dep(sb, spec.getGroupId(), modelArtifactId(spec), "1.0.0-SNAPSHOT", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.util.projectmap.standalone", "${emodelVersion}", null);
		// EModelUpgrades — the one-call consumption helper the round-trip test drives.
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder.projectmap", "${emodelVersion}",
				null);
		dep(sb, "org.junit.jupiter", "junit-jupiter", "5.10.2", "test");
		dep(sb, "org.slf4j", "slf4j-simple", "2.0.16", "test");
		sb.append("  </dependencies>\n\n");
		sb.append("  <build>\n    <plugins>\n");
		sb.append("      <plugin>\n        <groupId>org.apache.maven.plugins</groupId>\n");
		sb.append("        <artifactId>maven-surefire-plugin</artifactId>\n        <version>3.2.5</version>\n");
		sb.append("      </plugin>\n");
		sb.append("    </plugins>\n  </build>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The example consumer's round-trip test: persist a v{@code <initial>} instance, load it through the
	 * framework's upgrading {@link org.eclipse.emf.ecore.resource.ResourceSet}, and assert it comes back
	 * at the next version with {@code Item.quantity} defaulted to 1. Reads reflectively — the example is
	 * a dynamic model. This is the read side an application ships (against the model as a bundle dependency).
	 */
	static String renderConsumerTest(EModelProjectSpec spec) {
		String model = spec.getModelName();
		String base = spec.getBasePackage();
		String ext = spec.getModelFileBaseName();
		String v1 = spec.getInitialVersion();
		String v2 = nextMinorVersion(v1);
		String prefix = spec.nsUriVersionPrefix();
		String builderClass = AdoptionScaffold.evolutionBuilderClassName(model);
		String facadeClass = RuntimeAdapterScaffold.facadeClassName(model);
		StringBuilder sb = new StringBuilder();
		sb.append("package ").append(base).append(";\n\n");
		sb.append("import static org.junit.jupiter.api.Assertions.assertEquals;\n");
		sb.append("import static org.junit.jupiter.api.Assertions.assertNotNull;\n\n");
		sb.append("import java.nio.file.Files;\n");
		sb.append("import java.nio.file.Path;\n");
		sb.append("import java.util.List;\n\n");
		sb.append("import org.eclipse.emf.common.util.URI;\n");
		sb.append("import org.eclipse.emf.ecore.EClass;\n");
		sb.append("import org.eclipse.emf.ecore.EFactory;\n");
		sb.append("import org.eclipse.emf.ecore.EObject;\n");
		sb.append("import org.eclipse.emf.ecore.EPackage;\n");
		sb.append("import org.eclipse.emf.ecore.resource.Resource;\n");
		sb.append("import org.eclipse.emf.ecore.resource.ResourceSet;\n");
		sb.append("import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;\n");
		sb.append("import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;\n");
		sb.append("import org.junit.jupiter.api.Test;\n\n");
		sb.append("import com.humanfactor.emf.emodel.EModelEvolution;\n");
		sb.append("import com.humanfactor.emf.emodel.evolutionbuilder.EModelEvolutionBuilderFactory;\n");
		sb.append("import com.humanfactor.emf.emodel.evolutionbuilder.projectmap.EModelUpgrades;\n");
		sb.append("import com.humanfactor.emf.emodel.upgrade.UpgradingResourceSet;\n");
		sb.append("import ").append(base).append(".builder.").append(builderClass).append(";\n");
		sb.append("import ").append(base).append(".runtime.").append(facadeClass).append(";\n\n");
		sb.append("/**\n");
		sb.append(" * How an application consumes the evolvable ").append(model).append(" model: persist a v")
				.append(v1).append(" instance, then read it\n");
		sb.append(" * back upgraded to v").append(v2)
				.append(" (Item.quantity defaulted to 1). Five equivalent styles, from the\n");
		sb.append(" * framework's purpose-built ResourceSet to pure registry discovery — all return current-version\n");
		sb.append(" * objects from getResource(oldUri, true).\n");
		sb.append(" */\n");
		sb.append("public class Consume").append(model).append("Test {\n\n");
		sb.append("\tprivate static final String V1 = \"").append(prefix).append("/").append(v1).append("\";\n");
		sb.append("\tprivate static final String V2 = \"").append(prefix).append("/").append(v2).append("\";\n\n");

		// Style 1 — the framework's purpose-built all-in-one ResourceSet.
		sb.append("\t/**\n");
		sb.append("\t * Style 1 — the framework's all-in-one {@link UpgradingResourceSet}: a ResourceSet subclass\n");
		sb.append("\t * that wires itself from the evolution. Construct it, call init(), and every\n");
		sb.append("\t * getResource(oldUri, true) upgrades to the terminal version. It keeps its own isolated\n");
		sb.append("\t * resource-factory registry, so it reads/writes only this model's formats.\n");
		sb.append("\t */\n");
		sb.append("\t@Test\n");
		sb.append("\tvoid loadsUpgraded_allInOneResourceSet() throws Exception {\n");
		sb.append("\t\tPath oldFile = writeV1Instance();\n");
		sb.append("\t\tEModelEvolution evolution = new EModelEvolutionBuilderFactory(new ").append(builderClass)
				.append("()).createEModelEvolution();\n");
		sb.append("\t\tUpgradingResourceSet resourceSet = new UpgradingResourceSet(evolution);\n");
		sb.append("\t\tresourceSet.init();\n");
		sb.append("\t\tassertUpgraded(resourceSet.getResource(URI.createFileURI(oldFile.toString()), true));\n");
		sb.append("\t}\n\n");

		// Style 2 — the framework helper (one line, no generated code).
		sb.append("\t/**\n");
		sb.append("\t * Style 2 — the framework helper, one line, no generated code: wire any existing ResourceSet\n");
		sb.append("\t * from the model's evolution builder.\n");
		sb.append("\t */\n");
		sb.append("\t@Test\n");
		sb.append("\tvoid loadsUpgraded_frameworkHelper() throws Exception {\n");
		sb.append("\t\tPath oldFile = writeV1Instance();\n");
		sb.append("\t\tResourceSet resourceSet = EModelUpgrades.install(new ResourceSetImpl(), new ")
				.append(builderClass).append("());\n");
		sb.append("\t\tassertUpgraded(resourceSet.getResource(URI.createFileURI(oldFile.toString()), true));\n");
		sb.append("\t}\n\n");

		// Style 3 — the generated facade.
		sb.append("\t/** Style 3 — the generated ").append(facadeClass)
				.append(" facade: the same wiring behind a typed, discoverable name. */\n");
		sb.append("\t@Test\n");
		sb.append("\tvoid loadsUpgraded_generatedFacade() throws Exception {\n");
		sb.append("\t\tPath oldFile = writeV1Instance();\n");
		sb.append("\t\tResourceSet resourceSet = ").append(facadeClass).append(".upgradingResourceSet();\n");
		sb.append("\t\tassertUpgraded(resourceSet.getResource(URI.createFileURI(oldFile.toString()), true));\n");
		sb.append("\t}\n\n");

		// Style 4 — global "it just works".
		sb.append("\t/**\n");
		sb.append("\t * Style 4 — \"it just works\": one global install at start-up, after which a plain, unwired\n");
		sb.append("\t * ResourceSet upgrades on load. Convenient for an app entry point; mutates EMF's global registries.\n");
		sb.append("\t */\n");
		sb.append("\t@Test\n");
		sb.append("\tvoid loadsUpgraded_globalInstall() throws Exception {\n");
		sb.append("\t\tPath oldFile = writeV1Instance();\n");
		sb.append("\t\t").append(facadeClass).append(".installGlobally();\n");
		sb.append("\t\tResourceSet resourceSet = new ResourceSetImpl();\n");
		sb.append("\t\tassertUpgraded(resourceSet.getResource(URI.createFileURI(oldFile.toString()), true));\n");
		sb.append("\t}\n\n");

		// Style 5 — registry discovery: read the evolution from the global registry, no generated code.
		sb.append("\t/**\n");
		sb.append("\t * Style 5 — pure registry discovery: the framework scans the classpath and publishes each\n");
		sb.append("\t * model's whole evolution into the global EModelEvolution.Registry, keyed by nsURI (in Eclipse\n");
		sb.append("\t * the platform does, from the model's extensions). The all-in-one ResourceSet then resolves\n");
		sb.append("\t * its own evolution from that registry — UpgradingResourceSet.fromRegistry(nsURI) — so the app\n");
		sb.append("\t * hands it only a nsURI it already knows, with no reference to the generated builder or facade\n");
		sb.append("\t * anywhere in this method.\n");
		sb.append("\t */\n");
		sb.append("\t@Test\n");
		sb.append("\tvoid loadsUpgraded_registryDiscovery() throws Exception {\n");
		sb.append("\t\tEModelUpgrades.registerScannedEvolutions();   // framework assembles evolutions from the scan\n");
		sb.append("\t\tassertNotNull(EModelEvolution.Registry.INSTANCE.getEModelEvolution(V1),\n");
		sb.append("\t\t\t\t\"the model's evolution is discovered in the global registry\");\n");
		sb.append("\t\tPath oldFile = writeV1Instance();\n");
		sb.append("\t\t// The ResourceSet resolves its evolution from the global registry itself — none passed in.\n");
		sb.append("\t\tUpgradingResourceSet resourceSet = UpgradingResourceSet.fromRegistry(V1);\n");
		sb.append("\t\tresourceSet.init();\n");
		sb.append("\t\tassertUpgraded(resourceSet.getResource(URI.createFileURI(oldFile.toString()), true));\n");
		sb.append("\t}\n\n");

		// Shared assertion.
		sb.append("\t/** Every style upgrades to the terminal version and defaults the added Item.quantity to 1. */\n");
		sb.append("\tprivate void assertUpgraded(Resource loaded) {\n");
		sb.append("\t\tEObject root = loaded.getContents().get(0);\n");
		sb.append("\t\tassertEquals(V2, root.eClass().getEPackage().getNsURI(), \"migrated to the terminal version\");\n");
		sb.append("\t\tEObject item = (EObject) ((List<?>) root.eGet(root.eClass().getEStructuralFeature(\"items\"))).get(0);\n");
		sb.append("\t\tObject quantity = item.eGet(item.eClass().getEStructuralFeature(\"quantity\"));\n");
		sb.append("\t\tassertEquals(Integer.valueOf(1), quantity, \"the migrator defaulted Item.quantity\");\n");
		sb.append("\t}\n\n");

		// The v1 fixture: persist a v1 instance the way a v1 application would have.
		sb.append("\t/** Persist a v").append(v1).append(" ").append(model).append(" (a ").append(model)
				.append(" containing one Item) to a temp file, the way a v").append(v1).append(" app would have. */\n");
		sb.append("\t@SuppressWarnings(\"unchecked\")\n");
		sb.append("\tprivate Path writeV1Instance() throws Exception {\n");
		sb.append("\t\tResourceSet resourceSet = EModelUpgrades.install(new ResourceSetImpl(), new ")
				.append(builderClass).append("());\n");
		sb.append("\t\tEPackage pkg = resourceSet.getPackageRegistry().getEPackage(V1);\n");
		sb.append("\t\tassertNotNull(pkg, \"v").append(v1).append(" package not registered\");\n");
		sb.append("\t\tEFactory factory = pkg.getEFactoryInstance();\n");
		sb.append("\t\tEClass modelClass = (EClass) pkg.getEClassifier(\"").append(model).append("\");\n");
		sb.append("\t\tEClass itemClass = (EClass) pkg.getEClassifier(\"Item\");\n");
		sb.append("\t\tEObject root = factory.create(modelClass);\n");
		sb.append("\t\troot.eSet(modelClass.getEStructuralFeature(\"name\"), \"demo\");\n");
		sb.append("\t\tEObject item = factory.create(itemClass);\n");
		sb.append("\t\titem.eSet(itemClass.getEStructuralFeature(\"label\"), \"widget\");\n");
		sb.append("\t\t((List<EObject>) root.eGet(modelClass.getEStructuralFeature(\"items\"))).add(item);\n");
		sb.append("\t\tPath oldFile = Files.createTempFile(\"").append(ext).append("\", \".").append(ext)
				.append("\");\n");
		sb.append("\t\tResource source = new XMIResourceFactoryImpl().createResource(URI.createFileURI(oldFile.toString()));\n");
		sb.append("\t\tsource.getContents().add(root);\n");
		sb.append("\t\tsource.save(null);\n");
		sb.append("\t\treturn oldFile;\n");
		sb.append("\t}\n");
		sb.append("}\n");
		return sb.toString();
	}

	static String renderPom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
		sb.append("  <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("  <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("  <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  <packaging>jar</packaging>\n\n");
		sb.append("  <name>").append(spec.getModelName()).append(" EModel project</name>\n\n");
		sb.append("  <properties>\n");
		sb.append("    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n");
		sb.append("    <maven.compiler.release>17</maven.compiler.release>\n");
		sb.append("    <emodelVersion>").append(spec.getEmodelVersion()).append("</emodelVersion>\n");
		sb.append("  </properties>\n\n");
		sb.append("  <dependencies>\n");
		dep(sb, "com.humanfactor.emf", "emodel", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder.projectmap", "${emodelVersion}",
				null);
		dep(sb, "org.junit.jupiter", "junit-jupiter", "5.10.2", "test");
		sb.append("  </dependencies>\n\n");
		sb.append("  <build>\n    <plugins>\n");
		sb.append("      <plugin>\n        <groupId>com.humanfactor.emf</groupId>\n");
		sb.append("        <artifactId>emodel-maven-plugin</artifactId>\n");
		sb.append("        <version>${emodelVersion}</version>\n");
		sb.append("        <configuration>\n");
		sb.append("          <modelName>").append(spec.getModelName()).append("</modelName>\n");
		sb.append("          <basePackage>").append(spec.getBasePackage()).append("</basePackage>\n");
		sb.append("          <nsUriBase>").append(spec.getNsUriBase()).append("</nsUriBase>\n");
		sb.append("          <modelFileBaseName>").append(spec.getModelFileBaseName())
				.append("</modelFileBaseName>\n");
		sb.append("        </configuration>\n");
		sb.append("      </plugin>\n");
		sb.append("    </plugins>\n  </build>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	// ===================== Option B: living/legacy/migration split =====================

	/**
	 * Scaffolds the Option B three-module reactor: a {@code model/} module holding the living tip, a
	 * {@code migration/} module holding the copiers/migrators/evolution-builder (which depends on both
	 * siblings), and a {@code legacy/} module that {@code freeze-and-bump} fills with frozen versions and
	 * their generated code. A fresh split project starts with only the living tip; the legacy and
	 * migration modules are configured-but-empty, populated as the model evolves. The evolution builder
	 * lives in {@code migration/} and lists both the living and legacy project names so the runtime scan
	 * aggregates the packages across both bundles. See {@code docs/EModel-Living-Legacy-Split-Design.md}.
	 */
	private static List<Path> generateSplit(EModelProjectSpec spec, Path projectRoot) throws IOException {
		List<Path> written = new ArrayList<Path>();
		boolean pde = spec.isPde();
		String javaDir = moduleJavaDir(spec);   // src/main/java (Maven/Tycho) or src (native PDE)
		String modelDir = moduleModelDir(spec);  // src/main/resources/model or model
		String migrationPkg = migrationBasePackage(spec);          // the migration scaffold code's package
		String migrationPkgPath = migrationPkg.replace('.', '/');
		// Native PDE names each project dir after its BSN (<livingBsn>[.legacy|.migration]); Maven/Tycho use
		// the generic model/legacy/migration reactor folders.
		Path modelRoot = projectRoot.resolve(moduleDirName(spec, "model"));
		Path legacyRoot = projectRoot.resolve(moduleDirName(spec, "legacy"));
		Path migrationRoot = projectRoot.resolve(moduleDirName(spec, "migration"));

		// --- living module (the tip): a version-free live-model tip at the corpus root (its nsURI carries
		//     the version, which freeze-and-bump advances). Version-free is required by the two-root
		//     freeze-and-bump's main path; a versioned tip would be rewritten in place at the wrong path. ---
		write(modelRoot.resolve(modelDir + "/" + spec.getModelFileBaseName() + ".ecore"), renderEcore(spec), written);
		if (spec.isGenerated()) {
			write(modelRoot.resolve(modelDir + "/" + spec.getModelFileBaseName() + ".genmodel"),
					renderGenmodel(spec), written);
		}
		// The living bundle's plugin.xml: declares the tip's dynamic_package so the tip is discoverable by the
		// standalone classpath scan (freeze-and-bump advances the declared version as it bumps the tip).
		// Maven/Tycho ship it via src/main/resources → jar root; native PDE ships it from the bundle root and
		// needs it listed in bin.includes (added below, once the envelope has written build.properties).
		write(splitPluginXmlPath(modelRoot, spec), renderLivingPluginXml(spec, spec.getInitialVersion()), written);
		writeSplitModuleEnvelope(modelRoot, "model", spec, written);

		// --- migration module: the base copier + evolution builder (which names living + legacy). Native PDE
		//     places this scaffold code under the migration bundle's own package (<migrationBsn>.*); the
		//     per-step copiers/migrators/runtime land here as freeze-and-bump adds them. ---
		write(migrationRoot.resolve(javaDir + "/" + migrationPkgPath + "/upgrade/"
				+ AdoptionScaffold.baseCopierClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderBaseCopier(spec.getModelName(), migrationPkg, spec.nsUriVersionPrefix()),
				written);
		write(migrationRoot.resolve(javaDir + "/" + migrationPkgPath + "/builder/"
				+ AdoptionScaffold.evolutionOverlayClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderEvolutionOverlay(spec.getModelName(), migrationPkg),
				written);
		write(migrationRoot.resolve(javaDir + "/" + migrationPkgPath + "/builder/"
				+ AdoptionScaffold.evolutionBuilderClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderEvolutionBuilder(spec.getModelName(), migrationPkg,
						spec.nsUriVersionPrefix(), spec.getModelFileBaseName(), spec.getInitialVersion(),
						java.util.Arrays.asList(modelArtifactId(spec), legacyArtifactId(spec))),
				written);
		// The migration bundle's plugin.xml: empty now, an emodel_migrator per step after freeze-and-bump.
		write(splitPluginXmlPath(migrationRoot, spec), renderEmptyPluginXml(), written);
		writeSplitModuleEnvelope(migrationRoot, "migration", spec, written);

		// --- legacy module: frozen versions + their generated code (empty until the first freeze-and-bump). ---
		// The legacy bundle's plugin.xml: empty now, a dynamic_package per frozen version after freeze-and-bump.
		write(splitPluginXmlPath(legacyRoot, spec), renderEmptyPluginXml(), written);
		writeSplitModuleEnvelope(legacyRoot, "legacy", spec, written);

		// Native PDE has no Maven resources step, so plugin.xml ships only if bin.includes lists it (Maven/Tycho
		// copy src/main/resources to the jar root, so they need no such entry). The envelopes above wrote each
		// module's build.properties; add plugin.xml to each now that they exist.
		if (pde) {
			for (Path module : new Path[] { modelRoot, legacyRoot, migrationRoot }) {
				BuildPropertiesEngine.ensureBinIncludes(module.resolve("build.properties"),
						java.util.Collections.singletonList("plugin.xml"));
			}
		}

		// --- the "reactor" root: a Tycho reactor + .target (tycho), a plain pom reactor (maven), or — for a
		//     native PDE split — NO parent at all: the plug-ins are standalone workspace projects, and the
		//     shared .target + category.xml live in a dedicated <livingBsn>.releng project (nothing at the
		//     workspace root itself), with the deployable feature in <livingBsn>.feature. ---
		List<String> modules = java.util.Arrays.asList("model", "legacy", "migration");
		if (pde) {
			writePdeReleng(projectRoot, spec, written);
			writePdeFeature(projectRoot, spec, modelArtifactId(spec), written);
		} else if (spec.isTycho()) {
			String targetFile = spec.getArtifactId() + ".target";
			write(projectRoot.resolve("pom.xml"), TychoScaffold.reactorParentPom(spec, modules, targetFile), written);
			write(projectRoot.resolve(targetFile), TychoScaffold.targetPlatform(spec), written);
			write(projectRoot.resolve(".project"), renderDotProject(spec.getArtifactId(), false, false), written);
			write(projectRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
			write(projectRoot.resolve("README.md"), renderSplitReadme(spec), written);
		} else {
			write(projectRoot.resolve("pom.xml"), renderSplitParentPom(spec, modules), written);
			write(projectRoot.resolve(".project"), renderDotProject(spec.getArtifactId(), false, false), written);
			write(projectRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
			write(projectRoot.resolve("README.md"), renderSplitReadme(spec), written);
		}

		// Guarantee the source folders each module's .classpath / build.properties declares exist, even for a
		// module with no content of one kind yet (an empty legacy, a dynamic model with no Java) — an absent
		// source folder is a JDT "missing required source folder", and a build.properties source.. that does
		// not exist fails a PDE/Tycho plug-in build. Native PDE also needs an (empty) model/ so bin.includes
		// resolves.
		String resourceOrModelDir = pde ? "model" : "src/main/resources";
		for (Path module : new Path[] { modelRoot, legacyRoot, migrationRoot }) {
			Files.createDirectories(module.resolve(javaDir));
			Files.createDirectories(module.resolve(resourceOrModelDir));
		}
		return written;
	}

	/**
	 * Writes a fresh-split module's envelope — pom, IDE files, prefs/README and (for a Tycho split) the
	 * static {@code MANIFEST.MF} + {@code build.properties}. The content files (ecore/genmodel, base copier,
	 * evolution builder) are written by the caller. Mirrors the extract engine's envelope, so a scaffolded
	 * and an extracted split are identical in shape for either packaging. {@code role} is {@code
	 * model}/{@code legacy}/{@code migration}.
	 */
	private static void writeSplitModuleEnvelope(Path moduleRoot, String role, EModelProjectSpec spec,
			List<Path> written) throws IOException {
		boolean model = "model".equals(role);
		boolean legacy = "legacy".equals(role);
		// The .project name is the module directory — the dotted BSN for native PDE, else the generic role.
		String projectName = moduleDirName(spec, role);
		if (spec.isPde()) {
			// Native PDE: no pom. A static MANIFEST + PDE build.properties/.project/.classpath, built by PDE.
			// The fresh scaffold's migration code lands under the migration bundle's own package, so its
			// manifest exports <migrationBsn>.builder (not the shared basePackage).
			String manifest = model ? PdeScaffold.modelManifest(spec)
					: legacy ? PdeScaffold.legacyManifest(spec)
							: PdeScaffold.migrationManifest(spec, modelArtifactId(spec), migrationBasePackage(spec));
			write(moduleRoot.resolve("META-INF/MANIFEST.MF"), manifest, written);
			write(moduleRoot.resolve("build.properties"), PdeScaffold.buildProperties(), written);
			write(moduleRoot.resolve(".project"), PdeScaffold.dotProject(projectName, model), written);
			write(moduleRoot.resolve(".classpath"), PdeScaffold.dotClasspath(), written);
		} else if (spec.isTycho()) {
			String pom = model ? TychoScaffold.modelPom(spec)
					: legacy ? TychoScaffold.legacyPom(spec) : TychoScaffold.migrationPom(spec);
			write(moduleRoot.resolve("pom.xml"), pom, written);
			String manifest = model ? TychoScaffold.modelManifest(spec)
					: legacy ? TychoScaffold.legacyManifest(spec)
							: TychoScaffold.migrationManifest(spec, modelArtifactId(spec));
			write(moduleRoot.resolve("META-INF/MANIFEST.MF"), manifest, written);
			write(moduleRoot.resolve("build.properties"), TychoScaffold.buildProperties(), written);
			write(moduleRoot.resolve(".project"), TychoScaffold.dotProjectPde(role, model), written);
			write(moduleRoot.resolve(".classpath"), TychoScaffold.dotClasspathPde(), written);
		} else {
			String pom = model ? renderModelBundlePom(spec)
					: legacy ? renderLegacyPom(spec) : renderMigrationPom(spec);
			write(moduleRoot.resolve("pom.xml"), pom, written);
			// The model module is EModel-managed (freeze-and-bump runs there); legacy/migration are plain.
			write(moduleRoot.resolve(".project"),
					model ? renderDotProject(role) : renderDotProject(role, true, false), written);
			write(moduleRoot.resolve(".classpath"), renderDotClasspath(), written);
		}
		if (model) {
			write(moduleRoot.resolve(EModelSettings.SETTINGS_PATH), renderSplitLivingSettings(spec), written);
		}
		write(moduleRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
		write(moduleRoot.resolve("README.md"), renderSplitModuleReadme(spec, role), written);
	}

	/**
	 * Writes the native-PDE <b>releng</b> project ({@code <livingBsn>.releng/}) holding the shared
	 * self-contained {@code .target} + {@code category.xml} (+ a plain {@code .project} and the reactor
	 * README). With no parent reactor, these shared files need a home; a small releng project keeps the
	 * workspace root itself clean. Non-destructive {@link #write}.
	 */
	static void writePdeReleng(Path projectRoot, EModelProjectSpec spec, List<Path> written) throws IOException {
		String relengDir = relengProjectName(spec);
		write(projectRoot.resolve(relengDir + "/" + livingBsn(spec) + ".target"), PdeScaffold.targetPlatform(spec),
				written);
		write(projectRoot.resolve(relengDir + "/category.xml"),
				PdeScaffold.categoryXml(spec, PdeScaffold.featureProjectName(spec)), written);
		write(projectRoot.resolve(relengDir + "/.project"), PdeScaffold.plainDotProject(relengDir), written);
		write(projectRoot.resolve(relengDir + "/README.md"), renderSplitReadme(spec), written);
	}

	/**
	 * Writes the native-PDE feature project ({@code <livingBsn>.feature/}: feature.xml + build.properties +
	 * .project with the PDE feature nature) aggregating the split's three plug-ins, so the model can be
	 * exported as one deployable feature via the Export wizard. {@code livingBundle} is the living module's
	 * bundle name (the {@code <livingBsn>} model module, or the preserved original). Non-destructive
	 * {@link #write}.
	 */
	static void writePdeFeature(Path projectRoot, EModelProjectSpec spec, String livingBundle, List<Path> written)
			throws IOException {
		String featureDir = PdeScaffold.featureProjectName(spec);
		write(projectRoot.resolve(featureDir + "/feature.xml"), PdeScaffold.featureXml(spec, livingBundle), written);
		write(projectRoot.resolve(featureDir + "/build.properties"), PdeScaffold.featureBuildProperties(), written);
		write(projectRoot.resolve(featureDir + "/.project"), PdeScaffold.featureDotProject(featureDir), written);
	}

	/** The living module's settings: the model identity plus the legacy/migration roots freeze-and-bump routes to. */
	static String renderSplitLivingSettings(EModelProjectSpec spec) {
		// The sibling dirs are relative to THIS (the living) project's root. In a Maven/Tycho reactor the modules
		// are the generic ../legacy, ../migration folders; a native-PDE split names each project dir after its
		// BSN and lays them out as workspace-root siblings, so the same ../<dir> shape points at ../<livingBsn>.legacy.
		String legacyModelDir = "../" + moduleDirName(spec, "legacy") + "/" + moduleModelDir(spec);
		String migrationOutputDir = "../" + moduleDirName(spec, "migration") + "/" + moduleJavaDir(spec);
		EModelSettings settings = new EModelSettings()
				.set(EModelSettings.MODEL_NAME, spec.getModelName())
				.set(EModelSettings.BASE_PACKAGE, spec.getBasePackage())
				.set(EModelSettings.NS_URI_BASE, spec.getNsUriBase())
				.set(EModelSettings.HOST, spec.getHost())
				.set(EModelSettings.MODEL_FILE_BASE_NAME, spec.getModelFileBaseName())
				.set(EModelSettings.MODEL_DIRECTORY, moduleModelDir(spec))
				.set(EModelSettings.OUTPUT_DIRECTORY, moduleJavaDir(spec))
				.set(EModelSettings.PROJECT_NAME, modelArtifactId(spec))
				// Option B: the sibling projects, resolved from here so the Lineage view / checks and the
				// freeze-and-bump driver reach the legacy corpus and migration output directly from the living root.
				.set(EModelSettings.LEGACY_PROJECT_NAME, legacyArtifactId(spec))
				.set(EModelSettings.LEGACY_MODEL_DIRECTORY, legacyModelDir)
				.set(EModelSettings.MIGRATION_PROJECT_NAME, migrationArtifactId(spec))
				.set(EModelSettings.MIGRATION_OUTPUT_DIRECTORY, migrationOutputDir);
		// Native PDE gives the migration project its own package (= its BSN); record it so freeze-and-bump lands
		// the copiers/migrators there. Absent for Maven/Tycho, where the migration code shares BASE_PACKAGE.
		if (spec.isPde()) {
			settings.set(EModelSettings.MIGRATION_BASE_PACKAGE, migrationBasePackage(spec));
		}
		return settings.render();
	}

	/** The split reactor's parent (aggregator) pom: the model + legacy + migration modules and shared properties. */
	static String renderSplitParentPom(EModelProjectSpec spec) {
		return renderSplitParentPom(spec, java.util.Arrays.asList("model", "legacy", "migration"));
	}

	/**
	 * The split reactor's parent (aggregator) pom over the given {@code modules} — the full three-module set
	 * for a standard reactor, or just {@code legacy}/{@code migration} for a preserve-original split (whose
	 * living module is the untouched original outside this reactor).
	 */
	static String renderSplitParentPom(EModelProjectSpec spec, List<String> modules) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
		sb.append("  <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("  <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("  <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  <packaging>pom</packaging>\n\n");
		sb.append("  <name>").append(spec.getModelName()).append(" EModel (living/legacy split reactor)</name>\n\n");
		sb.append("  <properties>\n");
		sb.append("    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n");
		sb.append("    <maven.compiler.release>17</maven.compiler.release>\n");
		sb.append("    <emodelVersion>").append(spec.getEmodelVersion()).append("</emodelVersion>\n");
		sb.append("  </properties>\n\n");
		sb.append("  <modules>\n");
		for (String module : modules) {
			sb.append("    <module>").append(module).append("</module>\n");
		}
		sb.append("  </modules>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The legacy module's pom: an OSGi bundle ({@code Bundle-SymbolicName = <project>-legacy}) that ships
	 * the frozen versions' Ecores and their generated code. Carries the {@code emodel-maven-plugin} so
	 * {@code mvn emodel:generate-all} builds the frozen snapshots' genmodels into version-stamped types.
	 */
	static String renderLegacyPom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		splitChildHeader(sb, spec, legacyArtifactId(spec), "bundle",
				spec.getModelName() + " legacy versions (frozen Ecores + generated code)");
		sb.append("  <dependencies>\n");
		dep(sb, "com.humanfactor.emf", "emodel", "${emodelVersion}", null);
		dep(sb, "org.eclipse.emf", "org.eclipse.emf.ecore", "2.35.0", null);
		dep(sb, "org.eclipse.emf", "org.eclipse.emf.ecore.xmi", "2.36.0", null);
		sb.append("  </dependencies>\n\n");
		sb.append("  <build>\n    <plugins>\n");
		bundlePlugin(sb, legacyArtifactId(spec));
		emodelPlugin(sb, spec);
		sb.append("    </plugins>\n  </build>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The migration module's pom: the copiers, migrators and evolution builder. Depends on <b>both</b> the
	 * living model bundle and the legacy bundle (the terminal type-safe copier's cross-version edge lives
	 * here) plus the framework runtime.
	 */
	static String renderMigrationPom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		splitChildHeader(sb, spec, migrationArtifactId(spec), "jar",
				spec.getModelName() + " migration (copiers, migrators, evolution builder)");
		sb.append("  <dependencies>\n");
		dep(sb, spec.getGroupId(), modelArtifactId(spec), "1.0.0-SNAPSHOT", null);
		dep(sb, spec.getGroupId(), legacyArtifactId(spec), "1.0.0-SNAPSHOT", null);
		dep(sb, "com.humanfactor.emf", "emodel", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder.projectmap", "${emodelVersion}",
				null);
		dep(sb, "org.junit.jupiter", "junit-jupiter", "5.10.2", "test");
		sb.append("  </dependencies>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The Maven (jar) runtime-adapter module's pom: depends on the migration module (for the evolution builder
	 * + migrators the facade wires) and the framework runtime. Mirrors {@link #renderMigrationPom} but keeps the
	 * runtime bundle a thin consumer-facing layer over migration.
	 */
	static String renderRuntimePom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		splitChildHeader(sb, spec, runtimeArtifactId(spec), "jar",
				spec.getModelName() + " runtime adapter (batch-upgrade facade + configurer)");
		sb.append("  <dependencies>\n");
		dep(sb, spec.getGroupId(), migrationArtifactId(spec), "1.0.0-SNAPSHOT", null);
		dep(sb, "com.humanfactor.emf", "emodel", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder", "${emodelVersion}", null);
		dep(sb, "com.humanfactor.emf", "com.humanfactor.emf.emodel.evolutionbuilder.projectmap", "${emodelVersion}",
				null);
		sb.append("  </dependencies>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * Writes the envelope of a dedicated runtime-adapter MODULE in a Maven/Tycho split reactor at {@code
	 * runtimeRoot} — the sibling of the migration module holding the generated {@code <Model>Upgrade} facade +
	 * configurer. Mirrors the migration module's envelope: a Tycho {@code eclipse-plugin} (pom + MANIFEST
	 * requiring the migration bundle + {@code build.properties}/{@code .project}/{@code .classpath}) or a plain
	 * Maven jar (pom + m2e {@code .project}/{@code .classpath}), plus the Maven-layout source folders. The facade
	 * sources are written separately under {@code src/main/java}. Non-destructive; returns the files written.
	 */
	public static List<Path> writeRuntimeModuleEnvelope(EModelProjectSpec spec, Path runtimeRoot) throws IOException {
		List<Path> written = new ArrayList<Path>();
		String runtimeBsn = runtimeArtifactId(spec);
		if (spec.isTycho()) {
			write(runtimeRoot.resolve("pom.xml"), TychoScaffold.runtimePom(spec), written);
			write(runtimeRoot.resolve("META-INF/MANIFEST.MF"),
					TychoScaffold.runtimeManifest(runtimeBsn, migrationArtifactId(spec), spec.getBasePackage()),
					written);
			write(runtimeRoot.resolve("build.properties"), TychoScaffold.buildProperties(), written);
			write(runtimeRoot.resolve(".project"), TychoScaffold.dotProjectPde("runtime", false), written);
			write(runtimeRoot.resolve(".classpath"), TychoScaffold.dotClasspathPde(), written);
		} else {
			write(runtimeRoot.resolve("pom.xml"), renderRuntimePom(spec), written);
			write(runtimeRoot.resolve(".project"), renderDotProject("runtime", true, false), written);
			write(runtimeRoot.resolve(".classpath"), renderDotClasspath(), written);
		}
		write(runtimeRoot.resolve(RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
		Files.createDirectories(runtimeRoot.resolve("src/main/java"));
		Files.createDirectories(runtimeRoot.resolve("src/main/resources"));
		return written;
	}

	/**
	 * Returns {@code reactorPomXml} with a {@code <module>moduleName</module>} added to its {@code <modules>}
	 * block, so a runtime module created after the split joins the reactor build. Idempotent: if the module is
	 * already listed (or there is no {@code <modules>} block), the text is returned unchanged. A minimal string
	 * splice that preserves the surrounding pom exactly.
	 */
	public static String withModule(String reactorPomXml, String moduleName) {
		if (reactorPomXml == null) {
			return null;
		}
		String entry = "<module>" + moduleName + "</module>";
		int close = reactorPomXml.indexOf("</modules>");
		if (close < 0 || reactorPomXml.substring(0, close).contains(entry)) {
			return reactorPomXml; // no reactor modules block, or already listed
		}
		// Indent the new entry to match the line that opens </modules>.
		int lineStart = reactorPomXml.lastIndexOf('\n', close - 1) + 1;
		String indent = reactorPomXml.substring(lineStart, close).replaceAll("\\S.*$", "");
		String insertion = indent + "  " + entry + "\n" + indent;
		return reactorPomXml.substring(0, close) + insertion + reactorPomXml.substring(close);
	}

	/** The shared preamble of a split child pom: header, parent, artifactId, packaging, name. */
	private static void splitChildHeader(StringBuilder sb, EModelProjectSpec spec, String artifactId, String packaging,
			String name) {
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<project xmlns=\"http://maven.apache.org/POM/4.0.0\"\n");
		sb.append("         xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n");
		sb.append("         xsi:schemaLocation=\"http://maven.apache.org/POM/4.0.0 "
				+ "http://maven.apache.org/xsd/maven-4.0.0.xsd\">\n");
		sb.append("  <modelVersion>4.0.0</modelVersion>\n\n");
		sb.append("  <parent>\n");
		sb.append("    <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("    <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("    <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  </parent>\n\n");
		sb.append("  <artifactId>").append(artifactId).append("</artifactId>\n");
		sb.append("  <packaging>").append(packaging).append("</packaging>\n\n");
		sb.append("  <name>").append(name).append("</name>\n\n");
	}

	/** The maven-bundle-plugin block with the given Bundle-SymbolicName (optional-resolution imports). */
	private static void bundlePlugin(StringBuilder sb, String bundleSymbolicName) {
		sb.append("      <plugin>\n");
		sb.append("        <groupId>org.apache.felix</groupId>\n");
		sb.append("        <artifactId>maven-bundle-plugin</artifactId>\n");
		sb.append("        <version>5.1.9</version>\n");
		sb.append("        <extensions>true</extensions>\n");
		sb.append("        <configuration>\n          <instructions>\n");
		sb.append("            <Bundle-SymbolicName>").append(bundleSymbolicName).append("</Bundle-SymbolicName>\n");
		sb.append("            <Import-Package>*;resolution:=optional</Import-Package>\n");
		sb.append("          </instructions>\n        </configuration>\n");
		sb.append("      </plugin>\n");
	}

	/** The emodel-maven-plugin block with the model's identity (drives generate-all / status / freeze-and-bump). */
	private static void emodelPlugin(StringBuilder sb, EModelProjectSpec spec) {
		sb.append("      <plugin>\n        <groupId>com.humanfactor.emf</groupId>\n");
		sb.append("        <artifactId>emodel-maven-plugin</artifactId>\n");
		sb.append("        <version>${emodelVersion}</version>\n");
		sb.append("        <configuration>\n");
		sb.append("          <modelName>").append(spec.getModelName()).append("</modelName>\n");
		sb.append("          <basePackage>").append(spec.getBasePackage()).append("</basePackage>\n");
		sb.append("          <nsUriBase>").append(spec.getNsUriBase()).append("</nsUriBase>\n");
		sb.append("          <modelFileBaseName>").append(spec.getModelFileBaseName()).append("</modelFileBaseName>\n");
		sb.append("        </configuration>\n      </plugin>\n");
	}

	/** The reactor's top-level README: what the three modules are and how a version bump flows across them. */
	static String renderSplitReadme(EModelProjectSpec spec) {
		String model = spec.getModelName();
		StringBuilder sb = new StringBuilder();
		sb.append("# ").append(model).append(" EModel (living/legacy split)\n\n");
		sb.append("A model that evolves across versions with the EModel framework, in the **Option B** three-module ")
				.append("split (see the framework's *Living/Legacy Split Design* doc). Initial version ")
				.append(spec.getInitialVersion()).append(" (`").append(spec.initialNsUri()).append("`).\n\n");
		sb.append("## Modules\n\n");
		sb.append("- **`model/`** (`").append(modelArtifactId(spec)).append("`) — the **living** tip: the current ")
				.append(".ecore").append(spec.isGenerated() ? " + .genmodel and its generated code" : " (dynamic)")
				.append(". This is the EModel-managed module you edit and run `freeze-and-bump` in.\n");
		sb.append("- **`legacy/`** (`").append(legacyArtifactId(spec)).append("`) — the **frozen** versions and ")
				.append("their generated code. Empty until the first `freeze-and-bump`, which snapshots the outgoing ")
				.append("version here.\n");
		sb.append("- **`migration/`** (`").append(migrationArtifactId(spec)).append("`) — the **copiers, migrators ")
				.append("and evolution builder**, depending on both siblings. Each `freeze-and-bump` scaffolds the ")
				.append("step's copier/migrator here.\n\n");
		sb.append("## Evolve\n\n");
		sb.append("From `model/`, `freeze-and-bump` freezes the outgoing version into `legacy/` (keeping generated ")
				.append("code when a genmodel is present, or dynamic when not) and scaffolds the migrator into ")
				.append("`migration/`, while the living tip is bumped in place:\n\n");
		sb.append("```bash\n");
		sb.append("cd model\n");
		sb.append("mvn emodel:freeze-and-bump -Demf.newVersion=<next>\n");
		sb.append("mvn -f .. verify                 # builds all three modules\n");
		sb.append("```\n");
		return sb.toString();
	}

	/** A per-module README pointing back at the reactor README. */
	static String renderSplitModuleReadme(EModelProjectSpec spec, String module) {
		String role;
		if ("model".equals(module)) {
			role = "the **living** model tip (current version). Edit the schema here and run `emodel:freeze-and-bump`.";
		} else if ("legacy".equals(module)) {
			role = "the **frozen** versions and their generated code. Populated by `freeze-and-bump`; empty at first.";
		} else {
			role = "the **copiers, migrators and evolution builder**. Depends on the living and legacy modules.";
		}
		return "# " + spec.getModelName() + " — `" + module + "` module\n\n"
				+ "This module holds " + role + "\n\n"
				+ "See the reactor [README](../README.md) for the whole living/legacy split.\n";
	}

	private static void dep(StringBuilder sb, String g, String a, String v, String scope) {
		sb.append("    <dependency>\n");
		sb.append("      <groupId>").append(g).append("</groupId>\n");
		sb.append("      <artifactId>").append(a).append("</artifactId>\n");
		sb.append("      <version>").append(v).append("</version>\n");
		if (scope != null) {
			sb.append("      <scope>").append(scope).append("</scope>\n");
		}
		sb.append("    </dependency>\n");
	}

	private static void write(Path file, String content, List<Path> written) throws IOException {
		if (Files.exists(file)) {
			return;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file.toAbsolutePath());
	}
}
