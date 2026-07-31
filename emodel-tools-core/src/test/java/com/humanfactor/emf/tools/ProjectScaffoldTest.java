package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine;

class ProjectScaffoldTest {

	private EModelProjectSpec spec() {
		return new EModelProjectSpec().setGroupId("com.acme").setArtifactId("widgets")
				.setBasePackage("com.acme.widgets").setModelName("Widget").setInitialVersion("1.0.0")
				.setNsUriBase("http://acme.com").setHost("acme.com").setModelFileBaseName("widget");
	}

	private String read(Path root, String rel) throws Exception {
		return new String(Files.readAllBytes(root.resolve(rel)), StandardCharsets.UTF_8);
	}

	@Test
	void writesACompilableEModelManagedProject(@TempDir Path root) throws Exception {
		List<Path> written = ProjectScaffold.generate(spec(), root);
		assertFalse(written.isEmpty(), "files written");

		// Initial version in the corpus layout, nsURI = <base>/<Model>/<version>.
		String ecore = read(root, "src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore");
		assertTrue(ecore.contains("nsURI=\"http://acme.com/Widget/1.0.0\""), "versioned nsURI");
		assertTrue(ecore.contains("name=\"widget\""), "lowercase root package name");

		// The authoring artifacts (shared with adopt), with the prefix-derived builder.
		assertTrue(Files.exists(root.resolve("src/main/java/com/acme/widgets/upgrade/BaseWidgetVersionCopier.java")));
		assertTrue(Files.exists(root.resolve("src/main/java/com/acme/widgets/builder/WidgetEvolutionOverlay.java")),
				"the builder references the overlay, so it is generated alongside");
		String builder = read(root, "src/main/java/com/acme/widgets/builder/WidgetEvolutionBuilder.java");
		assertTrue(builder.contains("private static final String PACKAGE_ID = \"Widget\";"), "packageId = nsURI segment");
		assertTrue(builder.contains("NS_URI_VERSION_PREFIX = \"http://acme.com/Widget\""), "version prefix");

		// pom carries the model constants as <configuration>.
		String pom = read(root, "pom.xml");
		assertTrue(pom.contains("<modelName>Widget</modelName>"), "pom model constant");
		assertTrue(pom.contains("<artifactId>emodel-maven-plugin</artifactId>"), "the toolchain plugin");

		// IDE files make it EModel-managed.
		String dotProject = read(root, ".project");
		assertTrue(dotProject.contains("<name>widgets</name>"), "single-module project named after its artifactId");
		assertTrue(dotProject.contains("<nature>" + ProjectScaffold.NATURE_ID + "</nature>"), "the EModel nature");
		assertTrue(dotProject.contains("<name>" + ProjectScaffold.BUILDER_ID + "</name>"), "the EModel builder");
		// The m2e nature + builder are pre-baked, so the project imports as a configured Maven project.
		assertTrue(dotProject.contains("<nature>org.eclipse.m2e.core.maven2Nature</nature>"), "the m2e nature");
		assertTrue(dotProject.contains("<nature>org.eclipse.jdt.core.javanature</nature>"), "the JDT nature");
		assertTrue(dotProject.contains("<name>org.eclipse.m2e.core.maven2Builder</name>"), "the m2e builder");
		// An explicit UTF-8 encoding, so Eclipse does not warn "project has no explicit encoding set".
		assertTrue(read(root, ".settings/org.eclipse.core.resources.prefs").contains("encoding/<project>=UTF-8"),
				"the project pins its default encoding to UTF-8");
		String prefs = read(root, EModelSettings.SETTINGS_PATH);
		assertTrue(prefs.contains("modelName=Widget"), "settings written");
	}

	@Test
	void dynamicByDefaultAndGeneratedOnRequest(@TempDir Path root) throws Exception {
		ProjectScaffold.generate(spec(), root);
		assertFalse(Files.exists(root.resolve("src/main/resources/model/acme.com/Widget/1.0.0/widget.genmodel")),
				"dynamic: no genmodel by default");

		Path gen = root.resolve("gen");
		ProjectScaffold.generate(spec().setGenerated(true), gen);
		String genmodel = read(gen, "src/main/resources/model/acme.com/Widget/1.0.0/widget.genmodel");
		assertTrue(genmodel.contains("basePackage=\"com.acme.widgets\""), "genmodel base package");
		assertTrue(genmodel.contains("prefix=\"Widget\""), "genmodel prefix = model name");
	}

