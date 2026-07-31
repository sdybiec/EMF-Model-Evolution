package com.humanfactor.emf.tools;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.humanfactor.emf.tools.engine.ProjectCheckEngine.Finding;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine.Severity;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.render.ProjectReconcile;
import com.humanfactor.emf.tools.engine.ProjectCheckEngine;

class ProjectCheckEngineTest {

	private void ecore(Path dir, String nsUri) throws Exception {
		Files.createDirectories(dir);
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
				+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
				+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\" nsURI=\"" + nsUri
				+ "\" nsPrefix=\"widget\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\"/>\n"
				+ "</ecore:EPackage>\n";
		Files.write(dir.resolve("widget.ecore"), xml.getBytes(StandardCharsets.UTF_8));
	}

	private EModelSettings settings() {
		return new EModelSettings()
				.set(EModelSettings.MODEL_NAME, "Widget")
				.set(EModelSettings.BASE_PACKAGE, "com.acme.widgets")
				.set(EModelSettings.HOST, "acme.com")
				.set(EModelSettings.NS_URI_BASE, "http://acme.com")
				.set(EModelSettings.MODEL_FILE_BASE_NAME, "widget")
				.set(EModelSettings.MODEL_DIRECTORY, "model")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src");
	}

	private boolean has(List<Finding> fs, String category, Severity sev) {
		for (Finding f : fs) {
			if (f.getCategory().equals(category) && f.getSeverity() == sev) {
				return true;
			}
		}
		return false;
	}

	/** Writes a bare {@code .java} under {@code src/<pkg>/<Class>.java} (the OUTPUT_DIRECTORY the test uses). */
	private void javaFile(Path root, String pkg, String className) throws Exception {
		Path file = root.resolve("src").resolve(pkg.replace('.', '/')).resolve(className + ".java");
		Files.createDirectories(file.getParent());
		Files.write(file, ("package " + pkg + ";\n").getBytes(StandardCharsets.UTF_8));
	}

