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
		List<Path> written = new ArrayList<Path>();
		String pkgPath = spec.getBasePackage().replace('.', '/');

		String ecoreDir = "src/main/resources/model/" + spec.getHost() + "/" + spec.getModelName() + "/"
				+ spec.getInitialVersion();
		write(projectRoot.resolve(ecoreDir + "/" + spec.getModelFileBaseName() + ".ecore"), renderEcore(spec),
				written);
		if (spec.isGenerated()) {
			write(projectRoot.resolve(ecoreDir + "/" + spec.getModelFileBaseName() + ".genmodel"),
					renderGenmodel(spec), written);
		}

		write(projectRoot.resolve("src/main/java/" + pkgPath + "/upgrade/"
				+ AdoptionScaffold.baseCopierClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderBaseCopier(spec.getModelName(), spec.getBasePackage(), spec.nsUriVersionPrefix()),
				written);
		write(projectRoot.resolve("src/main/java/" + pkgPath + "/builder/"
				+ AdoptionScaffold.evolutionBuilderClassName(spec.getModelName()) + ".java"),
				AdoptionScaffold.renderEvolutionBuilder(spec.getModelName(), spec.getBasePackage(),
						spec.nsUriVersionPrefix(), spec.getModelFileBaseName(), spec.getInitialVersion(),
						spec.getArtifactId()),
				written);

		write(projectRoot.resolve("pom.xml"), renderPom(spec), written);
		write(projectRoot.resolve("README.md"), renderReadme(spec), written);
		write(projectRoot.resolve(EModelSettings.SETTINGS_PATH), renderSettings(spec), written);
		write(projectRoot.resolve(".project"), renderDotProject(spec), written);
		write(projectRoot.resolve(".classpath"), renderDotClasspath(), written);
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
		sb.append("    modelDirectory=\"/").append(spec.getArtifactId()).append("/src/main/java\" modelPluginID=\"")
				.append(spec.getBasePackage()).append("\"\n");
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
				.set(EModelSettings.PROJECT_NAME, spec.getArtifactId())
				.render();
	}

	static String renderDotProject(EModelProjectSpec spec) {
		StringBuilder sb = new StringBuilder();
		sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		sb.append("<projectDescription>\n");
		sb.append("\t<name>").append(spec.getArtifactId()).append("</name>\n");
		sb.append("\t<comment></comment>\n");
		sb.append("\t<projects></projects>\n");
		sb.append("\t<buildSpec>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>org.eclipse.jdt.core.javabuilder</name>\n"
				+ "\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		sb.append("\t\t<buildCommand>\n\t\t\t<name>").append(BUILDER_ID)
				.append("</name>\n\t\t\t<arguments></arguments>\n\t\t</buildCommand>\n");
		sb.append("\t</buildSpec>\n");
		sb.append("\t<natures>\n");
		sb.append("\t\t<nature>org.eclipse.jdt.core.javanature</nature>\n");
		sb.append("\t\t<nature>").append(NATURE_ID).append("</nature>\n");
		sb.append("\t</natures>\n");
		sb.append("</projectDescription>\n");
		return sb.toString();
	}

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

	static String renderReadme(EModelProjectSpec spec) {
		return "# " + spec.getModelName() + " EModel project\n\n"
				+ "A model that evolves across versions with the EModel framework. Initial version "
				+ spec.getInitialVersion() + " (`" + spec.initialNsUri() + "`).\n\n"
				+ "## Evolve\n\n"
				+ "```bash\n"
				+ "mvn emodel:freeze-and-bump -Demf.newVersion=<next>   # cut the next version + migrator\n"
				+ "mvn emodel:generate-all                              # generate the versioned types\n"
				+ "mvn emodel:status                                    # lineage health\n"
				+ "```\n\n"
				+ "Model constants live in the pom `<configuration>` and `.settings`; the goals need only what varies.\n";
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