	@Test
	void populatesARunnableExample(@TempDir Path root) throws Exception {
		List<Path> written = ProjectScaffold.generate(spec().setExample(true), root);
		Path model = root.resolve("model");

		// A multi-module reactor: a parent aggregating a model bundle + a consumer. The parent aggregator
		// takes the plain project name (the artifactId the user gave); the modules are suffixed.
		String parent = read(root, "pom.xml");
		assertTrue(parent.contains("<packaging>pom</packaging>"), "parent is an aggregator");
		assertTrue(parent.contains("<artifactId>widgets</artifactId>"), "parent artifactId is the plain project name");
		assertTrue(parent.contains("<module>model</module>") && parent.contains("<module>consumer</module>"),
				"parent aggregates model + consumer");

		// The whole reactor imports as plain projects: the aggregator has its own .project (a pom module —
		// m2e nature only, no Java/EModel nature), named after the project.
		String parentDotProject = read(root, ".project");
		assertTrue(parentDotProject.contains("<name>widgets</name>"), "aggregator .project named after the project");
		assertTrue(parentDotProject.contains("<nature>org.eclipse.m2e.core.maven2Nature</nature>"), "aggregator m2e nature");
		assertFalse(parentDotProject.contains("org.eclipse.jdt.core.javanature"), "aggregator has no Java nature (pom)");
		assertFalse(parentDotProject.contains(ProjectScaffold.NATURE_ID), "aggregator is not EModel-managed");

		// v1 is a concrete model: a Widget that contains Items (under the model module).
		String v1 = read(model, "src/main/resources/model/acme.com/Widget/1.0.0/widget.ecore");
		assertTrue(v1.contains("name=\"Item\""), "example v1 has an Item class");
		assertTrue(v1.contains("name=\"items\""), "example v1 has a containment reference");
		assertFalse(v1.contains("quantity"), "v1 has no quantity yet");

		// v2 (next minor) adds the additive delta.
		String v2 = read(model, "src/main/resources/model/acme.com/Widget/1.1.0/widget.ecore");
		assertTrue(v2.contains("nsURI=\"http://acme.com/Widget/1.1.0\""), "v2 versioned nsURI");
		assertTrue(v2.contains("name=\"quantity\""), "v2 adds Item.quantity");

		// The model is an OSGi bundle (BSN = the model module's artifactId) with dynamic_package runtime
		// contributions, so a consumer can discover and upgrade it at runtime. The module is suffixed
		// -model so the parent aggregator can own the plain project name, and its parent-ref points there.
		String modelPom = read(model, "pom.xml");
		assertTrue(modelPom.contains("<packaging>bundle</packaging>"), "model is an OSGi bundle");
		assertTrue(modelPom.contains("<artifactId>widgets-model</artifactId>"), "model module artifactId is suffixed");
		assertTrue(modelPom.contains("<artifactId>widgets</artifactId>"), "model module's parent-ref is the project name");
		assertTrue(modelPom.contains("<Bundle-SymbolicName>widgets-model</Bundle-SymbolicName>"),
				"BSN = the model module's artifactId");
		String pluginXml = read(model, "src/main/resources/plugin.xml");
		assertTrue(pluginXml.contains("dynamic_package") && pluginXml.contains("http://acme.com/Widget/1.0.0"),
				"plugin.xml declares the dynamic packages");
		// The step migrator is declared too, so the scan populates IMigrator.Registry — what lets a
		// consumer discover the whole evolution (versions + migrators) from the registries alone.
		assertTrue(pluginXml.contains("com.humanfactor.emf.emodel.emodel_migrator")
				&& pluginXml.contains("migrator=\"com.acme.widgets.migrator.WidgetMigratorV1_0_0\"")
				&& pluginXml.contains("source-package-uri=\"http://acme.com/Widget/1.0.0\""),
				"plugin.xml declares the step migrator");

		// The model module lives in the model/ folder, so its Eclipse project is named after the folder,
		// not its artifactId.
		String modelDotProject = read(model, ".project");
		assertTrue(modelDotProject.contains("<name>model</name>"), "model module .project named after its folder");
		assertTrue(modelDotProject.contains("<nature>org.eclipse.m2e.core.maven2Nature</nature>")
				&& modelDotProject.contains("<name>org.eclipse.m2e.core.maven2Builder</name>"),
				"model module .project is m2e-provisioned");

		// The step copier + migrator were generated under the conventional packages (in the model module).
		assertTrue(written.stream().anyMatch(p -> p.toString().replace('\\', '/')
				.contains("/model/src/main/java/com/acme/widgets/upgrade/WidgetUpgradeNameMatchingCopier")),
				"step copier generated");
		assertTrue(written.stream().anyMatch(p -> p.toString().replace('\\', '/')
				.contains("/model/src/main/java/com/acme/widgets/migrator/")), "step migrator generated");

		// The copier is completed (not a stub): it defaults the added quantity by walking the copied root.
		String copier = read(model, "src/main/java/com/acme/widgets/upgrade/WidgetUpgradeNameMatchingCopierV1_0_0.java");
		assertTrue(copier.contains("quantity") && copier.contains("eSet"), "copier defaults the added field");
		assertTrue(copier.contains("eAllContents"), "copier walks the copied root's contents");
		assertFalse(copier.contains("TODO"), "copier is not a stub");

		// The model module ships the generated <Model>Upgrade runtime facade (generate-runtime output).
		String facade = read(model, "src/main/java/com/acme/widgets/runtime/WidgetUpgrade.java");
		assertTrue(facade.contains("EModelUpgrades.install(resourceSet, evolution, policy)"),
				"the facade delegates its wiring to the framework helper");
		assertTrue(facade.contains("public static void installGlobally()"), "the facade exposes the global install");

		// The consumer module's parent-ref is the project name and it depends on the suffixed model module.
		String consumerPom = read(root, "consumer/pom.xml");
		assertTrue(consumerPom.contains("<artifactId>widgets-consumer</artifactId>"), "consumer artifactId is suffixed");
		assertTrue(consumerPom.contains("<artifactId>widgets</artifactId>"), "consumer's parent-ref is the project name");
		assertTrue(consumerPom.contains("<artifactId>widgets-model</artifactId>"), "consumer depends on the model module");

		// The consumer also carries plain-project IDE files (a Java module: m2e + JDT natures, no EModel),
		// so the whole reactor imports without a Maven import step.
		String consumerDotProject = read(root, "consumer/.project");
		assertTrue(consumerDotProject.contains("<name>consumer</name>"), "consumer .project named after its folder");
		assertTrue(consumerDotProject.contains("<nature>org.eclipse.m2e.core.maven2Nature</nature>")
				&& consumerDotProject.contains("<nature>org.eclipse.jdt.core.javanature</nature>"),
				"consumer has the m2e + JDT natures");
		assertFalse(consumerDotProject.contains(ProjectScaffold.NATURE_ID), "consumer is not EModel-managed");
		String consumerDotClasspath = read(root, "consumer/.classpath");
		assertTrue(consumerDotClasspath.contains("path=\"src/test/java\""), "consumer .classpath has its test sources");
		assertTrue(consumerDotClasspath.contains("MAVEN2_CLASSPATH_CONTAINER"), "consumer .classpath has the Maven container");

		// The consumer module demonstrates all five consumption styles and asserts the defaulted quantity.
		String consumerTest = read(root, "consumer/src/test/java/com/acme/widgets/ConsumeWidgetTest.java");
		assertTrue(consumerTest.contains("new UpgradingResourceSet(evolution)")
				&& consumerTest.contains("resourceSet.init()"),
				"style 1: the framework's all-in-one UpgradingResourceSet");
		assertTrue(consumerTest.contains("EModelUpgrades.install(new ResourceSetImpl(), new WidgetEvolutionBuilder())"),
				"style 2: the one-line framework helper");
		assertTrue(consumerTest.contains("WidgetUpgrade.upgradingResourceSet()"), "style 3: the generated facade");
		assertTrue(consumerTest.contains("WidgetUpgrade.installGlobally()"), "style 4: the global install");
		assertTrue(consumerTest.contains("EModelUpgrades.registerScannedEvolutions()")
				&& consumerTest.contains("EModelEvolution.Registry.INSTANCE.getEModelEvolution(V1)")
				&& consumerTest.contains("UpgradingResourceSet.fromRegistry(V1)"),
				"style 5: pure registry discovery — the resource set resolves its evolution from the registry");
		assertTrue(consumerTest.contains("getResource(URI.createFileURI(oldFile.toString()), true)"),
				"each style reads through getResource(oldUri, true)");
		assertTrue(consumerTest.contains("quantity"), "consumer asserts the defaulted quantity");

		// The check engine agrees the model step is clean: no coverage gap and no stub finding.
		EModelSettings settings = EModelSettings.parse(read(model, EModelSettings.SETTINGS_PATH));
		List<ProjectCheckEngine.Finding> findings = ProjectCheckEngine.check(model, settings);
		assertTrue(findings.stream().noneMatch(f -> f.getCategory().equals(ProjectCheckEngine.CAT_COVERAGE)),
				"no unaddressed-coverage finding");
		assertTrue(findings.stream().noneMatch(f -> f.getCategory().equals(ProjectCheckEngine.CAT_STUB)),
				"no stub finding");

		// Dynamic even though it's an example: no genmodel.
		assertFalse(Files.exists(model.resolve("src/main/resources/model/acme.com/Widget/1.0.0/widget.genmodel")),
				"example is a dynamic model");
		assertTrue(read(root, "README.md").contains("worked, runnable example"), "README documents the example");
	}