	/** Writes {@code model/widget.genmodel} with (or without) a {@code resource} type that generates a Resource. */
	private void genmodel(Path root, boolean generatesResource) throws Exception {
		String gp = generatesResource
				? "  <genPackages prefix=\"Widget\" resource=\"XMI\" basePackage=\"com.acme.widgets\"/>\n"
				: "  <genPackages prefix=\"Widget\" basePackage=\"com.acme.widgets\"/>\n";
		Files.createDirectories(root.resolve("model"));
		Files.write(root.resolve("model/widget.genmodel"),
				("<genmodel:GenModel xmlns:genmodel=\"http://www.eclipse.org/emf/2002/GenModel\">\n" + gp
						+ "</genmodel:GenModel>\n").getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void flagsWhenTheOverlaySetsASaveOptionAGeneratedResourceOwns(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		genmodel(root, true); // the genmodel generates WidgetResourceImpl, which owns the save options

		// An overlay that owns the save encoding (generatesResourceClasses=false seed) overrides it at migration.
		com.humanfactor.emf.tools.scaffold.AdoptionScaffold.generateEvolutionOverlay(
				"Widget", "com.acme.widgets", root.resolve("src"), true, false);
		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_RESOURCE_OPTIONS,
				Severity.INFO), "overlay sets a save option a generated Resource owns -> advisory");

		// Regenerate the overlay to DEFER save options to the generated Resource -> the advisory clears.
		com.humanfactor.emf.tools.scaffold.AdoptionScaffold.generateEvolutionOverlay(
				"Widget", "com.acme.widgets", root.resolve("src"), true, true);
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_RESOURCE_OPTIONS,
				Severity.INFO), "overlay defers save options to the generated Resource -> no finding");
	}

	@Test
	void doesNotFlagResourceOptionsWhenTheGenmodelGeneratesNoResource(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		genmodel(root, false); // resource=None -> no generated Resource, so the overlay owns options legitimately

		com.humanfactor.emf.tools.scaffold.AdoptionScaffold.generateEvolutionOverlay(
				"Widget", "com.acme.widgets", root.resolve("src"), true, false);
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_RESOURCE_OPTIONS,
				Severity.INFO), "no generated Resource -> the overlay is the sole save-option surface, not flagged");
	}

	@Test
	void flagsAMissingRuntimeAdapterWhenTheEvolutionBuilderExists(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		javaFile(root, "com.acme.widgets.builder", "WidgetEvolutionBuilder"); // set up for evolution

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_RUNTIME_ADAPTER, Severity.INFO),
				"builder present but no runtime facade -> a runtime-adapter INFO");

		// Generating the facade clears it — the builder re-runs the check each build, so it self-clears.
		javaFile(root, "com.acme.widgets.runtime", "WidgetUpgrade");
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_RUNTIME_ADAPTER,
				Severity.INFO), "facade present -> no finding (self-clearing, not action-scoped)");
	}

	@Test
	void doesNotFlagARuntimeAdapterWhenTheProjectIsNotSetUpForEvolution(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		// No evolution builder -> the project is not yet set up for evolution -> not flagged.
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_RUNTIME_ADAPTER,
				Severity.INFO), "no evolution builder -> no runtime-adapter finding");
	}

	@Test
	void flagsMissingMigratorForAStepWithNoCopier(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");

		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertTrue(has(findings, ProjectCheckEngine.CAT_MISSING_MIGRATOR, Severity.WARNING),
				"no migrator/copier for the 1.0.0 -> 2.0.0 step");
		// The finding points at the target Ecore (project-relative).
		assertTrue(findings.stream().anyMatch(f -> f.getPath() != null && f.getPath().endsWith("2.0.0/widget.ecore")),
				"marker anchored on the target ecore");
	}

	@Test
	void flagsAnNsUriThatDoesNotMatchItsVersion(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/9.9.9"); // nsURI != dir version

		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertTrue(has(findings, ProjectCheckEngine.CAT_LINEAGE, Severity.ERROR), "integrity error for the mismatch");
	}

	@Test
	void infoForAVersionFreeStrategyABaseline(@TempDir Path root) throws Exception {
		// Only one (version-free) baseline present, adopted with strategy keep.
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/widget"); // version-free
		EModelSettings s = settings().set(EModelSettings.NS_URI_STRATEGY, "keep")
				.set(EModelSettings.BASELINE_VERSION, "1.0.0");
		// Discovery finds one version dir -> < 2 -> the brown-field hint.
		List<Finding> findings = ProjectCheckEngine.check(root, s);
		assertTrue(has(findings, ProjectCheckEngine.CAT_BASELINE, Severity.INFO), "the re-version hint");
	}

	@Test
	void severityOverrideIgnoreDropsFindings(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");

		EModelSettings s = settings().set("severity." + ProjectCheckEngine.CAT_MISSING_MIGRATOR, "ignore");
		List<Finding> findings = ProjectCheckEngine.check(root, s);
		assertFalse(has(findings, ProjectCheckEngine.CAT_MISSING_MIGRATOR, Severity.WARNING),
				"ignored category is dropped");
	}

	/** Writes a plugin.xml at the project root that registers a migrator and (optionally) a terminal uri. */
	private void pluginXml(Path root, String terminalUri) throws Exception {
		StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n");
		if (terminalUri != null) {
			sb.append("   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n")
					.append("      <resource location=\"widget.evolution\" uri=\"").append(terminalUri).append("\"/>\n")
					.append("   </extension>\n");
		}
		sb.append("   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n")
				.append("      <migrator id=\"m\" migrator=\"c\" source-package-uri=\"http://acme.com/Widget/1.0.0\" "
						+ "target-package-uri=\"http://acme.com/Widget/2.0.0\"/>\n")
				.append("   </extension>\n</plugin>\n");
		Files.write(root.resolve("plugin.xml"), sb.toString().getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void flagsAStaleTerminalUriInPluginXml(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		pluginXml(root, "http://acme.com/Widget/1.0.0"); // terminal uri lags the 2.0.0 lineage tip

		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertTrue(has(findings, ProjectCheckEngine.CAT_TERMINAL_URI, Severity.WARNING), "stale terminal uri flagged");
		assertTrue(findings.stream().anyMatch(f -> f.getCategory().equals(ProjectCheckEngine.CAT_TERMINAL_URI)
				&& f.getMessage().contains("2.0.0")), "message names the lineage terminal");
	}

	@Test
	void flagsAMissingTerminalUriWhenAReadModeProjectRegistersMigrators(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		pluginXml(root, null); // registers migrators but declares no evolution terminal uri
		Files.write(root.resolve("widget.evolution"), "x".getBytes(StandardCharsets.UTF_8)); // ships a read-mode snapshot

		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertTrue(has(findings, ProjectCheckEngine.CAT_TERMINAL_URI, Severity.WARNING), "missing terminal uri flagged");
	}

	@Test
	void doesNotFlagAMissingTerminalUriForAScanAssembledProject(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		pluginXml(root, null); // registers migrators for the scan; ships no .evolution (assembled at runtime)

		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertFalse(has(findings, ProjectCheckEngine.CAT_TERMINAL_URI, Severity.WARNING),
				"a scan-assembled project (no .evolution) is not asked to declare a terminal — the dynamic example");
	}

	@Test
	void tailorsTheTerminalUriHintToTheProjectType(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		pluginXml(root, "http://acme.com/Widget/1.0.0"); // stale terminal -> flagged

		// A PDE plug-in (no pom.xml): the hint points at the Eclipse wizard, not a Maven goal.
		Finding pde = ProjectCheckEngine.check(root, settings()).stream()
				.filter(f -> f.getCategory().equals(ProjectCheckEngine.CAT_TERMINAL_URI)).findFirst().orElseThrow();
		assertFalse(pde.getMessage().contains("emodel:"), "no Maven goal in a PDE project's hint");
		assertTrue(pde.getMessage().contains("wizard"), "the Eclipse wizard is suggested instead");

		// A Maven project (pom.xml present): the Maven goal is offered.
		Files.write(root.resolve("pom.xml"), "<project/>".getBytes(StandardCharsets.UTF_8));
		Finding mvn = ProjectCheckEngine.check(root, settings()).stream()
				.filter(f -> f.getCategory().equals(ProjectCheckEngine.CAT_TERMINAL_URI)).findFirst().orElseThrow();
		assertTrue(mvn.getMessage().contains("emodel:"), "the Maven goal is offered for a Maven project");
	}

	@Test
	void doesNotFlagAnUpToDateTerminalUri(@TempDir Path root) throws Exception {
		Path base = root.resolve("model/acme.com/Widget");
		ecore(base.resolve("1.0.0"), "http://acme.com/Widget/1.0.0");
		ecore(base.resolve("2.0.0"), "http://acme.com/Widget/2.0.0");
		pluginXml(root, "http://acme.com/Widget/2.0.0"); // terminal uri already at the tip

		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertFalse(has(findings, ProjectCheckEngine.CAT_TERMINAL_URI, Severity.WARNING),
				"a current terminal uri is not flagged");
	}

	@Test
	void emptyForANonEModelProject(@TempDir Path root) throws Exception {
		assertTrue(ProjectCheckEngine.check(root, new EModelSettings()).isEmpty(), "no modelName/basePackage -> no checks");
	}

	/**
	 * A canonical, generated-tip plugin.xml at the native-PDE layout's location (the bundle root) — {@code
	 * settings()} sets {@code OUTPUT_DIRECTORY=src}, which marks the project native PDE, so its {@code plugin.xml}
	 * lives beside the manifest at the bundle root.
	 */
	private void generatedTipPluginXml(Path root) throws Exception {
		Path file = root.resolve("plugin.xml");
		Files.createDirectories(root);
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"http://acme.com/Widget/2.0.0\" class=\"com.acme.widgets.widget.WidgetPackage\""
				+ " genModel=\"model/widget.genmodel\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"widget.evolution\" uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";
		Files.write(file, xml.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void flagsArtifactDriftAndSelfClearsAfterReconcile(@TempDir Path root) throws Exception {
		generatedTipPluginXml(root);
		// A minimal, developer-owned manifest missing the framework Require-Bundle / the generated tip Export.
		Path manifest = root.resolve("META-INF/MANIFEST.MF");
		Files.createDirectories(manifest.getParent());
		Files.write(manifest, ("Manifest-Version: 1.0\nBundle-ManifestVersion: 2\nBundle-SymbolicName: widget\n"
				+ "Bundle-Version: 2.0.0.qualifier\n").getBytes(StandardCharsets.UTF_8));

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_ARTIFACT_DRIFT, Severity.WARNING),
				"the manifest is missing its managed content -> an artifact-drift WARNING");

		// Applying the reconcile (what the quick-fix does) brings it to canonical form; the check self-clears.
		ProjectReconcile.forProjectBundle(root, settings()).apply();
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_ARTIFACT_DRIFT, Severity.WARNING),
				"a reconciled project no longer drifts");
	}

	@Test
	void doesNotFlagDriftForAProjectWithNoReconstructableModel(@TempDir Path root) throws Exception {
		// No plugin.xml at all — the drift check has nothing to reconstruct and must stay silent (not fail).
		List<Finding> findings = ProjectCheckEngine.check(root, settings());
		assertFalse(has(findings, ProjectCheckEngine.CAT_ARTIFACT_DRIFT, Severity.WARNING));
	}

	@Test
	void flagsAGeneratedTipWhoseModelCodeIsNotOnDiskAndSelfClears(@TempDir Path root) throws Exception {
		generatedTipPluginXml(root); // generated_package class="com.acme.widgets.widget.WidgetPackage"

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_GENERATED_CODE, Severity.WARNING),
				"a generated tip with no generated .java on disk -> a generated-code WARNING");

		// Generating the model code (the class the generated_package registers) clears it — self-clears each build.
		Path java = root.resolve("src/com/acme/widgets/widget/WidgetPackage.java");
		Files.createDirectories(java.getParent());
		Files.write(java, "package com.acme.widgets.widget;\npublic class WidgetPackage {}\n".getBytes(StandardCharsets.UTF_8));
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_GENERATED_CODE, Severity.WARNING),
				"once the generated class resolves, the invariant holds");
	}

	/** A single-project plugin.xml declaring a frozen dynamic 1.0.0 + a generated tip 2.0.0 (native-PDE location). */
	private void frozenPlusGeneratedTipPluginXml(Path root) throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension id=\"Widget-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "      <resource location=\"model/acme.com/Widget/1.0.0/widget.ecore\" uri=\"http://acme.com/Widget/1.0.0\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"http://acme.com/Widget/2.0.0\" class=\"com.acme.widgets.widget.WidgetPackage\""
				+ " genModel=\"model/widget.genmodel\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"widget.evolution\" uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";
		Files.write(root.resolve("plugin.xml"), xml.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void flagsACorpusEcoreWhoseNsUriDriftedFromItsVersion(@TempDir Path root) throws Exception {
		frozenPlusGeneratedTipPluginXml(root);
		// The 1.0.0 snapshot exists, but its ecore declares the wrong nsURI (hand-edited / mis-frozen).
		ecore(root.resolve("model/acme.com/Widget/1.0.0"), "http://acme.com/Widget/9.9.9");

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_CORPUS, Severity.WARNING),
				"an ecore whose nsURI drifted from its filed version -> a corpus-integrity WARNING");
	}

	@Test
	void aConsistentCorpusPassesTheIntegrityCheck(@TempDir Path root) throws Exception {
		frozenPlusGeneratedTipPluginXml(root);
		// The 1.0.0 snapshot exists and declares the nsURI its version implies.
		ecore(root.resolve("model/acme.com/Widget/1.0.0"), "http://acme.com/Widget/1.0.0");

		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_CORPUS, Severity.WARNING),
				"a corpus whose ecore nsURIs match their versions is clean");
	}

	@Test
	void flagsARegisteredFrozenVersionWithNoCorpusOnDisk(@TempDir Path root) throws Exception {
		// plugin.xml registers a dynamic 1.0.0 but its frozen corpus ecore was never written (dangling package).
		frozenPlusGeneratedTipPluginXml(root);

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_CORPUS, Severity.WARNING),
				"a registered frozen version with no corpus ecore -> a corpus-integrity WARNING");
	}

	/** A split legacy sibling's plugin.xml: a frozen version shipped as a generated_package (its Java lives here). */
	private void legacySiblingPluginXml(Path root, String frozenVersion) throws Exception {
		String uri = "http://acme.com/Widget/" + frozenVersion;
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"org.eclipse.emf.ecore.generated_package\">\n"
				+ "      <package uri=\"" + uri + "\" class=\"com.acme.widgets.widget" + frozenVersion.replace(".", "")
				+ ".WidgetPackage\" genModel=\"model/widget.genmodel\"/>\n"
				+ "   </extension>\n</plugin>\n";
		Files.write(root.resolve("plugin.xml"), xml.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void checkSiblingBundleFlagsALegacySiblingsMissingFrozenGeneratedClass(@TempDir Path root) throws Exception {
		// The legacy sibling registers a frozen generated version, but its .java was never generated there.
		legacySiblingPluginXml(root, "1.0.0");

		List<Finding> findings = ProjectCheckEngine.checkSiblingBundle(root, settings());
		assertTrue(has(findings, ProjectCheckEngine.CAT_GENERATED_CODE, Severity.WARNING),
				"a frozen generated version with no .java on the legacy sibling -> a generated-code WARNING");

		// Generating that frozen class clears it — the sibling check re-runs each build.
		Path java = root.resolve("src/com/acme/widgets/widget100/WidgetPackage.java");
		Files.createDirectories(java.getParent());
		Files.write(java, "package com.acme.widgets.widget100;\npublic class WidgetPackage {}\n".getBytes(StandardCharsets.UTF_8));
		assertFalse(has(ProjectCheckEngine.checkSiblingBundle(root, settings()), ProjectCheckEngine.CAT_GENERATED_CODE,
				Severity.WARNING), "once the frozen class resolves, the invariant holds");
	}

	@Test
	void checkSiblingBundleIsSilentForAMigrationSibling(@TempDir Path root) throws Exception {
		// A migration sibling ships migrators only — no generated_package to reconstruct, so nothing to check.
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_migrator\">\n"
				+ "      <migrator id=\"m\" migrator=\"c\" source-package-uri=\"http://acme.com/Widget/1.0.0\" "
				+ "target-package-uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";
		Files.write(root.resolve("plugin.xml"), xml.getBytes(StandardCharsets.UTF_8));

		assertTrue(ProjectCheckEngine.checkSiblingBundle(root, settings()).isEmpty(),
				"a migration sibling has no generated packages to check");
	}

	@Test
	void flagsGeneratedCodeWhoseNsUriIsStaleAfterABump(@TempDir Path root) throws Exception {
		// Reproduces the freeze-and-bump collision: the tip is registered at 2.0.0, but its generated
		// EXTLibraryPackage was not regenerated after the bump, so its eNS_URI is still the pre-bump 2.0.0... —
		// here the plugin.xml tip is 2.0.0 while the .java still declares 1.0.0. Left stale, it registers under
		// 1.0.0 and collides with the frozen package at 1.0.0 (a ClassCastException at the runtime scan).
		generatedTipPluginXml(root); // registers the generated tip at http://acme.com/Widget/2.0.0
		Path java = root.resolve("src/com/acme/widgets/widget/WidgetPackage.java");
		Files.createDirectories(java.getParent());
		Files.write(java, ("package com.acme.widgets.widget;\npublic interface WidgetPackage {\n"
				+ "\tString eNS_URI = \"http://acme.com/Widget/1.0.0\";\n}\n").getBytes(StandardCharsets.UTF_8));

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_GENERATED_CODE, Severity.WARNING),
				"stale generated eNS_URI (1.0.0) vs the registered tip (2.0.0) -> a generated-code WARNING");

		// Regenerating the model code (eNS_URI now matches the 2.0.0 registration) clears it.
		Files.write(java, ("package com.acme.widgets.widget;\npublic interface WidgetPackage {\n"
				+ "\tString eNS_URI = \"http://acme.com/Widget/2.0.0\";\n}\n").getBytes(StandardCharsets.UTF_8));
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_GENERATED_CODE, Severity.WARNING),
				"once the generated eNS_URI matches its registered version, the invariant holds");
	}

	@Test
	void doesNotFlagGeneratedCodeForADynamicTip(@TempDir Path root) throws Exception {
		// A dynamic (.ecore-only) tip has no generated_package class to resolve, so it is never flagged.
		String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<plugin>\n"
				+ "   <extension id=\"Widget-2.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
				+ "      <resource location=\"model/widget.ecore\" uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "   </extension>\n"
				+ "   <extension point=\"com.humanfactor.emf.emodel.emodel_evolution\">\n"
				+ "      <resource location=\"widget.evolution\" uri=\"http://acme.com/Widget/2.0.0\"/>\n"
				+ "   </extension>\n</plugin>\n";
		Files.write(root.resolve("plugin.xml"), xml.getBytes(StandardCharsets.UTF_8));

		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_GENERATED_CODE, Severity.WARNING));
	}

	@Test
	void flagsALivingCustomizationMissingFromAFrozenTwin(@TempDir Path root) throws Exception {
		// The living tip carries a @generated NOT method; its frozen 1.0.0 twin (widget100) is plain @generated.
		String living = "package com.acme.widgets.widget.impl;\npublic class WidgetImpl {\n"
				+ "\t/** @generated NOT */\n\tpublic String label() { return \"custom\"; }\n}\n";
		String frozen = "package com.acme.widgets.widget100.impl;\npublic class WidgetImpl {\n"
				+ "\t/** @generated */\n\tpublic String label() { return null; }\n}\n";
		Path livingFile = root.resolve("src/com/acme/widgets/widget/impl/WidgetImpl.java");
		Path frozenFile = root.resolve("src/com/acme/widgets/widget100/impl/WidgetImpl.java");
		Files.createDirectories(livingFile.getParent());
		Files.createDirectories(frozenFile.getParent());
		Files.write(livingFile, living.getBytes(StandardCharsets.UTF_8));
		Files.write(frozenFile, frozen.getBytes(StandardCharsets.UTF_8));

		assertTrue(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION,
				Severity.INFO), "the frozen twin regenerated label() as plain @generated -> a frozen-customization INFO");

		// Marking the frozen twin's method @generated NOT (the customization was carried) clears it.
		Files.write(frozenFile, frozen.replace("@generated", "@generated NOT").getBytes(StandardCharsets.UTF_8));
		assertFalse(has(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION,
				Severity.INFO), "once the frozen twin carries the customization, the invariant holds");
	}

	/** The finding of a given category, or {@code null}. */
	private static Finding find(List<Finding> fs, String category) {
		for (Finding f : fs) {
			if (f.getCategory().equals(category)) {
				return f;
			}
		}
		return null;
	}

	@Test
	void namesTheEOperationAndOffersTheModelFixInTheMessage(@TempDir Path root) throws Exception {
		// A living tip customization that implements an EOperation (recompute), missing from its frozen twin.
		String living = "package com.acme.widgets.widget.impl;\npublic class WidgetImpl {\n"
				+ "\t/** @generated NOT */\n\tpublic int recompute() { return 1; }\n"
				+ "\t/** @generated NOT */\n\tpublic String getLabel() { return \"x\"; }\n}\n";
		String frozen = "package com.acme.widgets.widget100.impl;\npublic class WidgetImpl {}\n";
		Files.createDirectories(root.resolve("src/com/acme/widgets/widget/impl"));
		Files.createDirectories(root.resolve("src/com/acme/widgets/widget100/impl"));
		Files.write(root.resolve("src/com/acme/widgets/widget/impl/WidgetImpl.java"), living.getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("src/com/acme/widgets/widget100/impl/WidgetImpl.java"), frozen.getBytes(StandardCharsets.UTF_8));
		// The living ecore declares Widget with an EOperation 'recompute' (getLabel is a feature accessor).
		Files.createDirectories(root.resolve("model"));
		Files.write(root.resolve("model/widget.ecore"),
				("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<ecore:EPackage xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\""
						+ " xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\""
						+ " nsURI=\"http://acme.com/Widget/3.0.0\" nsPrefix=\"widget\">\n"
						+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\">\n"
						+ "    <eOperations name=\"recompute\"/>\n"
						+ "  </eClassifiers>\n</ecore:EPackage>\n").getBytes(StandardCharsets.UTF_8));

		Finding f = find(ProjectCheckEngine.check(root, settings()), ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION);
		assertTrue(f != null, "a frozen-customization finding is produced");
		assertTrue(f.getMessage().contains("Move operation bodies to the model"),
				"the message offers the model fix (the phrase the quick-fix generator keys on): " + f.getMessage());
		assertTrue(f.getMessage().contains("recompute"), "the operation is named");
	}

	@Test
	void flagsAcrossASplitSibling(@TempDir Path tmp) throws Exception {
		// The living customization is in the living project; the frozen twin was extracted to the legacy sibling.
		Path livingRoot = tmp.resolve("living");
		Path legacyRoot = tmp.resolve("legacy");
		String living = "package com.acme.widgets.widget.impl;\npublic class WidgetImpl {\n"
				+ "\t/** @generated NOT */\n\tpublic String label() { return \"custom\"; }\n}\n";
		String frozen = "package com.acme.widgets.widget100.impl;\npublic class WidgetImpl {\n"
				+ "\t/** @generated */\n\tpublic String label() { return null; }\n}\n";
		Path livingFile = livingRoot.resolve("src/com/acme/widgets/widget/impl/WidgetImpl.java");
		Path frozenFile = legacyRoot.resolve("src/com/acme/widgets/widget100/impl/WidgetImpl.java");
		Files.createDirectories(livingFile.getParent());
		Files.createDirectories(frozenFile.getParent());
		Files.write(livingFile, living.getBytes(StandardCharsets.UTF_8));
		Files.write(frozenFile, frozen.getBytes(StandardCharsets.UTF_8));

		// Sibling check with the living root supplied surfaces the cross-project gap on the legacy sibling.
		assertTrue(has(ProjectCheckEngine.checkSiblingBundle(legacyRoot, livingRoot, settings()),
				ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION, Severity.INFO), "cross-project frozen-customization INFO");
		// Without a living root (the plain overload) there is nothing to compare against, so no such finding.
		assertFalse(has(ProjectCheckEngine.checkSiblingBundle(legacyRoot, settings()),
				ProjectCheckEngine.CAT_FROZEN_CUSTOMIZATION, Severity.INFO), "no living root -> no cross-project check");
	}
}
