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
		boolean example = spec.isExample();

		String ecoreDir = "src/main/resources/model/" + spec.getHost() + "/" + spec.getModelName() + "/"
				+ spec.getInitialVersion();
		String initialEcore = example ? renderExampleEcore(spec, spec.getInitialVersion(), false) : renderEcore(spec);
		write(projectRoot.resolve(ecoreDir + "/" + spec.getModelFileBaseName() + ".ecore"), initialEcore, written);
		// The example is a dynamic model (compiles without codegen), so it never ships a genmodel.
		if (spec.isGenerated() && !example) {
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

		if (example) {
			writeExampleStep(spec, projectRoot, written);
		}
		return written;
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
		StringBuilder sb = new StringBuilder();
		sb.append("# ").append(spec.getModelName()).append(" EModel project\n\n");
		sb.append("A model that evolves across versions with the EModel framework. Initial version ")
				.append(spec.getInitialVersion()).append(" (`").append(spec.initialNsUri()).append("`).\n\n");
		if (spec.isExample()) {
			String next = nextMinorVersion(spec.getInitialVersion());
			sb.append("## Runnable example\n\n");
			sb.append("This project is pre-populated with a small worked example: a `").append(spec.getModelName())
					.append("` that contains `Item`s, plus a **second version ").append(next)
					.append("** that adds `Item.quantity` and the generated migrator for the ")
					.append(spec.getInitialVersion()).append(" -> ").append(next)
					.append(" step. It is a dynamic (`.ecore`-only) model, so it compiles with no codegen:\n\n");
			sb.append("```bash\n");
			sb.append("mvn compile          # compiles the copier + migrator (dynamic model)\n");
			sb.append("mvn emodel:status    # shows the ").append(spec.getInitialVersion()).append(" -> ").append(next)
					.append(" lineage, badged\n");
			sb.append("```\n\n");
			sb.append("The migrator is complete: its copier defaults the new `Item.quantity` to 1, so the ")
					.append(spec.getInitialVersion()).append(" -> ").append(next)
					.append(" step is clean (the Cambium Lineage view badges it OK). Add a round-trip test when you ")
					.append("want one (the builder offers a quick-fix, or run `emodel:new-migration-test`), then evolve ")
					.append("further with freeze-and-bump.\n\n");
			appendConsumingSection(sb, spec, next);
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
	 * The example README's "Consuming …" section — the last mile: how an application loads an
	 * old-version instance and gets a current-version object back, upgraded on load. Framed correctly
	 * for the framework's architecture: the consumer is a <em>separate</em> app/module that depends on
	 * this model as a packaged artifact (its {@code plugin.xml} runtime contributions on the classpath),
	 * not the project's own {@code target/classes}. Reflective reads, since the example is a dynamic model.
	 */
	static void appendConsumingSection(StringBuilder sb, EModelProjectSpec spec, String next) {
		String model = spec.getModelName();
		String base = spec.getBasePackage();
		String ext = spec.getModelFileBaseName();
		String var = model.toLowerCase();

		sb.append("## Consuming ").append(model).append(" in an application\n\n");
		sb.append("Authoring the evolution (above) is one half; the payoff is an application that **loads a file ")
				.append("written by an old version and gets a current-version object back**, upgraded on load. The ")
				.append("consumer is a *separate* application or module that depends on this model as a **library**: ")
				.append("this project ships the versions and the migrators; the app reads through them.\n\n");
		sb.append("> Consumption resolves the model from its **packaged** form on the classpath (its `plugin.xml` ")
				.append("runtime contributions), not from a project's own `target/classes`. Build and install this ")
				.append("model — `mvn install` — and depend on it from your application.\n\n");

		sb.append("### Upgrade on load\n\n");
		sb.append("EMF loads every resource through its `ResourceSet`'s `URIConverter`. The framework wraps that one ")
				.append("seam with an `UpgradingURIConverter` that detects an instance's version, runs the migrator ")
				.append("chain to the terminal version, and hands EMF the already-migrated bytes — nothing downstream ")
				.append("knows a migration happened. Generate the thin facade for that wiring (see the **Runtime ")
				.append("Integration** guide for the exact goal parameters for your model):\n\n");
		sb.append("```bash\n");
		sb.append("mvn emodel:generate-runtime    # writes ").append(base).append(".runtime.").append(model)
				.append("Upgrade\n");
		sb.append("```\n\n");
		sb.append("Then, in the consuming app (with this model artifact on its classpath):\n\n");
		sb.append("```java\n");
		sb.append("ResourceSet rs = ").append(model).append("Upgrade.upgradingResourceSet();       // fully wired\n");
		sb.append("Resource r = rs.getResource(URI.createFileURI(\"old/example.").append(ext)
				.append("\"), true);\n");
		sb.append("EObject ").append(var).append(" = r.getContents().get(0);                    // migrated to v")
				.append(next).append("\n");
		sb.append("```\n\n");
		sb.append("This is a **dynamic** model (no generated classes), so read it reflectively — the migrator ")
				.append("defaulted the new `Item.quantity` to 1:\n\n");
		sb.append("```java\n");
		sb.append("EStructuralFeature items = ").append(var).append(".eClass().getEStructuralFeature(\"items\");\n");
		sb.append("EObject item = (EObject) ((java.util.List<?>) ").append(var).append(".eGet(items)).get(0);\n");
		sb.append("Object quantity = item.eGet(item.eClass().getEStructuralFeature(\"quantity\"));  // 1\n");
		sb.append("```\n\n");
		sb.append("(Run `emodel:generate-all` to codegen typed classes if you would rather call ")
				.append("`item.getQuantity()`.)\n\n");

		sb.append("### Bulk-upgrading files on disk\n\n");
		sb.append("Beyond load-time upgrade, rewrite a whole directory of old instances to the terminal version ")
				.append("through the same converter — a migration job, not a load:\n\n");
		sb.append("```bash\n");
		sb.append("mvn emodel:batch-upgrade \\\n");
		sb.append("    -Demf.configurer=").append(base).append(".runtime.").append(model)
				.append("BatchUpgradeConfigurer \\\n");
		sb.append("    -Demf.inputDir=data/old -Demf.outputDir=data/upgraded -Demf.ext=").append(ext)
				.append(" --strict\n");
		sb.append("```\n\n");
		sb.append("Failures are isolated per file: one bad instance is reported, the rest still upgrade.\n\n");
		sb.append("The full recipe — the raw `URIConverter` seam by hand, validation policies, and the scan-free ")
				.append("`.evolution` read mode — is in the framework's **Runtime Integration** guides (Java SE and ")
				.append("Eclipse/OSGi).\n\n");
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