	@Test
	void exampleForcesDynamicEvenIfGeneratedRequested(@TempDir Path root) throws Exception {
		ProjectScaffold.generate(spec().setExample(true).setGenerated(true), root);
		assertFalse(Files.exists(root.resolve("model/src/main/resources/model/acme.com/Widget/1.0.0/widget.genmodel")),
				"example ignores generated (stays dynamic)");
	}

	@Test
	void splitScaffoldsAThreeModuleLivingLegacyMigrationReactor(@TempDir Path root) throws Exception {
		ProjectScaffold.generate(spec().setSplit(true).setGenerated(true), root);

		// Parent aggregates the three modules and takes the plain project name.
		String parent = read(root, "pom.xml");
		assertTrue(parent.contains("<packaging>pom</packaging>"), "parent is an aggregator");
		assertTrue(parent.contains("<module>model</module>") && parent.contains("<module>legacy</module>")
				&& parent.contains("<module>migration</module>"), "parent aggregates model + legacy + migration");
		assertTrue(read(root, ".project").contains("<name>widgets</name>"), "aggregator .project named after the project");

		// Living module: a version-free live-model tip at the corpus root (its nsURI carries the version), so
		// the two-root freeze-and-bump's main path can bump it in place. EModel-managed (freeze-and-bump here).
		Path model = root.resolve("model");
		assertTrue(Files.exists(model.resolve("src/main/resources/model/widget.ecore")), "version-free living tip ecore");
		assertFalse(Files.exists(model.resolve("src/main/resources/model/acme.com")),
				"the tip is not placed in a version directory (that would break freeze-and-bump)");
		String genmodel = read(model, "src/main/resources/model/widget.genmodel");
		assertTrue(genmodel.contains("modelDirectory=\"/widgets-model/src/main/java\""),
				"living genmodel targets the living module's source root");
		assertTrue(read(model, "pom.xml").contains("<artifactId>widgets-model</artifactId>"), "living module artifactId");
		assertTrue(read(model, ".project").contains("<nature>" + ProjectScaffold.NATURE_ID + "</nature>"),
				"the living module is the EModel-managed one");
		// The living module carries the split routing settings.
		EModelSettings settings = EModelSettings.parse(read(model, EModelSettings.SETTINGS_PATH));
		assertTrue("widgets-legacy".equals(settings.get(EModelSettings.LEGACY_PROJECT_NAME))
				&& "widgets-migration".equals(settings.get(EModelSettings.MIGRATION_PROJECT_NAME)),
				"the living settings name the legacy + migration projects");

		// Migration module: holds the base copier + evolution builder (NOT the living module); builder names
		// both the living and legacy projects; pom depends on both siblings.
		Path migration = root.resolve("migration");
		assertTrue(Files.exists(migration.resolve("src/main/java/com/acme/widgets/upgrade/BaseWidgetVersionCopier.java")),
				"base copier lives in the migration module");
		assertFalse(Files.exists(model.resolve("src/main/java/com/acme/widgets/upgrade/BaseWidgetVersionCopier.java")),
				"the base copier is NOT in the living module");
		assertTrue(Files.exists(migration.resolve("src/main/java/com/acme/widgets/builder/WidgetEvolutionOverlay.java")),
				"the evolution overlay lives beside the builder in the migration module");
		String builder = read(migration, "src/main/java/com/acme/widgets/builder/WidgetEvolutionBuilder.java");
		assertTrue(builder.contains("projectNames.add(\"widgets-model\")")
				&& builder.contains("projectNames.add(\"widgets-legacy\")"),
				"the evolution builder lists both the living and legacy project names");
		String migrationPom = read(migration, "pom.xml");
		assertTrue(migrationPom.contains("<artifactId>widgets-model</artifactId>")
				&& migrationPom.contains("<artifactId>widgets-legacy</artifactId>"),
				"migration depends on both the living and legacy modules");

		// Legacy module: a bundle with the codegen toolchain, empty of versions until freeze-and-bump.
		Path legacy = root.resolve("legacy");
		String legacyPom = read(legacy, "pom.xml");
		assertTrue(legacyPom.contains("<packaging>bundle</packaging>")
				&& legacyPom.contains("<Bundle-SymbolicName>widgets-legacy</Bundle-SymbolicName>"),
				"legacy is an OSGi bundle for the frozen versions");
		assertTrue(legacyPom.contains("<artifactId>emodel-maven-plugin</artifactId>"),
				"legacy carries the codegen toolchain (emodel:generate-all on frozen genmodels)");
		assertFalse(Files.exists(legacy.resolve("src/main/resources/model/acme.com")),
				"a fresh split has no frozen versions yet");
		assertTrue(read(root, "README.md").contains("living/legacy split"), "README documents the split");
	}

