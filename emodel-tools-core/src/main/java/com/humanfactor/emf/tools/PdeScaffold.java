package com.humanfactor.emf.tools;

/**
 * Renders the <b>native Eclipse PDE</b> flavor of the split modules — plug-in projects with <b>no {@code
 * pom.xml}</b> and no Tycho reactor, built by PDE's incremental builder in the IDE (or the Export wizard)
 * against a self-contained {@code .target}. The alternative to {@link ProjectScaffold}'s Maven output and
 * {@link TychoScaffold}'s Maven-built PDE output, for pure-Eclipse shops that do not use Maven.
 *
 * <p>The canonical PDE layout is {@code src/} (Java) + {@code model/} (Ecores/genmodels) + {@code
 * META-INF/MANIFEST.MF} + {@code build.properties} + {@code plugin.xml}, with output under {@code bin/}.
 * Dependencies resolve through the PDE target platform — so the {@code .target} must be <b>self-contained</b>:
 * the Eclipse release (platform + EMF SDK), the framework runtime feature (from its p2 site), and <b>SLF4J</b>
 * (which the framework bundles import; under Maven/Tycho it was folded via {@code pomDependencies}, but a
 * native target must list it — as an editable external prerequisite, exactly as the framework's own
 * self-hosting targets treat it).
 *
 * <p>The MANIFEST bodies are shared with {@link TychoScaffold} (a PDE bundle is a PDE bundle); only the
 * build envelope (build.properties, {@code .project}/{@code .classpath}, target) and the {@code src/}+{@code
 * model/} layout differ. JDK-only string templates.
 */
public final class PdeScaffold {

	/**
	 * The Orbit/SimRel bundle providing the SLF4J API (imported by the framework bundles). The symbolic name
	 * has historically been {@code slf4j.api}; some platforms ship it as {@code org.slf4j.api}. It is emitted
	 * as an editable unit in the generated {@code .target} (see {@link #targetPlatform}).
	 */
	static final String SLF4J_UNIT = "slf4j.api";

	private PdeScaffold() {
	}

	// ===================== MANIFEST.MF (shared bodies) + build.properties =====================

	static String modelManifest(EModelProjectSpec spec) {
		return TychoScaffold.modelManifest(spec);
	}

	static String legacyManifest(EModelProjectSpec spec) {
		return TychoScaffold.legacyManifest(spec);
	}

	/**
	 * The migration bundle's manifest, exporting {@code <basePackage>.builder} — for the <b>extract</b> flow,
	 * whose migration code is <i>copied</i> from the source project and keeps its original package.
	 */
	static String migrationManifest(EModelProjectSpec spec, String livingBundle) {
		return TychoScaffold.migrationManifest(spec, livingBundle);
	}

	/**
	 * As {@link #migrationManifest(EModelProjectSpec, String)}, but exporting {@code <builderPackageBase>.builder}
	 * — for the <b>fresh scaffold</b> flow, which generates the migration code under the migration bundle's own
	 * package (its BSN), so the export must track it.
	 */
	static String migrationManifest(EModelProjectSpec spec, String livingBundle, String builderPackageBase) {
		return TychoScaffold.migrationManifest(spec, livingBundle, builderPackageBase);
	}

	/** The dedicated runtime bundle's manifest (see {@link TychoScaffold#runtimeManifest}). */
	static String runtimeManifest(String runtimeBsn, String migrationBundle, String facadeBasePackage) {
		return TychoScaffold.runtimeManifest(runtimeBsn, migrationBundle, facadeBasePackage);
	}

	/**
	 * A native PDE {@code build.properties} for the runtime bundle: compile {@code src/} and package the bundle.
	 * Unlike {@link #buildProperties()} it lists no {@code model/} corpus — the runtime bundle carries only the
	 * generated facade + configurer, no Ecores.
	 */
	static String runtimeBuildProperties() {
		return "source.. = src/\n"
				+ "output.. = bin/\n"
				+ "bin.includes = META-INF/,\\\n"
				+ "               .\n";
	}

	/**
	 * A native PDE {@code build.properties}: compile {@code src/}, output to {@code bin/}, and ship the
	 * {@code model/} corpus (the Ecores — there is no Maven resources step, so they must be in {@code
	 * bin.includes} to make the built bundle). {@code plugin.xml} is added by {@code BuildPropertiesEngine}
	 * as {@code freeze-and-bump} wires versions.
	 */
	static String buildProperties() {
		return "source.. = src/\n"
				+ "output.. = bin/\n"
				+ "bin.includes = META-INF/,\\\n"
				+ "               .,\\\n"
				+ "               model/\n";
	}

