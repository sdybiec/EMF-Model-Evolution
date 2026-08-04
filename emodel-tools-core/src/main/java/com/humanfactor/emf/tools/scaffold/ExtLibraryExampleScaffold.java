package com.humanfactor.emf.tools.scaffold;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.project.ModelIntrospector;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Generates a ready-to-explore <b>brown-field</b> example: EMF's familiar <i>Extended Library</i> model,
 * <em>adopted</em> into the EModel framework and evolved one version — the enacted Golden-Paths BF-1 -&gt; GF-2
 * on-ramp for a developer evaluating Cambium against a model they already know.
 *
 * <p>It is <b>generated, not zipped</b>: it drives the same JDK-only engines the {@code adopt} goal / Adopt
 * wizard and Freeze-and-Bump use ({@link ModelIntrospector}, {@link AdoptionScaffold}, {@link
 * FreezeAndBumpEngine}) over a bundled {@code extlibrary.ecore}, so it can never drift from the tooling and is
 * covered by the same golden tests. The bundled model is a compact, EPL-origin Extended Library
 * (Library/Book/Writer); its nsURI is already versioned ({@code .../extlibrary/1.0.0}), so adopt keeps it
 * (Strategy A) and records the brown-field segment ({@code extlibrary}) that differs from the model name.
 *
 * <p>The result: a v1.0.0 baseline adopted under management (base copier + evolution overlay + evolution
 * builder + {@code .settings}), plus a v1.1.0 that adds {@code Book.subtitle} with a scaffolded migrator — so
 * the Lineage view opens populated and an instance can be upgraded on load. Dynamic ({@code .ecore}-only), so
 * it compiles with no codegen. A prototype of the recommended "provision a working EModel example" path.
 */
public final class ExtLibraryExampleScaffold {

	private static final String BASE_PACKAGE = "org.eclipse.emf.examples.extlibrary";
	private static final String BASELINE = "1.0.0";
	private static final String NEXT = "1.1.0";
	private static final String PROJECT_NAME = "extlibrary";

	private ExtLibraryExampleScaffold() {
	}

