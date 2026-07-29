package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.ProjectScaffold;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;

/**
 * Shared logic for generating a project's runtime adapter ({@code <Model>Upgrade} +
 * {@code <Model>BatchUpgradeConfigurer}) from its {@code .settings}, threading the Strategy-B
 * {@code legacyNsUri} bridge. Used by both the command handler and the Lineage view action.
 *
 * <p><b>Where it writes.</b> For a <b>split</b> (any packaging) the adapter is the consumer-facing seam, so it
 * goes in its own dedicated <b>runtime</b> project — a {@code <livingBsn>.runtime} PDE plug-in (native PDE) or a
 * {@code runtime} reactor module (Maven/Tycho) — created + imported on first use and requiring/depending on the
 * migration project. That keeps migration to migrators/copiers and the model bundles to schema. For a single
 * project the adapter goes in that project. If a Maven/Tycho reactor can't be located (no parent {@code
 * pom.xml}), it falls back to writing the adapter into the migration module.
 */
public final class RuntimeAdapterGenerator {

	private RuntimeAdapterGenerator() {
	}

	public static void generate(IProject project) throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(project);
		EModelSettings s = ctx.settings();
		String model = s.get(EModelSettings.MODEL_NAME);
		String base = s.get(EModelSettings.BASE_PACKAGE);
		if (model == null || base == null) {
			throw new IllegalStateException("Project has no EModel settings — adopt or create it first.");
		}
		// The nsURI prefix keys off the corpus segment, which for a brown-field adopt is not the model name
		// (e.g. the EMF sample's nsURI segment is 'extlibrary', its model name 'EXTLibrary').
		String prefix = ctx.setting(EModelSettings.NS_URI_BASE, "") + "/" + ctx.corpusSegment();
		String ext = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
		Map<String, String> aliases = legacyAliases(s.get(EModelSettings.LEGACY_NS_URI));
		String migOutRel = s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY);
		String migBase = ctx.setting(EModelSettings.MIGRATION_BASE_PACKAGE, base);

		if (isSet(migOutRel)) {
			// Split: a dedicated runtime project requiring the migration project. The facade lives in the runtime
			// project's own package while MIGRATOR_PACKAGE + the evolution builder key off the migration project.
			RuntimeTarget rt = ensureRuntimeTarget(ctx, model, base, migBase);
			if (rt != null) {
				String builderFqn = rt.migratorBase + ".builder." + model + "EvolutionBuilder";
				RuntimeAdapterScaffold.generate(model, rt.facadeBase, rt.migratorBase, prefix, ext, builderFqn,
						rt.srcDir, false, aliases);
				rt.project.refreshLocal(IResource.DEPTH_INFINITE, null);
				return;
			}
			// No locatable runtime target (e.g. a Maven/Tycho split with no reactor pom): keep the adapter in the
			// migration module rather than fail. Generating it in the model module would import a <base>.builder
			// package the model module does not have.
			String builderFqn = migBase + ".builder." + model + "EvolutionBuilder";
			Path migOutDir = ctx.root().resolve(migOutRel).normalize();
			RuntimeAdapterScaffold.generate(model, migBase, prefix, ext, builderFqn, migOutDir, false, aliases);
			IProject migProject = migrationProject(s);
			if (migProject != null) {
				com.humanfactor.emf.emodel.ui.wizards.PdeManifest
						.ensureFrameworkRequireBundle(migProject.getLocation().toFile().toPath());
				migProject.refreshLocal(IResource.DEPTH_INFINITE, null);
			} else {
				ctx.refresh();
			}
			return;
		}

		// Single project: the builder is in this project under <base>.builder.
		String builderFqn = base + ".builder." + model + "EvolutionBuilder";
		RuntimeAdapterScaffold.generate(model, base, prefix, ext, builderFqn, ctx.outputDir(), false, aliases);
		// PDE: the generated <Model>Upgrade facade imports the framework bundles (EModelUpgrades,
		// EModelEvolutionUtil, the evolution builder) — ensure they are on Require-Bundle so it resolves
		// even when generate-runtime is run without a prior adopt. No-op for a Maven project.
		com.humanfactor.emf.emodel.ui.wizards.PdeManifest.ensureFrameworkRequireBundle(ctx.root());
		ctx.refresh();
	}

	/**
	 * The project {@link #generate} writes into — resolved (and, for a split, <b>created</b>) up front so callers
	 * can snapshot it for the undo history: the dedicated runtime project for a split (the {@code .runtime}
	 * plug-in or {@code runtime} module), else {@code modelProject}. Snapshotting the model project instead would
	 * capture nothing (the adapter is written elsewhere), so Undo would fall through to the previous command (e.g.
	 * the Freeze and Bump) and leave the adapter behind. Creating the runtime project here (a structural, one-time
	 * action like Split Project) means the subsequent facade write inside the undoable operation is what Undo
	 * takes back.
	 */
	public static IProject prepareTargetProject(IProject modelProject) throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(modelProject);
		EModelSettings s = ctx.settings();
		String model = s.get(EModelSettings.MODEL_NAME);
		String base = s.get(EModelSettings.BASE_PACKAGE);
		if (model == null || base == null || !isSet(s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY))) {
			return modelProject;
		}
		RuntimeTarget rt = ensureRuntimeTarget(ctx, model, base, ctx.setting(EModelSettings.MIGRATION_BASE_PACKAGE, base));
		if (rt != null) {
			return rt.project;
		}
		IProject mig = migrationProject(s);
		return mig != null ? mig : modelProject;
	}

	/**
	 * Where the generated runtime adapter lives + how consumer actions (Write Evolution, Batch Upgrade) address
	 * it, kept in one place so they stay in step with {@link #generate}. {@code classpathProject} is the project
	 * whose runtime classpath hosts the facade — the dedicated runtime project for a split (once generated), else
	 * the model project (also the pre-generation fallback, so the "not generated yet" preflight still fires
	 * there). {@code facadeBase} is the package the facade sits under: the runtime bundle's own name for a
	 * native-PDE split, else the shared base package.
	 */
	public static final class RuntimeCoordinates {
		public final IProject classpathProject;
		public final String facadeBase;

		RuntimeCoordinates(IProject classpathProject, String facadeBase) {
			this.classpathProject = classpathProject;
			this.facadeBase = facadeBase == null ? "" : facadeBase;
		}

		/** The generated {@code <facadeBase>.runtime.<Model>Upgrade} facade FQN (empty if the base is unknown). */
		public String facadeFqn(String model) {
			return facadeBase.isEmpty() ? "" : facadeBase + ".runtime." + model + "Upgrade";
		}

		/** The generated {@code <facadeBase>.runtime.<Model>BatchUpgradeConfigurer} FQN (empty if base unknown). */
		public String configurerFqn(String model) {
			return facadeBase.isEmpty() ? "" : facadeBase + ".runtime." + model + "BatchUpgradeConfigurer";
		}
	}

	/**
	 * Resolves the runtime adapter's {@link RuntimeCoordinates} for a model project without creating anything —
	 * the read-only counterpart of {@link #generate}. Consumers use it to preflight (is the facade on the
	 * classpath?) and to launch against the right project with the right FQN.
	 */
	public static RuntimeCoordinates coordinates(IProject modelProject) throws Exception {
		EModelProjectContext ctx = EModelProjectContext.of(modelProject);
		EModelSettings s = ctx.settings();
		boolean split = isSet(s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY));
		String facadeBase = (split && isNativePde(s)) ? modelProject.getName() : s.get(EModelSettings.BASE_PACKAGE);
		IProject classpathProject = modelProject;
		if (split) {
			String rpName = s.get(EModelSettings.RUNTIME_PROJECT_NAME);
			if (isSet(rpName)) {
				IProject rp = ResourcesPlugin.getWorkspace().getRoot().getProject(rpName);
				if (rp != null && rp.exists() && rp.isOpen()) {
					classpathProject = rp;
				}
			}
		}
		return new RuntimeCoordinates(classpathProject, facadeBase);
	}

	/**
	 * Ensures the split's dedicated runtime project exists (envelope written + imported), records its name on the
	 * model project's settings, and returns where the facade goes. Native PDE → a standalone {@code
	 * <livingBsn>.runtime} plug-in whose facade sits in its own package (migrators keyed off the migration
	 * bundle). Maven/Tycho → a {@code runtime} reactor module (spliced into the parent pom), sharing the model's
	 * base package with migration. Returns {@code null} for a Maven/Tycho split whose reactor pom can't be found,
	 * so the caller falls back to the migration module. Non-destructive; a re-run only refreshes the facade.
	 */
	private static RuntimeTarget ensureRuntimeTarget(EModelProjectContext ctx, String model, String base,
			String migBase) throws Exception {
		if (isNativePde(ctx.settings())) {
			String livingBsn = ctx.project().getName();
			String runtimeBsn = livingBsn + ".runtime";
			Path runtimeRoot = ctx.root().getParent().resolve(runtimeBsn);
			String migBsn = ctx.setting(EModelSettings.MIGRATION_PROJECT_NAME, migBase);
			ProjectScaffold.writeRuntimeBundleEnvelope(runtimeRoot, runtimeBsn, migBsn, livingBsn);
			IProject runtimeProject = importProjectAt(runtimeRoot);
			recordRuntimeProjectName(ctx, runtimeProject.getName());
			// facadeBase = livingBsn -> the facade lands in <livingBsn>.runtime, matching the runtime bundle's name.
			return new RuntimeTarget(runtimeProject, runtimeRoot.resolve("src"), livingBsn, migBase);
		}

		// Maven/Tycho reactor module (sibling of ../migration, under the reactor's parent pom).
		Path reactorRoot = ctx.root().getParent();
		if (reactorRoot == null) {
			return null;
		}
		Path reactorPom = reactorRoot.resolve("pom.xml");
		if (!Files.isRegularFile(reactorPom)) {
			return null;
		}
		EModelProjectSpec spec = reconstructSpec(ctx, reactorRoot, reactorPom);
		Path runtimeRoot = reactorRoot.resolve("runtime");
		ProjectScaffold.writeRuntimeModuleEnvelope(spec, runtimeRoot);
		// Join the module to the reactor build (idempotent; leaves the pom untouched if already listed).
		String pom = new String(Files.readAllBytes(reactorPom), StandardCharsets.UTF_8);
		String updated = ProjectScaffold.withModule(pom, "runtime");
		if (!updated.equals(pom)) {
			Files.write(reactorPom, updated.getBytes(StandardCharsets.UTF_8));
			refreshIfInWorkspace(reactorRoot);
		}
		IProject runtimeProject = importProjectAt(runtimeRoot);
		recordRuntimeProjectName(ctx, runtimeProject.getName());
		// Maven/Tycho share one base package across modules, so the facade and its migrators both key off base.
		return new RuntimeTarget(runtimeProject, runtimeRoot.resolve("src/main/java"), base, base);
	}

	/**
	 * Rebuilds the minimum {@link EModelProjectSpec} the runtime-module renderers need: reactor coordinates +
	 * emodel version read from the parent pom, model identity from settings, and the packaging style detected
	 * from whether the migration module carries an OSGi manifest (Tycho {@code eclipse-plugin}) or not (Maven jar).
	 */
	private static EModelProjectSpec reconstructSpec(EModelProjectContext ctx, Path reactorRoot, Path reactorPom) {
		EModelSettings s = ctx.settings();
		String[] coords = readReactorCoordinates(reactorPom); // groupId, artifactId, emodelVersion
		boolean tycho = Files.isRegularFile(reactorRoot.resolve("migration/META-INF/MANIFEST.MF"));
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId(firstNonBlank(coords[0], "com.example"))
				.setArtifactId(firstNonBlank(coords[1], ctx.project().getName()))
				.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
				.setModelName(s.get(EModelSettings.MODEL_NAME))
				.setNsUriBase(firstNonBlank(s.get(EModelSettings.NS_URI_BASE), "http://www.example.com"))
				.setHost(ctx.host())
				.setModelFileBaseName(firstNonBlank(s.get(EModelSettings.MODEL_FILE_BASE_NAME),
						s.get(EModelSettings.MODEL_NAME).toLowerCase()))
				.setSplit(true)
				.setPackaging(tycho ? PackagingStyle.TYCHO : PackagingStyle.MAVEN);
		if (isSet(coords[2])) {
			spec.setEmodelVersion(coords[2]);
		}
		return spec;
	}

	/** Reads groupId (own, else parent), artifactId, and the {@code emodelVersion} property from a reactor pom. */
	private static String[] readReactorCoordinates(Path pom) {
		String[] coords = new String[3];
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(false);
			Document doc = factory.newDocumentBuilder().parse(pom.toFile());
			Element project = doc.getDocumentElement();
			coords[0] = firstNonBlank(childText(project, "groupId"), parentChildText(project, "groupId"));
			coords[1] = childText(project, "artifactId");
			Element props = firstChildElement(project, "properties");
			coords[2] = props != null ? childText(props, "emodelVersion") : null;
		} catch (Exception ignored) {
			// unreadable pom — the caller's firstNonBlank fallbacks apply
		}
		return coords;
	}

	/** Loads a project's {@code .project} at {@code projectDir} and creates/opens it in the workspace if absent. */
	private static IProject importProjectAt(Path projectDir) throws Exception {
		IWorkspace ws = ResourcesPlugin.getWorkspace();
		IProjectDescription desc = ws
				.loadProjectDescription(new org.eclipse.core.runtime.Path(projectDir.resolve(".project").toString()));
		desc.setLocationURI(projectDir.toUri());
		IProject project = ws.getRoot().getProject(desc.getName());
		if (!project.exists()) {
			project.create(desc, null);
		}
		if (!project.isOpen()) {
			project.open(null);
		}
		return project;
	}

	private static void recordRuntimeProjectName(EModelProjectContext ctx, String name) throws Exception {
		if (!name.equals(ctx.settings().get(EModelSettings.RUNTIME_PROJECT_NAME))) {
			ctx.settings().set(EModelSettings.RUNTIME_PROJECT_NAME, name);
			ctx.saveSettings();
			ctx.refresh();
		}
	}

	/** Refreshes the workspace project whose location is {@code dir}, if one is open there (best effort). */
	private static void refreshIfInWorkspace(Path dir) {
		try {
			for (IProject p : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
				if (p.isOpen() && p.getLocation() != null && p.getLocation().toFile().toPath().equals(dir)) {
					p.refreshLocal(IResource.DEPTH_INFINITE, null);
					return;
				}
			}
		} catch (Exception ignored) {
			// a refresh failure is not fatal — the on-disk pom edit still stands
		}
	}

	private static IProject migrationProject(EModelSettings s) {
		String name = s.get(EModelSettings.MIGRATION_PROJECT_NAME);
		if (!isSet(name)) {
			return null;
		}
		IProject mig = ResourcesPlugin.getWorkspace().getRoot().getProject(name);
		return (mig != null && mig.exists() && mig.getLocation() != null) ? mig : null;
	}

	/** A native-PDE project keeps its Java under {@code src} (Maven/Tycho use {@code src/main/java}). */
	private static boolean isNativePde(EModelSettings s) {
		return "src".equals(s.get(EModelSettings.OUTPUT_DIRECTORY));
	}

	private static boolean isSet(String value) {
		return value != null && !value.trim().isEmpty();
	}

	private static String firstNonBlank(String a, String b) {
		return isSet(a) ? a : b;
	}

	// --- tiny DOM helpers (namespace-unaware, matching the pom parsing style used elsewhere in the UI) ---

	private static Element firstChildElement(Element parent, String name) {
		for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && name.equals(n.getNodeName())) {
				return (Element) n;
			}
		}
		return null;
	}

	private static String childText(Element parent, String name) {
		Element child = firstChildElement(parent, name);
		return child == null ? null : child.getTextContent().trim();
	}

	private static String parentChildText(Element project, String name) {
		Element parent = firstChildElement(project, "parent");
		return parent == null ? null : childText(parent, name);
	}

	private static Map<String, String> legacyAliases(String spec) {
		Map<String, String> aliases = new LinkedHashMap<String, String>();
		if (spec != null && !spec.trim().isEmpty()) {
			int eq = spec.lastIndexOf('=');
			if (eq > 0 && eq < spec.length() - 1) {
				aliases.put(spec.substring(0, eq).trim(), spec.substring(eq + 1).trim());
			}
		}
		return aliases;
	}

	private static final class RuntimeTarget {
		final IProject project;
		final Path srcDir;
		final String facadeBase;
		final String migratorBase;

		RuntimeTarget(IProject project, Path srcDir, String facadeBase, String migratorBase) {
			this.project = project;
			this.srcDir = srcDir;
			this.facadeBase = facadeBase;
			this.migratorBase = migratorBase;
		}
	}
}