	// ===================== PDE .project / .classpath (no m2e) =====================

	/**
	 * A native PDE {@code .project}: the JDT + PDE natures and their builders — <b>no m2e</b> (there is no
	 * pom). When {@code emodel}, also the EModel nature + builder, for the living model module that {@code
	 * freeze-and-bump} manages.
	 */
	static String dotProject(String projectName, boolean emodel) {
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
		if (emodel) {
			sb.append("\t\t<buildCommand>\n\t\t\t<name>").append(ProjectScaffold.BUILDER_ID)
					.append("</name>\n\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		}
		sb.append("\t</buildSpec>\n");
		sb.append("\t<natures>\n");
		sb.append("\t\t<nature>org.eclipse.pde.PluginNature</nature>\n");
		sb.append("\t\t<nature>org.eclipse.jdt.core.javanature</nature>\n");
		if (emodel) {
			sb.append("\t\t<nature>").append(ProjectScaffold.NATURE_ID).append("</nature>\n");
		}
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}

	/**
	 * A native PDE {@code .classpath}: the {@code src/} source folder, the JRE container, and the PDE {@code
	 * requiredPlugins} container (which resolves {@code Require-Bundle} from the target platform), output to
	 * {@code bin/}. No m2e container.
	 */
	static String dotClasspath() {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<classpath>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.jdt.launching.JRE_CONTAINER\"/>\n"
				+ "\t<classpathentry kind=\"con\" path=\"org.eclipse.pde.core.requiredPlugins\"/>\n"
				+ "\t<classpathentry kind=\"src\" path=\"src\"/>\n"
				+ "\t<classpathentry kind=\"output\" path=\"bin\"/>\n"
				+ "</classpath>\n";
	}

	// ===================== self-contained .target =====================

	/**
	 * The self-contained native-PDE {@code .target}: three p2 locations — the Eclipse release (platform +
	 * EMF SDK) <b>plus SLF4J</b> (imported by the framework bundles; not in the framework p2 site), and the
	 * framework runtime feature (from its p2 site). No Maven/Tycho fallback, so everything the plug-ins
	 * resolve against must be here. Set this as the workspace's active target platform. The SLF4J unit and
	 * the framework p2 URL are the two editable prerequisites (see the comments emitted into the file).
	 */
	static String targetPlatform(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n");
		sb.append("<?pde version=\"3.8\"?>\n");
		sb.append("<target name=\"").append(spec.getModelName()).append(" EModel split (native PDE)\">\n");
		sb.append("  <locations>\n");
		// Eclipse release: platform + EMF SDK + SLF4J (the framework bundles Import-Package org.slf4j; it is
		// aggregated by SimRel/Orbit but not published in the framework p2 site).
		sb.append("    <location includeAllPlatforms=\"false\" includeConfigurePhase=\"true\" "
				+ "includeMode=\"planner\" includeSource=\"true\" type=\"InstallableUnit\">\n");
		sb.append("      <repository location=\"").append(TychoScaffold.ECLIPSE_P2_REPO).append("\"/>\n");
		sb.append("      <unit id=\"org.eclipse.emf.sdk.feature.group\" version=\"0.0.0\"/>\n");
		sb.append("      <unit id=\"org.eclipse.pde.feature.group\" version=\"0.0.0\"/>\n");
		// SLF4J: some platforms ship the API bundle as "org.slf4j.api" instead of "slf4j.api" — adjust the id
		// (or add an Eclipse Orbit location) if this does not resolve. It is the one external prerequisite the
		// framework's own self-hosting targets also leave editable.
		sb.append("      <unit id=\"").append(SLF4J_UNIT).append("\" version=\"0.0.0\"/>\n");
		sb.append("    </location>\n");
		// The framework runtime bundles, from the framework p2 site (edit to your published site, or a local
		// file: URL of releng/com.humanfactor.emf.emodel.repository/target/repository).
		sb.append("    <location includeAllPlatforms=\"false\" includeConfigurePhase=\"true\" "
				+ "includeMode=\"planner\" includeSource=\"true\" type=\"InstallableUnit\">\n");
		sb.append("      <repository location=\"").append(spec.getFrameworkP2Repo()).append("\"/>\n");
		sb.append("      <unit id=\"").append(TychoScaffold.RUNTIME_FEATURE_IU).append("\" version=\"0.0.0\"/>\n");
		sb.append("    </location>\n");
		// A preserve-original split's living bundle is the untouched original OUTSIDE this project set: the
		// PDE resolves it from the open workspace project; add a <location type="Directory"> here only for a
		// living bundle that is not open in the workspace.
		sb.append("  </locations>\n");
		sb.append("</target>\n");
		return sb.toString();
	}

	// ===================== feature + category (Export-wizard release) =====================

	/** The feature project / feature id — {@code <livingBsn>.feature} (the dotted native-PDE convention). */
	static String featureProjectName(EModelProjectSpec spec) {
		return ProjectScaffold.livingBsn(spec) + ".feature";
	}

	/**
	 * A plain "General" project {@code .project} (no natures, no builders) — the shell for the native-PDE
	 * {@code <livingBsn>.releng} project that just holds the shared {@code .target} + {@code category.xml}.
	 */
	static String plainDotProject(String projectName) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<projectDescription>\n");
		sb.append("\t<name>").append(projectName).append("</name>\n");
		sb.append("\t<comment></comment>\n");
		sb.append("\t<projects></projects>\n");
		sb.append("\t<buildSpec>\n");
		sb.append("\t</buildSpec>\n");
		sb.append("\t<natures>\n");
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}

	/**
	 * A PDE {@code feature.xml} aggregating the split's three plug-ins ({@code livingBundle} + legacy +
	 * migration), so the whole model can be exported as one deployable feature / p2 site via the Export
	 * wizard (or a PDE headless feature build). {@code version} is {@code 1.0.0.qualifier} to match the
	 * bundles; the Export wizard stamps the qualifier.
	 */
	static String featureXml(EModelProjectSpec spec, String livingBundle) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<feature\n");
		sb.append("      id=\"").append(featureProjectName(spec)).append("\"\n");
		sb.append("      label=\"").append(spec.getModelName()).append(" EModel (living/legacy/migration)\"\n");
		sb.append("      version=\"1.0.0.qualifier\"\n");
		sb.append("      provider-name=\"Cambium (EModel)\">\n\n");
		sb.append("   <description>\n");
		sb.append("      The ").append(spec.getModelName()).append(" evolvable model as a deployable feature: the "
				+ "living tip, the frozen legacy versions, and the migration (copiers/migrators/evolution "
				+ "builder). Export it (Export &gt; Deployable features) to a p2 site, or install it into a "
				+ "target platform. Requires the EModel Runtime feature + the EMF runtime on the target.\n");
		sb.append("   </description>\n\n");
		for (String plugin : new String[] { livingBundle, ProjectScaffold.legacyArtifactId(spec),
				ProjectScaffold.migrationArtifactId(spec) }) {
			sb.append("   <plugin\n");
			sb.append("         id=\"").append(plugin).append("\"\n");
			sb.append("         download-size=\"0\"\n");
			sb.append("         install-size=\"0\"\n");
			sb.append("         version=\"0.0.0\"\n");
			sb.append("         unpack=\"false\"/>\n\n");
		}
		sb.append("</feature>\n");
		return sb.toString();
	}