	@Test
	void tychoSplitScaffoldsEclipsePluginModulesWithManifestsAndATargetPlatform(@TempDir Path root) throws Exception {
		ProjectScaffold.generate(spec().setSplit(true).setGenerated(true)
				.setPackaging(EModelProjectSpec.PackagingStyle.TYCHO), root);

		// The reactor parent is a Tycho reactor (not a plain pom aggregator) with a generated .target.
		String parent = read(root, "pom.xml");
		assertTrue(parent.contains("tycho-maven-plugin") && parent.contains("target-platform-configuration"),
				"the split reactor parent is a Tycho reactor");
		assertTrue(parent.contains("<module>model</module>") && parent.contains("<module>legacy</module>")
				&& parent.contains("<module>migration</module>"), "still aggregates the three modules");
		assertTrue(Files.exists(root.resolve("widgets.target")), "a .target platform is generated at the reactor root");

		// Hardened resolution: the framework bundles come from the framework p2 site (in the .target), not
		// via pomDependencies. The parent only keeps SLF4J as a Maven dependency and declares the p2 repo.
		assertFalse(parent.contains("<artifactId>emodel</artifactId>"),
				"the framework is no longer a Maven dependency (resolved from p2)");
		assertTrue(parent.contains("slf4j-api") && parent.contains("<pomDependencies>consider</pomDependencies>"),
				"only SLF4J stays a Maven dependency folded via pomDependencies");
		assertTrue(parent.contains("<id>emodel-framework</id>") && parent.contains("${emodel.p2.repo}"),
				"the parent declares the framework p2 repository");
		String target = read(root, "widgets.target");
		assertTrue(target.contains("com.humanfactor.emf.emodel.runtime.feature.feature.group"),
				"the .target pulls the framework runtime feature from p2");
		assertTrue(target.contains(EModelProjectSpec.FRAMEWORK_P2_REPO_PLACEHOLDER),
				"the .target carries the framework p2 site placeholder (edited by the developer)");

		// Locks in the fixes a real Tycho build surfaced (verified to build green against a local p2 site):
		// (1) the reactor-root .target is referenced per-module via ${maven.multiModuleProjectDirectory} —
		// a bare filename makes each child look in its own directory;
		assertTrue(parent.contains("<file>${maven.multiModuleProjectDirectory}/widgets.target</file>"),
				"the target file is referenced relative to the reactor root, not each module");
		// (2) Tycho requires includeSource identical across all .target locations (both false here);
		assertFalse(target.contains("includeSource=\"true\""),
				"all .target locations share includeSource=false (Tycho rejects a mismatch)");
		// (3) every module has the source folders build.properties/.classpath declare (a dynamic model has
		// no Java, an empty legacy has no content — but the folders must still exist for Tycho/JDT);
		for (String module : new String[] { "model", "legacy", "migration" }) {
			assertTrue(Files.isDirectory(root.resolve(module + "/src/main/java"))
					&& Files.isDirectory(root.resolve(module + "/src/main/resources")),
					module + " has both source folders");
		}
		// (4) build.properties does not double-package the resources (bin.includes = META-INF/, . only).
		assertFalse(read(root, "model/build.properties").contains("src/main/resources"),
				"build.properties does not list src/main/resources (the resources step already outputs it)");

		// Every generated module is an eclipse-plugin with a static manifest + build.properties + PDE natures.
		for (String module : new String[] { "model", "legacy", "migration" }) {
			assertTrue(read(root, module + "/pom.xml").contains("<packaging>eclipse-plugin</packaging>"),
					module + " is an eclipse-plugin (Tycho) module");
			assertTrue(Files.exists(root.resolve(module + "/META-INF/MANIFEST.MF")), module + " has a static MANIFEST.MF");
			assertTrue(Files.exists(root.resolve(module + "/build.properties")), module + " has build.properties");
			assertTrue(read(root, module + "/.project").contains("org.eclipse.pde.PluginNature"),
					module + " .project carries the PDE nature");
		}
		// The living module is still EModel-managed (freeze-and-bump runs there) even under Tycho.
		assertTrue(read(root, "model/.project").contains("<nature>" + ProjectScaffold.NATURE_ID + "</nature>"),
				"the living Tycho module keeps the EModel nature");
		// The migration bundle requires both the living and legacy bundles for the cross-version copier.
		String migrationManifest = read(root, "migration/META-INF/MANIFEST.MF");
		assertTrue(migrationManifest.contains("widgets-model") && migrationManifest.contains("widgets-legacy"),
				"migration Require-Bundle names the living + legacy bundles");
	}

