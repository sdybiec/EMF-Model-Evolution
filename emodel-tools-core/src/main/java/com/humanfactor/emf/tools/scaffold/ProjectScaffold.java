package com.humanfactor.emf.tools.scaffold;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.render.BuildPropertiesEngine;
import com.humanfactor.emf.tools.render.BundleLayout;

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
		String initialEcore = example ? ExampleModelScaffold.renderExampleEcore(spec, spec.getInitialVersion(), false)
				: renderEcore(spec);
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

		// The model module's pom: an OSGi bundle whose Bundle-SymbolicName is the name the evolution builder
		// scans for, carrying plugin.xml, so the IDE's launches, the Maven goals and a consumer of the jar all
		// discover its versions. A plain project registers its first version in src/main/resources/plugin.xml,
		// which Freeze and Bump then extends; the example writes its own, with both of its versions.
		write(modelRoot.resolve("pom.xml"), example ? renderModelBundlePom(spec) : renderPom(spec), written);
		if (!example) {
			write(modelRoot.resolve("src/main/resources/plugin.xml"), renderModelPluginXml(spec), written);
		}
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
			ExampleModelScaffold.writeExample(spec, projectRoot, modelRoot, written);
		} else {
			write(modelRoot.resolve("README.md"), renderReadme(spec), written);
		}
		return written;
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
	public static String renderDotProject(String projectName) {
		return renderDotProject(projectName, true, true);
	}

	/**
	 * A reactor module's {@code .project}, so the whole reactor imports as plain projects (File &gt;
	 * Import &gt; Existing Projects into Workspace) without a Maven import — every module carries the m2e
	 * nature + builder. {@code java} adds the JDT nature + builder (a jar module; a {@code pom} aggregator
	 * omits it); {@code emodel} adds the EModel nature + builder (only the model module is EModel-managed).
	 */
	public static String renderDotProject(String projectName, boolean java, boolean emodel) {
		DotProjectBuilder b = new DotProjectBuilder(projectName);
		if (java) {
			b.builder("org.eclipse.jdt.core.javabuilder");
		}
		// The m2e builder, so importing the project (even as a plain folder, not via Maven import) gives it
		// a configured Maven classpath container with no "Update Project" round-trip.
		b.builder("org.eclipse.m2e.core.maven2Builder");
		if (emodel) {
			b.builder(BUILDER_ID);
		}
		// m2e nature first (so m2e owns the Maven classpath container on import), then the JDT and EModel
		// natures. Pre-baking the m2e nature saves the developer the Configure > Convert-to-Maven step.
		b.nature("org.eclipse.m2e.core.maven2Nature");
		if (java) {
			b.nature("org.eclipse.jdt.core.javanature");
		}
		if (emodel) {
			b.nature(NATURE_ID);
		}
		return b.render();
	}

	/** The workspace-preferences file that pins a project's default text encoding. */
	public static final String RESOURCES_PREFS_PATH = ".settings/org.eclipse.core.resources.prefs";

	/**
	 * The JDT JRE-container classpath entry <b>bound to the {@code JavaSE-17} execution environment</b> — used
	 * by the PDE-flavored {@code .classpath}s so the container matches the manifest's {@code
	 * Bundle-RequiredExecutionEnvironment: JavaSE-17}. An unbound {@code org.eclipse.jdt.launching.JRE_CONTAINER}
	 * draws PDE's "the JRE container on the classpath is not a perfect match to the execution environment".
	 */
	static final String JRE_CONTAINER_JAVASE_17 =
			"org.eclipse.jdt.launching.JRE_CONTAINER/org.eclipse.jdt.internal.debug.ui.launcher.StandardVMType/JavaSE-17";

	/**
	 * The execution environment the framework bundles require — the floor an adopted/split plug-in's {@code
	 * Bundle-RequiredExecutionEnvironment} must meet so PDE does not flag "execution environment is lower than
	 * one of the plug-in's dependencies (com.humanfactor.emf.emodel)".
	 */
	public static final String FRAMEWORK_EXECUTION_ENVIRONMENT = "JavaSE-17";

	/**
	 * Pins the generated project's default text encoding to UTF-8, so Eclipse does not warn "Project has
	 * no explicit encoding set" and the sources are read the same everywhere. {@code encoding/<project>}
	 * (a literal token) sets the project resource's own default charset.
	 */
	public static String renderResourcesPrefs() {
		return "eclipse.preferences.version=1\n"
				+ "encoding/<project>=UTF-8\n";
	}

	/** The model module's {@code .classpath}: main sources + the JRE and Maven containers. */
	public static String renderDotClasspath() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<classpath>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src/main/java\"/>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src/main/resources\"/>\n"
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
			ExampleModelScaffold.appendExampleReadme(sb, spec);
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
	 * The model module's artifactId — which is also its OSGi {@code Bundle-SymbolicName} and the project
	 * name the evolution builder / classpath scan match on. In the example reactor the parent aggregator
	 * takes the plain project name (the artifactId the user gave), so the model bundle is suffixed
	 * {@code -model} to disambiguate; a plain single-module project keeps the artifactId as-is.
	 */
	public static String modelArtifactId(EModelProjectSpec spec) {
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

	// --- module layout: delegated to BundleLayout (§8), the one home for the packaging → location mapping. ---

	/** The module-relative Java source folder ({@code src} for native PDE, else {@code src/main/java}). */
	public static String moduleJavaDir(EModelProjectSpec spec) {
		return BundleLayout.of(spec).javaDir();
	}

	/** The module-relative corpus (Ecore) folder ({@code model} for native PDE, else {@code src/main/resources/model}). */
	public static String moduleModelDir(EModelProjectSpec spec) {
		return BundleLayout.of(spec).modelDir();
	}

	/** The module-relative resource root — the bundle root ({@code ""}) for native PDE, else {@code src/main/resources}. */
	public static String moduleResourceDir(EModelProjectSpec spec) {
		return BundleLayout.of(spec).resourceRoot();
	}

	/**
	 * Option B: the legacy module's Bundle-SymbolicName / artifactId. Native PDE uses the dotted convention
	 * ({@code <livingBsn>.legacy}); Maven/Tycho use {@code <project>-legacy}.
	 */
	public static String legacyArtifactId(EModelProjectSpec spec) {
		return spec.isPde() ? livingBsn(spec) + ".legacy" : spec.getArtifactId() + "-legacy";
	}

	/** Option B: the migration module's BSN/artifactId — {@code <livingBsn>.migration} (PDE) or {@code <project>-migration}. */
	public static String migrationArtifactId(EModelProjectSpec spec) {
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
	public static String migrationBasePackage(EModelProjectSpec spec) {
		return spec.isPde() ? migrationArtifactId(spec) : spec.getBasePackage();
	}

	/** The directory name for a split module — the BSN for native PDE (dir = BSN), else the generic role folder. */
	public static String moduleDirName(EModelProjectSpec spec, String role) {
		if (!spec.isPde()) {
			return role;
		}
		return "model".equals(role) ? modelArtifactId(spec)
				: "legacy".equals(role) ? legacyArtifactId(spec) : migrationArtifactId(spec);
	}

	/** The native-PDE releng project ({@code <livingBsn>.releng}) that holds the shared {@code .target} + {@code category.xml}. */
	public static String relengProjectName(EModelProjectSpec spec) {
		return livingBsn(spec) + ".releng";
	}

	/**
	 * The example model module's pom: an OSGi bundle whose {@code Bundle-SymbolicName} is the model
	 * module's artifactId ({@code <project>-model}), which the framework's runtime classpath scan matches
	 * against the evolution builder's project name.
	 * The bundle carries {@code plugin.xml} + the {@code .ecore}s (from {@code src/main/resources}), so a
	 * consumer that depends on it can discover the versions and upgrade instances.
	 */
	public static String renderModelBundlePom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		PomBuilder.preamble(sb);
		PomBuilder.parent(sb, spec);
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
	 * A plain project's {@code plugin.xml}: a {@code dynamic_package} + {@code content_parser} for its first
	 * version, at its versioned path. It lives in {@code src/main/resources}, so the build copies it to the bundle's
	 * root beside the {@code model/} folder its locations name; Freeze and Bump adds each next version, the migrator
	 * and the terminal {@code emodel_evolution}.
	 */
	static String renderModelPluginXml(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<?eclipse version=\"3.0\"?>\n");
		sb.append("<plugin>\n");
		appendDynamicPackageAt(sb, spec, spec.getInitialVersion(), versionedEcoreLocation(spec, spec.getInitialVersion()));
		sb.append("</plugin>\n");
		return sb.toString();
	}

	/**
	 * The split living (model) bundle's {@code plugin.xml}: one {@code dynamic_package} + {@code content_parser}
	 * for the live tip, whose ecore ships flat at {@code model/<base>.ecore} and whose nsURI carries {@code
	 * version} (freeze-and-bump advances it). This is what makes the tip discoverable by the standalone
	 * classpath scan (and the Eclipse platform registry), the same way {@link ExampleModelScaffold#renderExamplePluginXml}
	 * does for the single-project example.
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
		return BundleLayout.of(spec).pluginXml(moduleRoot);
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

	static String renderPom(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		PomBuilder.preamble(sb);
		sb.append("  <groupId>").append(spec.getGroupId()).append("</groupId>\n");
		sb.append("  <artifactId>").append(spec.getArtifactId()).append("</artifactId>\n");
		sb.append("  <version>1.0.0-SNAPSHOT</version>\n");
		sb.append("  <packaging>bundle</packaging>\n\n");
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
		// An OSGi bundle named as the evolution builder scans for (the artifactId), with plugin.xml from
		// src/main/resources at its root: that is how the runtime finds the model's versions.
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
		if (BundleLayout.of(spec).pluginXmlShippedViaBinIncludes()) {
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
		String resourceOrModelDir = BundleLayout.of(spec).resourceSourceDir();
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
	public static void writePdeReleng(Path projectRoot, EModelProjectSpec spec, List<Path> written) throws IOException {
		String relengDir = relengProjectName(spec);
		write(projectRoot.resolve(relengDir + "/" + livingBsn(spec) + ".target"), PdeScaffold.targetPlatform(spec),
				written);
		write(projectRoot.resolve(relengDir + "/category.xml"),
				PdeScaffold.categoryXml(spec, PdeScaffold.featureProjectName(spec)), written);
		write(projectRoot.resolve(relengDir + "/.project"), PdeScaffold.plainDotProject(relengDir), written);
		write(projectRoot.resolve(relengDir + "/" + RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
		write(projectRoot.resolve(relengDir + "/README.md"), renderSplitReadme(spec), written);
	}

	/**
	 * Writes the native-PDE feature project ({@code <livingBsn>.feature/}: feature.xml + build.properties +
	 * .project with the PDE feature nature) aggregating the split's three plug-ins, so the model can be
	 * exported as one deployable feature via the Export wizard. {@code livingBundle} is the living module's
	 * bundle name (the {@code <livingBsn>} model module, or the preserved original). Non-destructive
	 * {@link #write}.
	 */
	public static void writePdeFeature(Path projectRoot, EModelProjectSpec spec, String livingBundle, List<Path> written)
			throws IOException {
		String featureDir = PdeScaffold.featureProjectName(spec);
		write(projectRoot.resolve(featureDir + "/feature.xml"), PdeScaffold.featureXml(spec, livingBundle), written);
		write(projectRoot.resolve(featureDir + "/build.properties"), PdeScaffold.featureBuildProperties(), written);
		write(projectRoot.resolve(featureDir + "/.project"), PdeScaffold.featureDotProject(featureDir), written);
		write(projectRoot.resolve(featureDir + "/" + RESOURCES_PREFS_PATH), renderResourcesPrefs(), written);
	}

	/** The living module's settings: the model identity plus the legacy/migration roots freeze-and-bump routes to. */
	public static String renderSplitLivingSettings(EModelProjectSpec spec) {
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
				// This module leads the managed group. Record the role explicitly (namesAModel would infer it,
				// but being explicit keeps all three modules symmetric and future-proof).
				.set(EModelSettings.ROLE, EModelSettings.Role.LIVING.wire())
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
		// Brown-field: the corpus lives under the nsURI segment (packageId), which differs from the model name
		// (e.g. extlibrary vs EXTLibrary). Carry it through so the living module's Lineage/read resolves the legacy
		// corpus under <host>/<segment>/ rather than <host>/<modelName>/ (else it finds 0 versions). Absent for a
		// green-field model, where corpusSegment already falls back to the model name.
		String segment = spec.getNsUriSegment();
		if (segment != null && !segment.trim().isEmpty() && !segment.equals(spec.getModelName())) {
			settings.set(EModelSettings.NS_URI_SEGMENT, segment.trim());
		}
		return settings.render();
	}

	/**
	 * The Cambium {@code .settings} for a split's <b>legacy</b> or <b>migration</b> sibling: the role marker
	 * plus a back-pointer to {@code livingProjectName} (the generated {@code <id>-model}, or the preserved
	 * original's own name in a preserve-original split). This is what makes a sibling self-describing as
	 * framework-managed — {@link EModelSettings#isManaged()} is true and {@link EModelSettings#role()} is the
	 * given role — without it {@link EModelSettings#namesAModel() naming the model}, which only the living
	 * project does. {@code role} must be {@link EModelSettings.Role#LEGACY} or {@link EModelSettings.Role#MIGRATION}.
	 */
	public static String renderSplitSiblingSettings(EModelSettings.Role role, String livingProjectName) {
		return new EModelSettings()
				.set(EModelSettings.ROLE, role.wire())
				.set(EModelSettings.LIVING_PROJECT_NAME, livingProjectName)
				.render();
	}

	/**
	 * The split reactor's parent (aggregator) pom over the given {@code modules} — the full three-module set
	 * for a standard reactor, or just {@code legacy}/{@code migration} for a preserve-original split (whose
	 * living module is the untouched original outside this reactor).
	 */
	public static String renderSplitParentPom(EModelProjectSpec spec, List<String> modules) {
		StringBuilder sb = new StringBuilder();
		PomBuilder.preamble(sb);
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
	public static String renderLegacyPom(EModelProjectSpec spec) {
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
	public static String renderMigrationPom(EModelProjectSpec spec) {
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
	public static String renderRuntimePom(EModelProjectSpec spec) {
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
		PomBuilder.preamble(sb);
		PomBuilder.parent(sb, spec);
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
	public static String renderSplitReadme(EModelProjectSpec spec) {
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
	public static String renderSplitModuleReadme(EModelProjectSpec spec, String module) {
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

	/** Renders a {@code <dependency>} (scope omitted when {@code null}). Shared with {@link TychoScaffold}. */
	static void dep(StringBuilder sb, String g, String a, String v, String scope) {
		sb.append("    <dependency>\n");
		sb.append("      <groupId>").append(g).append("</groupId>\n");
		sb.append("      <artifactId>").append(a).append("</artifactId>\n");
		sb.append("      <version>").append(v).append("</version>\n");
		if (scope != null) {
			sb.append("      <scope>").append(scope).append("</scope>\n");
		}
		sb.append("    </dependency>\n");
	}

	static void write(Path file, String content, List<Path> written) throws IOException {
		if (Files.exists(file)) {
			return;
		}
		Files.createDirectories(file.getParent());
		Files.write(file, content.getBytes(StandardCharsets.UTF_8));
		written.add(file.toAbsolutePath());
	}
}