	/** The feature project's {@code build.properties} (ships {@code feature.xml}). */
	static String featureBuildProperties() {
		return "bin.includes = feature.xml\n";
	}

	/** The feature project's {@code .project}: the PDE feature nature + builder. */
	static String featureDotProject(String featureId) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<projectDescription>\n");
		sb.append("\t<name>").append(featureId).append("</name>\n");
		sb.append("\t<comment></comment>\n");
		sb.append("\t<projects></projects>\n");
		sb.append("\t<buildSpec>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.pde.FeatureBuilder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		sb.append("\t</buildSpec>\n");
		sb.append("\t<natures>\n");
		sb.append("\t\t<nature>org.eclipse.pde.FeatureNature</nature>\n");
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}

	/**
	 * A p2 {@code category.xml} (site definition) that files the feature under one category — what the Export
	 * wizard's <i>Deployable features</i> reads to build a <b>categorized</b> p2 update site. Lives at the
	 * reactor root beside the {@code .target}.
	 */
	static String categoryXml(EModelProjectSpec spec, String featureId) {
		String categoryId = spec.getBasePackage();
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<site>\n");
		sb.append("   <feature id=\"").append(featureId).append("\" version=\"0.0.0\">\n");
		sb.append("      <category name=\"").append(categoryId).append("\"/>\n");
		sb.append("   </feature>\n");
		sb.append("   <category-def name=\"").append(categoryId).append("\" label=\"").append(spec.getModelName())
				.append(" EModel\">\n");
		sb.append("      <description>The ").append(spec.getModelName())
				.append(" evolvable model (living/legacy/migration).</description>\n");
		sb.append("   </category-def>\n");
		sb.append("</site>\n");
		return sb.toString();
	}
}