	/**
	 * Writes the adopted-and-evolved Extended Library example under {@code projectRoot} and returns the files
	 * created. Reuses the adopt + freeze-and-bump engines, so the output matches what those tools produce by
	 * hand.
	 */
	public static List<Path> generate(Path projectRoot) throws IOException, ScaffoldException {
		List<Path> written = new ArrayList<Path>();
		// Native-PDE layout (src/ + model/), so the example resolves against the INSTALLED Cambium bundles via
		// Require-Bundle from the PDE target platform — not by Maven/m2e resolving artifacts out of ~/.m2.
		Path modelDir = projectRoot.resolve("model");
		Path javaDir = projectRoot.resolve("src");

		// 1. Lay the bundled Extended Library ecore down and let the tooling DISCOVER its identity — the exact
		//    seam the green-field path skips (there the scaffold knows the identity up front).
		Files.createDirectories(modelDir);
		Path flat = modelDir.resolve("extlibrary.ecore");
		Files.write(flat, EXTLIBRARY_ECORE.getBytes(StandardCharsets.UTF_8));
		ModelIntrospector.ModelFacts facts = ModelIntrospector.introspect(flat, null);
		String model = facts.getModelName();
		String host = facts.getHost();
		String baseName = facts.getModelFileBaseName();
		String nsUriBase = facts.getNsUriBase();
		String versionPrefix = AdoptionScaffold.versionPrefix(facts.getNsURI(), nsUriBase);
		boolean versionFreeBaseline = AdoptionScaffold.isVersionFree(facts.getNsURI());
		// The corpus is keyed off the nsURI SEGMENT (extlibrary), which for a brown-field model differs from
		// the model name (EXTLibrary) — freeze-and-bump lays new versions under <host>/<segment>/, so the
		// baseline must go there too.
		String segment = AdoptionScaffold.lastSegment(versionPrefix);

		// Move it into the corpus baseline slot <model>/<host>/<segment>/<version>/<base>.ecore.
		Path ecoreV1 = corpusEcore(modelDir, host, segment, BASELINE, baseName);
		Files.createDirectories(ecoreV1.getParent());
		Files.move(flat, ecoreV1, StandardCopyOption.REPLACE_EXISTING);
		written.add(ecoreV1);

		// 2. ADOPT (Strategy A — the model is already versioned): generate only the missing authoring
		//    artifacts (base copier + evolution overlay + evolution builder) and record the settings.
		written.add(AdoptionScaffold.generateBaseCopier(model, BASE_PACKAGE, versionPrefix, javaDir, false));
		written.add(AdoptionScaffold.generateEvolutionOverlay(model, BASE_PACKAGE, javaDir, false));
		written.add(AdoptionScaffold.generateEvolutionBuilder(model, BASE_PACKAGE, versionPrefix, baseName,
				BASELINE, PROJECT_NAME, javaDir, false, versionFreeBaseline));

		EModelSettings settings = new EModelSettings();
		settings.set(EModelSettings.MODEL_NAME, model)
				.set(EModelSettings.BASE_PACKAGE, BASE_PACKAGE)
				.set(EModelSettings.NS_URI_BASE, nsUriBase)
				.set(EModelSettings.HOST, host)
				.set(EModelSettings.MODEL_FILE_BASE_NAME, baseName)
				.set(EModelSettings.BASELINE_VERSION, BASELINE)
				.set(EModelSettings.NS_URI_STRATEGY, "keep")
				.set(EModelSettings.PROJECT_NAME, PROJECT_NAME)
				// Native PDE: OUTPUT_DIRECTORY=="src" is the isNativePde marker the doctor / freeze-and-bump read.
				.set(EModelSettings.MODEL_DIRECTORY, "model")
				.set(EModelSettings.OUTPUT_DIRECTORY, "src");
		// Brown-field: the nsURI segment (extlibrary) is not the model name — record it so freeze-and-bump /
		// new-migrator reconstruct <base>/<segment>/<version> rather than assuming the segment is the name.
		if (!segment.equals(model)) {
			settings.set(EModelSettings.NS_URI_SEGMENT, segment);
		}
		Path settingsFile = projectRoot.resolve(EModelSettings.SETTINGS_PATH);
		Files.createDirectories(settingsFile.getParent());
		Files.write(settingsFile, settings.render().getBytes(StandardCharsets.UTF_8));
		written.add(settingsFile);

		// 2.5. Build configuration, so the project compiles in the IDE rather than reporting an incomplete build
		//      path. This is a NATIVE PDE plug-in, so it resolves against the INSTALLED Cambium bundles through
		//      the PDE target platform via Require-Bundle — not by m2e resolving artifacts out of ~/.m2. Without
		//      these the JRE and dependencies are off the classpath (java.lang.Object unresolved) and 'src' is
		//      mistaken for the source root. The four files a native-PDE EModel bundle needs (from PdeScaffold):
		//      META-INF/MANIFEST.MF (Bundle-SymbolicName + Require-Bundle: com.humanfactor.emf.emodel + EMF),
		//      build.properties (compile src/, ship model/), .classpath (src source + JRE + requiredPlugins
		//      container, no m2e), and .project (PDE + JDT + EModel natures/builders, no m2e).
		String projectName = projectRoot.getFileName() == null ? PROJECT_NAME : projectRoot.getFileName().toString();
		EModelProjectSpec spec = new EModelProjectSpec()
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE)
				.setLivingProjectName(projectName)   // → Bundle-SymbolicName / modelArtifactId
				.setArtifactId(projectName)
				.setBasePackage(BASE_PACKAGE)
				.setModelName(model)
				.setNsUriBase(nsUriBase)
				.setModelFileBaseName(baseName);
		Path manifest = projectRoot.resolve("META-INF/MANIFEST.MF");
		Files.createDirectories(manifest.getParent());
		Files.write(manifest, PdeScaffold.modelManifest(spec).getBytes(StandardCharsets.UTF_8));
		written.add(manifest);
		Path buildProps = projectRoot.resolve("build.properties");
		Files.write(buildProps, PdeScaffold.buildProperties().getBytes(StandardCharsets.UTF_8));
		written.add(buildProps);
		Path dotClasspath = projectRoot.resolve(".classpath");
		Files.write(dotClasspath, PdeScaffold.dotClasspath().getBytes(StandardCharsets.UTF_8));
		written.add(dotClasspath);
		Path dotProject = projectRoot.resolve(".project");
		Files.write(dotProject, PdeScaffold.dotProject(projectName, true).getBytes(StandardCharsets.UTF_8));
		written.add(dotProject);

