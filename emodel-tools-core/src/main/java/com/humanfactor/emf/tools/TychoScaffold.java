package com.humanfactor.emf.tools;

import java.util.List;

/**
 * Renders the <b>Tycho / PDE</b> flavor of the split modules — the alternative to {@link ProjectScaffold}'s
 * plain Java-SE Maven output, for developers who want the generated legacy/migration projects to open as
 * Eclipse plug-in projects with tighter PDE integration.
 *
 * <p>Where the Maven flavor is <em>pom-first</em> (the pom declares dependencies and {@code
 * maven-bundle-plugin}/bnd derives the manifest), Tycho is <em>manifest-first</em>: a static {@code
 * META-INF/MANIFEST.MF} is the dependency source of truth, resolved against a <b>target platform</b> (a p2
 * site) rather than Maven Central. So each Tycho module carries a real {@code MANIFEST.MF} + {@code
 * build.properties}, its pom is {@code eclipse-plugin} packaging, and the reactor parent runs the {@code
 * tycho-maven-plugin} against a generated {@code .target}. The framework's own OSGi bundles are folded into
 * that target platform via {@code pomDependencies=consider} (the same pattern {@code releng/} uses), so the
 * generated reactor builds without first publishing a framework p2 site; EMF and the platform come from an
 * Eclipse release p2 repository.
 *
 * <p>JDK-only string templates (no OSGi/PDE dependency), mirroring {@link ProjectScaffold}. The manifests
 * are authored here and can be kept in step later with {@link ManifestEngine}.
 */
public final class TychoScaffold {

	/** The Tycho version the generated reactor builds with (kept in step with {@code releng/}). */
	static final String TYCHO_VERSION = "4.0.8";

	/** The Eclipse release p2 repository the target platform draws the platform + EMF SDK from. */
	static final String ECLIPSE_P2_REPO = "https://download.eclipse.org/releases/2024-06/";

	/** The p2 feature-group IU that pulls the whole framework runtime (the {@code releng/} runtime feature). */
	static final String RUNTIME_FEATURE_IU = "com.humanfactor.emf.emodel.runtime.feature.feature.group";