	@Test
	void pdeSplitScaffoldsPomLessNativePdePluginsInTheCanonicalLayout(@TempDir Path root) throws Exception {
		// Native PDE naming convention: the living project's Bundle-SymbolicName (here the model project's own
		// name) is the base — each generated project's dir = its BSN = livingBsn + a suffix, packages track it.
		ProjectScaffold.generate(spec().setSplit(true).setGenerated(true).setLivingProjectName("com.acme.widgets")
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE), root);

		String living = "com.acme.widgets";       // the living BSN (dir + bundle)
		String legacy = "com.acme.widgets.legacy";
		String migration = "com.acme.widgets.migration";

		// Native PDE is pom-less end to end: no reactor pom, no module poms, no parent .project. Each project's
		// dir is its BSN and sits at the workspace root (no model/legacy/migration parent folders).
		assertFalse(Files.exists(root.resolve("pom.xml")), "no reactor pom for a native PDE split");
		assertFalse(Files.exists(root.resolve(".project")), "no parent .project (the plug-ins are standalone)");
		for (String module : new String[] { living, legacy, migration }) {
			assertFalse(Files.exists(root.resolve(module + "/pom.xml")), module + " has no pom (native PDE)");
			assertTrue(Files.exists(root.resolve(module + "/META-INF/MANIFEST.MF")), module + " has a MANIFEST.MF");
			// The .project name matches the directory (= the BSN).
			assertTrue(read(root, module + "/.project").contains("<name>" + module + "</name>"),
					module + " .project name is its BSN");
			// PDE .project (PDE nature, NO m2e); PDE .classpath (requiredPlugins, NO m2e container).
			String project = read(root, module + "/.project");
			assertTrue(project.contains("org.eclipse.pde.PluginNature"), module + " has the PDE nature");
			assertFalse(project.contains("m2e"), module + " has no m2e nature");
			String classpath = read(root, module + "/.classpath");
			assertTrue(classpath.contains("org.eclipse.pde.core.requiredPlugins"), module + " uses requiredPlugins");
			assertFalse(classpath.contains("m2e"), module + " has no m2e classpath container");
			// Native PDE build.properties: compile src/, ship model/ (no Maven resources step).
			String buildProps = read(root, module + "/build.properties");
			assertTrue(buildProps.contains("source.. = src/") && buildProps.contains("model/"),
					module + " build.properties compiles src/ and ships model/");
			// The manifest's Bundle-SymbolicName is the dotted BSN.
			assertTrue(read(root, module + "/META-INF/MANIFEST.MF").contains("Bundle-SymbolicName: " + module),
					module + " manifest BSN matches the dir");
		}