		// 3. EVOLVE one version with the real Freeze-and-Bump engine: freeze 1.0.0, bump the tip to 1.1.0, and
		//    scaffold the reflective migrator for the step.
		FreezeAndBumpEngine.run(new FreezeAndBumpSpec()
				.setModelName(model).setNewVersion(NEXT).setBasePackage(BASE_PACKAGE)
				.setLivingEcore(ecoreV1)
				.setModelDirectory(modelDir)
				.setOutputDirectory(javaDir)
				.setPackaging(EModelProjectSpec.PackagingStyle.PDE)
				.setCopierStyle(CopierStyle.REFLECTIVE));

		// 4. Give 1.1.0 an additive delta (Book gains a subtitle) so the lineage is meaningful — the
		//    name-matching copier handles it with no hand-written migrator code.
		Path ecoreV2 = corpusEcore(modelDir, host, segment, NEXT, baseName);
		addBookSubtitle(ecoreV2);
		written.add(ecoreV2);

		// 5. A README that explains the layout and the next steps (evolve further, generate the runtime seam).
		Path readme = projectRoot.resolve("README.md");
		Files.write(readme, renderReadme(model, baseName).getBytes(StandardCharsets.UTF_8));
		written.add(readme);

		return written;
	}

	private static Path corpusEcore(Path modelDir, String host, String model, String version, String baseName) {
		return modelDir.resolve(host + "/" + model + "/" + version + "/" + baseName + ".ecore");
	}

	/** Adds an additive {@code Book.subtitle} attribute to the 1.1.0 tip (a plain text insertion). */
	private static void addBookSubtitle(Path ecore) throws IOException {
		String xml = new String(Files.readAllBytes(ecore), StandardCharsets.UTF_8);
		String subtitle = "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"subtitle\" "
				+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n";
		Files.write(ecore, xml.replace(TITLE_FEATURE, TITLE_FEATURE + subtitle).getBytes(StandardCharsets.UTF_8));
	}

	private static String renderReadme(String model, String baseName) {
		StringBuilder sb = new StringBuilder();
		sb.append("# ").append(model).append(" — a Cambium brown-field example\n\n");
		sb.append("EMF's Extended Library model, **adopted** into the EModel framework and evolved one ")
				.append("version — the brown-field on-ramp (adopt an existing model, then evolve it).\n\n");
		sb.append("## What you're looking at\n\n");
		sb.append("- **`model/…/1.0.0/`** — the adopted baseline (kept its nsURI).\n");
		sb.append("- **`model/…/1.1.0/`** — the next version; `Book` gained a `subtitle`, ")
				.append("with a scaffolded migrator for the step.\n");
		sb.append("- **`src/`** — the base copier + evolution builder the adopt step generated.\n");
		sb.append("- **`META-INF/MANIFEST.MF`** — a native PDE plug-in; it resolves the Cambium + EMF runtime ")
				.append("through **Require-Bundle** against your target platform (the installed bundles), not Maven.\n");
		sb.append("- **`.settings`** — the recorded model identity (dynamic `.ecore`-only, so no codegen).\n\n");
		sb.append("## Prerequisite: set your target platform\n\n");
		sb.append("This is a **native PDE plug-in**, so it does *not* pull the Cambium and EMF runtime from ")
				.append("Maven (`~/.m2`) — it resolves them through **Require-Bundle** against your workspace's ")
				.append("**active target platform**. Until that target contains those bundles, PDE reports the ")
				.append("`Require-Bundle` entries in `META-INF/MANIFEST.MF` as unresolved and the project will not ")
				.append("compile.\n\n");
		sb.append("The target must provide:\n\n");
		sb.append("- the **EMF runtime** — `org.eclipse.emf.ecore` and `org.eclipse.emf.ecore.xmi` (from the EMF ")
				.append("SDK feature `org.eclipse.emf.sdk.feature.group`);\n");
		sb.append("- the **Cambium (EModel) runtime** — `com.humanfactor.emf.emodel`, ")
				.append("`com.humanfactor.emf.emodel.evolutionbuilder`, and ")
				.append("`com.humanfactor.emf.emodel.evolutionbuilder.projectmap` (from the EModel Runtime feature ")
				.append("`").append("com.humanfactor.emf.emodel.runtime.feature.feature.group").append("`);\n");
		sb.append("- **SLF4J** (`slf4j.api` — some platforms ship it as `org.slf4j.api`), which the framework ")
				.append("bundles import.\n\n");
		sb.append("### Point the workspace at a target that has them\n\n");
		sb.append("1. If you are **developing the Cambium tooling from source** in this same workspace, the ")
				.append("framework bundles are already open projects, so PDE resolves them from the workspace — ")
				.append("just make sure your active target also supplies the EMF SDK and SLF4J (e.g. one of the ")
				.append("framework's own `*.target` files).\n");
		sb.append("2. Otherwise, add a **Software Site** location to your target platform (*Window > Preferences ")
				.append("> Plug-in Development > Target Platform > Edit > Add > Software Site*):\n");
		sb.append("   - the Eclipse release `https://download.eclipse.org/releases/2024-06/` — select the ")
				.append("**EMF SDK** and (for SLF4J) an **Orbit/SimRel** unit providing `slf4j.api`;\n");
		sb.append("   - the **Cambium EModel p2 site** (your published update site, or a local ")
				.append("`file:` URL of `releng/com.humanfactor.emf.emodel.repository/target/repository`) — select the ")
				.append("**EModel Runtime** feature.\n");
		sb.append("   Then **Apply** and set it as the active target platform.\n\n");
		sb.append("A generated split project ships a self-contained `.target` with exactly these three locations; ")
				.append("this example does not (it is a single plug-in), so you point it at a target you already ")
				.append("have or assemble one as above.\n\n");
		sb.append("Open the **Cambium Lineage** view to see the 1.0.0 → 1.1.0 step badged.\n\n");
		sb.append("## Try it\n\n");
		sb.append("- **Freeze and Bump** again to cut 1.2.0 (edit the tip `.ecore` first, then run it).\n");
		sb.append("- **Generate Runtime Adapter** to get the `").append(model)
				.append("Upgrade` facade, then load a v1.0.0 `.").append(baseName)
				.append("` instance through it and watch it come back upgraded.\n");
		sb.append("- Do the same on **your own** existing EMF model: *Cambium: Add EModel Evolution* (Adopt).\n");
		return sb.toString();
	}

	// --- The bundled model -------------------------------------------------------------------------------

	/**
	 * The v1.0.0 {@code title} attribute line — the anchor the 1.1.0 additive edit inserts {@code subtitle}
	 * after (and it stays identical after freeze-and-bump, which only rewrites the nsURI).
	 */
	private static final String TITLE_FEATURE =
			"    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"title\" "
					+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n";

	/**
	 * A compact, recognizable Extended Library: a {@code Library} of {@code Book}s and {@code Writer}s, at
	 * EMF's conventional versioned nsURI. Model name {@code EXTLibrary} (EPackage name) deliberately differs
	 * from the nsURI segment {@code extlibrary} (nsPrefix) — the brown-field case the tooling records.
	 *
	 * <p><b>Provenance / license.</b> This model is <b>derived from the Eclipse Modeling Framework's
	 * {@code org.eclipse.emf.examples.library} (Extended Library) sample</b> — it reuses that sample's
	 * package name ({@code EXTLibrary}), nsURI base
	 * ({@code http://www.eclipse.org/emf/examples/library/extlibrary}), and Library/Book/Writer shape. The
	 * EMF examples are licensed under the <b>Eclipse Public License 2.0</b>, so this derived on-ramp content
	 * carries that provenance. It is shipped only as the brown-field <i>on-ramp</i> example; the framework's
	 * primary corpus and worked examples use the original, in-house {@code http://www.humanfactor.com/Library}
	 * model (no third-party license). See {@code docs/EModel-Example-Provenance.md}.
	 */
	static final String EXTLIBRARY_ECORE =
			"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
			+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
			+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
			+ "    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"EXTLibrary\"\n"
			+ "    nsURI=\"http://www.eclipse.org/emf/examples/library/extlibrary/1.0.0\" nsPrefix=\"extlibrary\">\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Library\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" "
			+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"books\" upperBound=\"-1\" "
			+ "eType=\"#//Book\" containment=\"true\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"writers\" upperBound=\"-1\" "
			+ "eType=\"#//Writer\" containment=\"true\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Book\">\n"
			+ TITLE_FEATURE
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"pages\" "
			+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt\"/>\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"author\" eType=\"#//Writer\"/>\n"
			+ "  </eClassifiers>\n"
			+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Writer\">\n"
			+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"name\" "
			+ "eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EString\"/>\n"
			+ "  </eClassifiers>\n"
			+ "</ecore:EPackage>\n";
}