	/** The framework bundles the generated copier / evolution builder import (as {@code Require-Bundle}). */
	static final List<String> FRAMEWORK_BUNDLES = java.util.Arrays.asList(
			"com.humanfactor.emf.emodel",
			"com.humanfactor.emf.emodel.evolutionbuilder",
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	/** The EMF bundles the frozen Ecores / generated code need. */
	static final List<String> EMF_BUNDLES = java.util.Arrays.asList(
			"org.eclipse.emf.ecore",
			"org.eclipse.emf.ecore.xmi");

	private TychoScaffold() {
	}

	// ===================== reactor parent + target platform =====================

	/**
	 * The Tycho reactor parent pom: {@code tycho-maven-plugin} (extensions) + a {@code
	 * target-platform-configuration} that folds the framework's Maven-built OSGi bundles into the target
	 * platform ({@code pomDependencies=consider}) alongside the Eclipse release p2 site. {@code modules} are
	 * the child module directories (e.g. {@code legacy}, {@code migration}); {@code targetFileName} is the
	 * generated {@code .target} at the reactor root.
	 */
	static String reactorParentPom(EModelProjectSpec spec, List<String> modules, String targetFileName) {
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
		sb.append("  <name>").append(spec.getModelName())
				.append(" EModel (living/legacy split, Tycho reactor)</name>\n\n");
		sb.append("  <properties>\n");
		sb.append("    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>\n");
		sb.append("    <tycho.version>").append(TYCHO_VERSION).append("</tycho.version>\n");
		sb.append("    <emodelVersion>").append(spec.getEmodelVersion()).append("</emodelVersion>\n");
		sb.append("    <eclipse.p2.repo>").append(ECLIPSE_P2_REPO).append("</eclipse.p2.repo>\n");
		sb.append("    <!-- The framework runtime p2 site (edit to your published site, or a local\n");
		sb.append("         file: URL of releng/com.humanfactor.emf.emodel.repository/target/repository). -->\n");
		sb.append("    <emodel.p2.repo>").append(spec.getFrameworkP2Repo()).append("</emodel.p2.repo>\n");
		sb.append("  </properties>\n\n");
		sb.append("  <modules>\n");
		for (String module : modules) {
			sb.append("    <module>").append(module).append("</module>\n");
		}
		sb.append("  </modules>\n\n");
		// The framework runtime bundles now resolve from the framework p2 site (declared in the .target),
		// not via pomDependencies. Only SLF4J stays a Maven dependency — it is deliberately not published in
		// the framework p2 site (a maintained external bundle; see the releng README), so pomDependencies=
		// consider folds just it into the target platform.
		sb.append("  <dependencies>\n");
		dep(sb, "org.slf4j", "slf4j-api", "2.0.16");
		sb.append("  </dependencies>\n\n");
		sb.append("  <build>\n    <plugins>\n");
		sb.append("      <plugin>\n");
		sb.append("        <groupId>org.eclipse.tycho</groupId>\n");
		sb.append("        <artifactId>tycho-maven-plugin</artifactId>\n");
		sb.append("        <version>${tycho.version}</version>\n");
		sb.append("        <extensions>true</extensions>\n");
		sb.append("      </plugin>\n");
		sb.append("      <plugin>\n");
		sb.append("        <groupId>org.eclipse.tycho</groupId>\n");
		sb.append("        <artifactId>target-platform-configuration</artifactId>\n");
		sb.append("        <version>${tycho.version}</version>\n");
		sb.append("        <configuration>\n");
		sb.append("          <pomDependencies>consider</pomDependencies>\n");
		sb.append("          <executionEnvironment>JavaSE-17</executionEnvironment>\n");
		// The .target sits at the reactor root, but <file> is resolved relative to EACH module's basedir,
		// so reference it through ${maven.multiModuleProjectDirectory} (the reactor root) — a bare filename
		// would make every child look for the target in its own directory.
		sb.append("          <target>\n            <file>${maven.multiModuleProjectDirectory}/").append(targetFileName)
				.append("</file>\n          </target>\n");
		sb.append("          <environments>\n");
		sb.append("            <environment><os>linux</os><ws>gtk</ws><arch>x86_64</arch></environment>\n");
		sb.append("            <environment><os>win32</os><ws>win32</ws><arch>x86_64</arch></environment>\n");
		sb.append("            <environment><os>macosx</os><ws>cocoa</ws><arch>x86_64</arch></environment>\n");
		sb.append("            <environment><os>macosx</os><ws>cocoa</ws><arch>aarch64</arch></environment>\n");
		sb.append("          </environments>\n");
		sb.append("        </configuration>\n");
		sb.append("      </plugin>\n");
		sb.append("    </plugins>\n  </build>\n\n");
		sb.append("  <repositories>\n");
		sb.append("    <repository>\n");
		sb.append("      <id>eclipse-release</id>\n");
		sb.append("      <layout>p2</layout>\n");
		sb.append("      <url>${eclipse.p2.repo}</url>\n");
		sb.append("    </repository>\n");
		sb.append("    <repository>\n");
		sb.append("      <id>emodel-framework</id>\n");
		sb.append("      <layout>p2</layout>\n");
		sb.append("      <url>${emodel.p2.repo}</url>\n");
		sb.append("    </repository>\n");
		sb.append("  </repositories>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	/**
	 * The generated {@code .target} platform definition, with two p2 locations: the Eclipse release site for
	 * the platform + EMF SDK, and the <b>framework runtime p2 site</b> (the {@code releng/} runtime feature)
	 * for the framework bundles — so they resolve as proper installable units, not via {@code
	 * pomDependencies}. The framework site defaults to a placeholder the developer edits to their published
	 * site (or a local {@code file:} URL of the releng repository output). SLF4J is not published there, so
	 * it stays an external Maven prerequisite (folded via {@code pomDependencies=consider}). A resolvable
	 * {@code .target} also lets PDE's target editor resolve the framework directly in the IDE.
	 */
	static String targetPlatform(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n");
		sb.append("<?pde version=\"3.8\"?>\n");
		sb.append("<target name=\"").append(spec.getModelName()).append(" EModel split\">\n");
		sb.append("  <locations>\n");
		// Tycho requires includeSource to be identical across every InstallableUnit location in a target, so
		// both locations use includeSource="false" (source bundles are not needed to build the split).
		sb.append("    <location includeAllPlatforms=\"false\" includeConfigurePhase=\"true\" "
				+ "includeMode=\"planner\" includeSource=\"false\" type=\"InstallableUnit\">\n");
		sb.append("      <repository location=\"").append(ECLIPSE_P2_REPO).append("\"/>\n");
		// The EMF runtime + the OSGi runtime the generated code and the platform need.
		sb.append("      <unit id=\"org.eclipse.emf.ecore\" version=\"0.0.0\"/>\n");
		sb.append("      <unit id=\"org.eclipse.emf.ecore.xmi\" version=\"0.0.0\"/>\n");
		sb.append("      <unit id=\"org.eclipse.emf.common\" version=\"0.0.0\"/>\n");
		sb.append("      <unit id=\"org.eclipse.osgi\" version=\"0.0.0\"/>\n");
		sb.append("    </location>\n");
		// The framework runtime bundles, from the framework p2 site (edit the location to your published
		// site, or a local file: URL of releng/com.humanfactor.emf.emodel.repository/target/repository). The
		// runtime feature group pulls the whole framework (emodel + evolutionbuilder(.projectmap) +
		// util.projectmap(.standalone)); SLF4J is not published here (a Maven prerequisite, see the pom).
		sb.append("    <location includeAllPlatforms=\"false\" includeConfigurePhase=\"true\" "
				+ "includeMode=\"planner\" includeSource=\"false\" type=\"InstallableUnit\">\n");
		sb.append("      <repository location=\"").append(spec.getFrameworkP2Repo()).append("\"/>\n");
		sb.append("      <unit id=\"").append(RUNTIME_FEATURE_IU).append("\" version=\"0.0.0\"/>\n");
		sb.append("    </location>\n");
		// Emit (as an XML comment in the .target) guidance for the preserve-original case, whose living
		// bundle is the untouched original outside the reactor: the PDE resolves it from the open workspace
		// project, but a headless Tycho build must add it to the target here. (Inert for a standard split,
		// whose living module builds in-reactor.) No "--" in the text: XML comments forbid it.
		sb.append("    <!-- Preserve-original split: the living bundle is the untouched original OUTSIDE this\n");
		sb.append("         reactor. The PDE resolves it from the open workspace project; a headless build must\n");
		sb.append("         add it to the target here, e.g. a directory of bundles:\n");
		sb.append("           <location path=\"/path/to/living/bundle/dir\" type=\"Directory\"/>\n");
		sb.append("         A standard split builds its living module in-reactor and needs nothing added. -->\n");
		sb.append("  </locations>\n");
		sb.append("</target>\n");
		return sb.toString();
	}

	// ===================== per-module poms =====================

	/** The living (model) module's Tycho pom: {@code eclipse-plugin} packaging + the emodel plugin. */
	static String modelPom(EModelProjectSpec spec) {
		return childPom(spec, ProjectScaffold.modelArtifactId(spec),
				spec.getModelName() + " model (living tip, PDE)");
	}

	/** The legacy module's Tycho pom: {@code eclipse-plugin} packaging + the emodel plugin (generate-all). */
	static String legacyPom(EModelProjectSpec spec) {
		return childPom(spec, ProjectScaffold.legacyArtifactId(spec),
				spec.getModelName() + " legacy versions (frozen Ecores + generated code, PDE)");
	}

	/** The migration module's Tycho pom: {@code eclipse-plugin} packaging + the emodel plugin. */
	static String migrationPom(EModelProjectSpec spec) {
		return childPom(spec, ProjectScaffold.migrationArtifactId(spec),
				spec.getModelName() + " migration (copiers, migrators, evolution builder, PDE)");
	}

	/**
	 * The runtime-adapter module's Tycho pom: {@code eclipse-plugin} packaging, no emodel plugin (the runtime
	 * bundle carries only the generated facade + configurer, no model to run goals against). Tycho compiles it
	 * against the target platform + the reactor's migration bundle it requires.
	 */
	static String runtimePom(EModelProjectSpec spec) {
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
		sb.append("  <artifactId>").append(ProjectScaffold.runtimeArtifactId(spec)).append("</artifactId>\n");
		sb.append("  <packaging>eclipse-plugin</packaging>\n\n");
		sb.append("  <name>").append(spec.getModelName())
				.append(" runtime adapter (batch-upgrade facade + configurer, PDE)</name>\n");
		sb.append("</project>\n");
		return sb.toString();
	}

	private static String childPom(EModelProjectSpec spec, String artifactId, String name) {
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
		sb.append("  <artifactId>").append(artifactId).append("</artifactId>\n");
		sb.append("  <packaging>eclipse-plugin</packaging>\n\n");
		sb.append("  <name>").append(name).append("</name>\n\n");
		// The emodel plugin still drives generate-all / status / freeze-and-bump — it runs on a Tycho module
		// just as on a jar module (invoked directly; not bound to a phase here).
		sb.append("  <build>\n    <plugins>\n");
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

	// ===================== MANIFEST.MF + build.properties =====================

	/**
	 * A static {@code META-INF/MANIFEST.MF} for a Tycho bundle: {@code Bundle-SymbolicName = bsn}, a {@code
	 * .qualifier} version (Tycho maps the {@code 1.0.0-SNAPSHOT} pom version to it), Java 17, and {@code
	 * requireBundle} as the dependency source of truth. {@code exportPackages} may be empty — generated
	 * packages are added (via the PDE manifest editor or {@link ManifestEngine}) as the module fills.
	 */
	static String manifest(String bsn, List<String> requireBundle, List<String> exportPackages) {
		StringBuilder sb = new StringBuilder();
		sb.append("Manifest-Version: 1.0\n");
		sb.append("Bundle-ManifestVersion: 2\n");
		sb.append("Bundle-Name: ").append(bsn).append('\n');
		sb.append("Bundle-SymbolicName: ").append(bsn).append(";singleton:=true\n");
		sb.append("Bundle-Version: 1.0.0.qualifier\n");
		sb.append("Bundle-RequiredExecutionEnvironment: JavaSE-17\n");
		sb.append("Automatic-Module-Name: ").append(bsn.replace('-', '.')).append('\n');
		if (requireBundle != null && !requireBundle.isEmpty()) {
			sb.append("Require-Bundle: ");
			for (int i = 0; i < requireBundle.size(); i++) {
				sb.append(i == 0 ? "" : " ").append(requireBundle.get(i));
				sb.append(i < requireBundle.size() - 1 ? ",\n" : "\n");
			}
		}
		if (exportPackages != null && !exportPackages.isEmpty()) {
			sb.append("Export-Package: ");
			for (int i = 0; i < exportPackages.size(); i++) {
				sb.append(i == 0 ? "" : " ").append(exportPackages.get(i));
				sb.append(i < exportPackages.size() - 1 ? ",\n" : "\n");
			}
		}
		return sb.toString();
	}

	/**
	 * The living (model) bundle's manifest: requires the framework + EMF, and exports the living generated
	 * package (so the migration bundle's cross-version copier can reach the tip types) when the model is
	 * generated — a dynamic (.ecore-only) tip has no generated package to export.
	 */
	static String modelManifest(EModelProjectSpec spec) {
		List<String> require = new java.util.ArrayList<String>(FRAMEWORK_BUNDLES);
		require.addAll(EMF_BUNDLES);
		List<String> export = spec.isGenerated()
				? java.util.Collections.singletonList(spec.getBasePackage() + "." + spec.getModelName().toLowerCase())
				: java.util.Collections.<String>emptyList();
		return manifest(ProjectScaffold.modelArtifactId(spec), require, export);
	}

	/** The legacy bundle's manifest: needs the core framework + EMF (it ships frozen Ecores + generated code). */
	static String legacyManifest(EModelProjectSpec spec) {
		List<String> require = new java.util.ArrayList<String>();
		require.add("com.humanfactor.emf.emodel");
		require.addAll(EMF_BUNDLES);
		return manifest(ProjectScaffold.legacyArtifactId(spec), require, java.util.Collections.<String>emptyList());
	}

	/**
	 * The migration bundle's manifest: requires the framework bundles, EMF, and — so the terminal type-safe
	 * copier's cross-version edge resolves — the living and legacy bundles. Exports the {@code .builder}
	 * package so a consumer can reach the generated {@code <Model>EvolutionBuilder}. The exported package sits
	 * under the model's shared {@code basePackage} (Maven/Tycho splits).
	 */
	static String migrationManifest(EModelProjectSpec spec, String livingBundle) {
		return migrationManifest(spec, livingBundle, spec.getBasePackage());
	}

	/**
	 * As {@link #migrationManifest(EModelProjectSpec, String)}, but exporting the {@code .builder} package
	 * under {@code builderPackageBase} — the migration bundle's own name for a native-PDE split (where each
	 * project's package tracks its Bundle-SymbolicName), else the shared {@code basePackage}.
	 */
	static String migrationManifest(EModelProjectSpec spec, String livingBundle, String builderPackageBase) {
		List<String> require = new java.util.ArrayList<String>(FRAMEWORK_BUNDLES);
		require.addAll(EMF_BUNDLES);
		require.add(livingBundle);
		require.add(ProjectScaffold.legacyArtifactId(spec));
		return manifest(ProjectScaffold.migrationArtifactId(spec), require,
				java.util.Collections.singletonList(builderPackageBase + ".builder"));
	}

	/**
	 * A dedicated <b>runtime</b> bundle's manifest: the consumer-facing {@code <Model>Upgrade} facade +
	 * {@code <Model>BatchUpgradeConfigurer}. It requires the framework, EMF, and the {@code migrationBundle}
	 * (from which it imports the generated evolution builder — the migration bundle exports its {@code
	 * .builder} package), and exports its own {@code facadeBasePackage.runtime} package for consumers.
	 */
	static String runtimeManifest(String runtimeBsn, String migrationBundle, String facadeBasePackage) {
		List<String> require = new java.util.ArrayList<String>(FRAMEWORK_BUNDLES);
		require.addAll(EMF_BUNDLES);
		require.add(migrationBundle);
		return manifest(runtimeBsn, require, java.util.Collections.singletonList(facadeBasePackage + ".runtime"));
	}

	/**
	 * A Tycho {@code build.properties}: compile {@code src/main/java} and package the bundle. The {@code
	 * src/main/resources} corpus (Ecores) is copied to the output ({@code target/classes}) by the resources
	 * build step, so it ships through {@code bin.includes = .} at its runtime path (e.g. {@code
	 * model/foo.ecore}) — listing {@code src/main/resources/} as well would package a second, stray copy at
	 * that raw path. Matches the Maven-layout source folders the split modules use.
	 */
	static String buildProperties() {
		return "source.. = src/main/java/\n"
				+ "output.. = target/classes/\n"
				+ "bin.includes = META-INF/,\\\n"
				+ "               .\n";
	}

	// ===================== PDE .project / .classpath =====================

	/**
	 * A PDE-flavored {@code .project}: the m2e + JDT + PDE natures and their builders, so the module opens as
	 * an Eclipse plug-in project (manifest/schema builder) that is also Maven-aware. When {@code emodel}, it
	 * also carries the EModel nature + builder — for the living model module, which {@code freeze-and-bump}
	 * manages (legacy/migration modules are not EModel-managed).
	 */
	static String dotProjectPde(String projectName, boolean emodel) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<projectDescription>\n");
		sb.append("\t<name>").append(projectName).append("</name>\n");
		sb.append("\t<comment></comment>\n");
		sb.append("\t<projects></projects>\n");
		sb.append("\t<buildSpec>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.jdt.core.javabuilder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.pde.ManifestBuilder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.pde.SchemaBuilder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.m2e.core.maven2Builder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		if (emodel) {
			sb.append("\t\t<buildCommand>\n\t\t\t<name>").append(ProjectScaffold.BUILDER_ID)
					.append("</name>\n\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		}
		sb.append("\t</buildSpec>\n");
		sb.append("\t<natures>\n");
		sb.append("\t\t<nature>org.eclipse.pde.PluginNature</nature>\n");
		sb.append("\t\t<nature>org.eclipse.jdt.core.javanature</nature>\n");
		sb.append("\t\t<nature>org.eclipse.m2e.core.maven2Nature</nature>\n");
		if (emodel) {
			sb.append("\t\t<nature>").append(ProjectScaffold.NATURE_ID).append("</nature>\n");
		}
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}

	/**
	 * A PDE-flavored {@code .classpath}: the {@code src/main/java} + {@code src/main/resources} source
	 * folders, the JRE container, and the PDE {@code requiredPlugins} container (which resolves
	 * {@code Require-Bundle} from the target platform) — no m2e Maven container, since Tycho resolves
	 * dependencies through the target platform, not the Maven classpath.
	 */
	static String dotClasspathPde() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<classpath>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src/main/java\"/>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src/main/resources\"/>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.jdt.launching.JRE_CONTAINER\"/>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.pde.core.requiredPlugins\"/>\n"
				+ "\t<classpathentry kind=\"output\" path=\"target/classes\"/>\n"
				+ "</classpath>\n";
	}

	private static void dep(StringBuilder sb, String g, String a, String v) {
		sb.append("    <dependency>\n");
		sb.append("      <groupId>").append(g).append("</groupId>\n");
		sb.append("      <artifactId>").append(a).append("</artifactId>\n");
		sb.append("      <version>").append(v).append("</version>\n");
		sb.append("    </dependency>\n");
	}
}