		// Canonical PDE layout: model/ + src/ (not src/main/resources/model + src/main/java). The migration
		// scaffold code lives under the migration bundle's OWN package (= its BSN), not the model basePackage.
		assertTrue(Files.exists(root.resolve(living + "/model/widget.ecore")), "tip ecore under <living>/model/");
		assertTrue(Files.exists(root.resolve(living + "/model/widget.genmodel")), "genmodel under <living>/model/");
		assertTrue(Files.exists(
				root.resolve(migration + "/src/com/acme/widgets/migration/builder/WidgetEvolutionBuilder.java")),
				"builder under the migration bundle's own package (<migrationBsn>.builder)");
		assertTrue(read(root, living + "/model/widget.genmodel").contains("modelDirectory=\"/" + living + "/src\""),
				"genmodel codegen targets the PDE src/ folder of the <living> BSN dir");
		// The living module is EModel-managed; its settings use the PDE layout dirs + BSN sibling dirs.
		assertTrue(read(root, living + "/.project").contains("<nature>" + ProjectScaffold.NATURE_ID + "</nature>"),
				"the living module keeps the EModel nature");
		EModelSettings settings = EModelSettings.parse(read(root, living + "/" + EModelSettings.SETTINGS_PATH));
		assertTrue("model".equals(settings.get(EModelSettings.MODEL_DIRECTORY))
				&& "src".equals(settings.get(EModelSettings.OUTPUT_DIRECTORY)),
				"the living settings use the PDE layout (model/, src/)");
		assertTrue(("../" + migration + "/src").equals(settings.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY))
				&& ("../" + legacy + "/model").equals(settings.get(EModelSettings.LEGACY_MODEL_DIRECTORY)),
				"freeze-and-bump routes to the BSN-named PDE-layout sibling dirs");
		assertEquals(migration, settings.get(EModelSettings.MIGRATION_BASE_PACKAGE),
				"the migration package (= its BSN) is recorded so freeze-and-bump lands copiers there");

		// The shared self-contained .target + category.xml live in a dedicated <livingBsn>.releng project, not
		// at the workspace root; the root is clean (no README/prefs there either).
		assertFalse(Files.exists(root.resolve("README.md")), "no README at the workspace root");
		assertFalse(Files.exists(root.resolve(ProjectScaffold.RESOURCES_PREFS_PATH)), "no prefs at the workspace root");
		String releng = "com.acme.widgets.releng";
		assertTrue(read(root, releng + "/.project").contains("<name>" + releng + "</name>"),
				"a dedicated releng project holds the shared files");
		String target = read(root, releng + "/" + living + ".target");
		assertTrue(target.contains("org.eclipse.emf.sdk.feature.group") && target.contains("slf4j.api")
				&& target.contains("com.humanfactor.emf.emodel.runtime.feature.feature.group"),
				"the native PDE target is self-contained (EMF SDK + SLF4J + framework feature)");

		// The migration bundle requires both the living and legacy bundles for the cross-version copier.
		String migrationManifest = read(root, migration + "/META-INF/MANIFEST.MF");
		assertTrue(migrationManifest.contains(living) && migrationManifest.contains(legacy),
				"migration Require-Bundle names the living + legacy bundles");
		assertTrue(migrationManifest.contains("Export-Package: " + migration + ".builder"),
				"migration exports <migrationBsn>.builder (its own package)");

		// A deployable <livingBsn>.feature (+ category in the releng project) over the three plug-ins.
		String featureDir = living + ".feature";
		assertTrue(read(root, featureDir + "/.project").contains("org.eclipse.pde.FeatureNature"),
				"the feature project has the PDE feature nature");
		String feature = read(root, featureDir + "/feature.xml");
		assertTrue(feature.contains("id=\"" + living + "\"") && feature.contains("id=\"" + legacy + "\"")
				&& feature.contains("id=\"" + migration + "\""), "the feature aggregates the three plug-ins");
		String category = read(root, releng + "/category.xml");
		assertTrue(category.contains("<feature id=\"" + featureDir + "\"") && category.contains("category-def"),
				"category.xml files the feature under a category for the Export wizard");
	}

	@Test
	void isNonDestructive(@TempDir Path root) throws Exception {
		Path pom = root.resolve("pom.xml");
		Files.createDirectories(root);
		Files.write(pom, "keep me".getBytes(StandardCharsets.UTF_8));
		List<Path> written = ProjectScaffold.generate(spec(), root);
		assertFalse(written.contains(pom.toAbsolutePath()), "existing pom not overwritten");
		assertTrue(read(root, "pom.xml").equals("keep me"), "existing content preserved");
	}
}
