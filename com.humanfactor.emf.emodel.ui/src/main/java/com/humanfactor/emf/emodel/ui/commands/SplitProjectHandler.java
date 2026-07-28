package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import javax.xml.parsers.DocumentBuilderFactory;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.humanfactor.emf.tools.EModelProjectSpec;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.LegacySplitExtractEngine;
import com.humanfactor.emf.tools.ProjectLayout;
import com.humanfactor.emf.tools.SplitLayout;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * Command handler for <b>Split into living/legacy/migration</b>: extracts the selected single (live-model)
 * EModel project into an Option B three-module reactor at a directory the developer picks, via
 * {@link LegacySplitExtractEngine}. Non-destructive — the source project is preserved; the developer
 * reviews the generated reactor and then replaces the old project. See
 * {@code docs/EModel-Living-Legacy-Split-Design.md}.
 */
public class SplitProjectHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		Shell shell = HandlerUtil.getActiveShell(event);
		IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}

		EModelProjectContext ctx;
		try {
			ctx = EModelProjectContext.of(project);
		} catch (Exception e) {
			MessageDialog.openError(shell, "Cambium: Split into Living/Legacy/Migration",
					"Could not read '" + project.getName() + "': " + e.getMessage());
			return null;
		}
		EModelSettings settings = ctx.settings();
		String modelName = settings.get(EModelSettings.MODEL_NAME);
		String basePackage = settings.get(EModelSettings.BASE_PACKAGE);
		if (modelName == null || basePackage == null) {
			MessageDialog.openError(shell, "Cambium: Split", "'" + project.getName() + "' is not an EModel project "
					+ "(no model settings). Adopt or create it first.");
			return null;
		}
		// Block only if the split modules the settings name still EXIST — a preserve-original split records
		// the legacy/migration dirs in the untouched original, so a settings-only check would keep blocking
		// re-splitting forever, even after the developer deletes the generated modules to regenerate them.
		if (SplitLayout.isSplitPresent(ctx.root(), settings)) {
			MessageDialog.openInformation(shell, "Cambium: Split", "'" + project.getName() + "' is already a "
					+ "living/legacy/migration split project (its legacy/migration modules exist). Delete them "
					+ "first to re-split.");
			return null;
		}

		// Two independent choices (see the engine's Options): preserve the original project as the living
		// module (adding legacy + migration alongside it) vs. a fresh reactor that orphans it; and Tycho
		// (eclipse-plugin PDE) vs. plain Maven packaging for the generated modules.
		final boolean preserveOriginal = MessageDialog.openQuestion(shell,
				"Cambium: Split into Living/Legacy/Migration",
				"Preserve '" + project.getName() + "' as the living module?\n\n"
						+ "Yes — keep this project (it becomes the living tip) and add the legacy + migration modules "
						+ "alongside it. The project is left untouched but for a .settings that routes freeze-and-bump "
						+ "to them. A single-version model is accepted (the siblings start empty).\n\n"
						+ "No — write a fresh three-module reactor (this project is left as-is but replaced by the "
						+ "reactor's model module).");
		// Packaging: Maven, Tycho (Maven-built eclipse-plugin), or native (pom-less) Eclipse PDE plug-ins.
		MessageDialog packagingDialog = new MessageDialog(shell, "Cambium: Split into Living/Legacy/Migration", null,
				"How should the generated modules be packaged?\n\n"
						+ "Maven — plain Java-SE Maven modules.\n"
						+ "Tycho — eclipse-plugin projects built by a Tycho reactor against a generated .target.\n"
						+ "Native PDE — pom-less Eclipse PDE plug-ins (src/ + model/) built by PDE, no Maven.",
				MessageDialog.QUESTION, new String[] { "Maven", "Tycho", "Native PDE" }, 0);
		int packagingChoice = packagingDialog.open();
		if (packagingChoice < 0) {
			return null; // dialog dismissed
		}
		EModelProjectSpec.PackagingStyle style = packagingChoice == 1 ? EModelProjectSpec.PackagingStyle.TYCHO
				: packagingChoice == 2 ? EModelProjectSpec.PackagingStyle.PDE
						: EModelProjectSpec.PackagingStyle.MAVEN;

		// Preflight: a fresh-reactor Split separates an evolved LIVE-MODEL project (a version-free tip Ecore at
		// the corpus root plus frozen <host>/<Model>/<version>/ snapshots). A plain single-version model has
		// nothing to move out — but preserve-original accepts it (empty siblings), so only gate the fresh path.
		String baseName = firstNonBlank(settings.get(EModelSettings.MODEL_FILE_BASE_NAME), modelName.toLowerCase());
		if (!preserveOriginal && !LegacySplitExtractEngine.isSplittable(ctx.root(), ctx.host(), modelName, baseName)) {
			String modelDir = ProjectLayout.detectModelDirectoryForTip(ctx.root(), baseName, null);
			boolean hasTip = ctx.root().resolve(modelDir).resolve(baseName + ".ecore").toFile().isFile();
			String why = hasTip
					? "Its tip Ecore (" + modelDir + "/" + baseName + ".ecore) was found, but there are no frozen "
							+ "<host>/<segment>/<version>/ snapshots beside it — nothing to move out yet."
					: "No version-free tip Ecore was found (looked for " + modelDir + "/" + baseName + ".ecore).";
			MessageDialog.openError(shell, "Cambium: Split into Living/Legacy/Migration",
					"'" + project.getName() + "' cannot be split — it is not an evolved live-model project.\n\n"
							+ "Split moves the legacy versions and their generated code out of an evolved live-model "
							+ "project: a version-free tip Ecore at the corpus root plus frozen "
							+ "<host>/<segment>/<version>/ snapshots.\n\n" + why + "\n\n"
							+ "If this is a single-version EMF model, evolve it with Freeze-and-Bump first (each "
							+ "bump freezes the outgoing version); the split becomes meaningful once the project "
							+ "has frozen versions to move out. If the tip is named differently, check the "
							+ "modelFileBaseName in the project's Cambium settings.");
			return null;
		}

		// Where to write the split. Native PDE places each generated plug-in (dir = its Bundle-SymbolicName)
		// directly in the WORKSPACE ROOT with no parent reactor — the shared .target/category.xml live in a
		// dedicated <livingBsn>.releng project — so there is nothing to pick; write straight to the workspace
		// root. Maven/Tycho write a reactor (a parent dir aggregating the modules), so the developer chooses
		// an empty directory for it. Either way the source project is left intact.
		String artifactId = firstNonBlank(settings.get(EModelSettings.PROJECT_NAME), project.getName());
		final Path targetRoot;
		if (style == EModelProjectSpec.PackagingStyle.PDE) {
			targetRoot = ResourcesPlugin.getWorkspace().getRoot().getLocation().toFile().toPath();
		} else {
			DirectoryDialog dialog = new DirectoryDialog(shell, SWT.SAVE);
			dialog.setText("Cambium: Split into living/legacy/migration");
			dialog.setMessage("Choose an empty directory to write the " + artifactId
					+ " living/legacy/migration reactor into. The current project is left untouched.");
			File parent = ctx.root().getParent() == null ? null : ctx.root().getParent().toFile();
			if (parent != null) {
				dialog.setFilterPath(parent.getAbsolutePath());
			}
			String chosen = dialog.open();
			if (chosen == null) {
				return null; // cancelled
			}
			targetRoot = new File(chosen).toPath();
		}

		String[] coords = readCoordinates(ctx.root());
		EModelProjectSpec spec = new EModelProjectSpec()
				.setGroupId(firstNonBlank(coords[0], "com.example"))
				.setArtifactId(firstNonBlank(coords[1], artifactId))
				.setBasePackage(basePackage)
				.setModelName(modelName)
				.setNsUriBase(firstNonBlank(settings.get(EModelSettings.NS_URI_BASE), "http://www.example.com"))
				.setHost(ctx.host())
				.setModelFileBaseName(firstNonBlank(settings.get(EModelSettings.MODEL_FILE_BASE_NAME),
						modelName.toLowerCase()))
				.setEmodelVersion(firstNonBlank(coords[2], toolingFrameworkVersion()))
				.setLivingProjectName(project.getName())
				.setPackaging(style);

		final LegacySplitExtractEngine.Options options = new LegacySplitExtractEngine.Options()
				.setPreserveOriginal(preserveOriginal).setPackaging(style);

		// Preflight: the extract overwrites its generated modules in place (so a re-split regenerates rather
		// than crashing on leftover files). Deleting the generated projects from the workspace does not remove
		// their on-disk folders, so warn if any target project folder is still present and non-empty — hand
		// edits in them (e.g. migration copiers) would be replaced.
		java.util.List<String> leftover = new java.util.ArrayList<String>();
		for (Path dir : LegacySplitExtractEngine.plannedProjectDirs(targetRoot, spec, options)) {
			if (isNonEmptyDir(dir)) {
				leftover.add(dir.getFileName().toString());
			}
		}
		if (!leftover.isEmpty() && !MessageDialog.openConfirm(shell, "Cambium: Split into Living/Legacy/Migration",
				"These generated project folders already exist under\n" + targetRoot + "\nand will be overwritten:\n\n"
						+ "  " + String.join("\n  ", leftover) + "\n\n"
						+ "Any hand edits in them (for example migration copiers) will be replaced. "
						+ "Overwrite and regenerate the split?")) {
			return null; // the developer declined; leave the leftover folders untouched
		}

		final AtomicReference<LegacySplitExtractEngine.Result> result =
				new AtomicReference<LegacySplitExtractEngine.Result>();
		Throwable failure = EngineProgress.run(
				PlatformUI.getWorkbench().getProgressService(), Messages.progress_split,
				monitor -> result.set(LegacySplitExtractEngine.extract(ctx.root(), spec, targetRoot, options)));
		if (failure != null) {
			// Surface it as a dialog: an ExecutionException out of a handler is only logged, so the command
			// would otherwise look like it did nothing. Prefix the exception type — some IO failures (e.g. a
			// bare-path FileAlreadyExistsException) have a message that is only a path, unintelligible alone.
			String detail = failure.getMessage() != null ? failure.getMessage() : failure.toString();
			MessageDialog.openError(shell, "Cambium: Split into Living/Legacy/Migration",
					"Split failed (" + failure.getClass().getSimpleName() + "): " + detail);
			return null;
		}

		try {
			project.getWorkspace().getRoot().refreshLocal(IResource.DEPTH_INFINITE, null);
		} catch (Exception ignored) {
			// best-effort refresh; the reactor is written outside the workspace project anyway
		}
		LegacySplitExtractEngine.Result r = result.get();
		boolean pde = style == EModelProjectSpec.PackagingStyle.PDE;
		String flavorPrefix = style == EModelProjectSpec.PackagingStyle.TYCHO ? "Tycho (PDE) " : pde ? "native PDE " : "";
		String flavor = flavorPrefix + "living/legacy/migration";
		// Native PDE names each project dir after its Bundle-SymbolicName at the workspace root (no model/
		// legacy/migration reactor folders); Maven/Tycho use those generic module folders under the reactor.
		String legacyHint = pde ? "<bsn>.legacy" : "legacy/";
		String migrationHint = pde ? "<bsn>.migration" : "migration/";
		String living = preserveOriginal
				? "  living: '" + project.getName() + "' (preserved in place; .settings route freeze-and-bump here)\n"
				: "  living (" + (pde ? "<bsn>" : "model/") + "): the tip + " + r.getLivingPackages() + "\n";
		String summary = "Wrote the " + flavor + " modules to:\n" + targetRoot
				+ (pde ? "\n(each plug-in's directory is its Bundle-SymbolicName; shared files in <bsn>.releng, "
						+ "the deployable feature in <bsn>.feature)" : "") + "\n\n"
				+ living
				+ "  legacy (" + legacyHint + "): " + r.getLegacyPackages() + " + the frozen corpus + plugin.xml\n"
				+ "  migration (" + migrationHint + "): " + r.getMigrationPackages() + "\n\n"
				+ r.getWritten().size() + " files written. '" + project.getName() + "' is preserved"
				+ (r.getRemovedFromLiving().isEmpty() ? "."
						: " (its now-duplicate migration packages " + r.getRemovedFromLiving()
								+ " were moved into the migration project).");
		if (MessageDialog.openQuestion(shell, "Cambium: Split",
				summary + "\n\nImport the reactor and its modules into the workspace now?")) {
			Throwable importFailure = importModules(targetRoot, r);
			if (importFailure != null) {
				MessageDialog.openError(shell, "Cambium: Split", "The reactor was written, but importing the projects "
						+ "failed: " + importFailure.getMessage() + "\nImport them manually via File > Import > "
						+ "Existing Projects into Workspace (tick 'Search for nested projects').");
			}
		}
		return null;
	}

	/**
	 * Imports exactly the projects this split wrote — every directory that received a {@code .project} file,
	 * derived from the engine result — each keeping its on-disk location. This is packaging-agnostic: a
	 * Maven/Tycho split imports the parent reactor at {@code targetRoot} plus its module dirs; a native-PDE
	 * split imports the BSN-named plug-ins, the {@code <livingBsn>.releng} and {@code <livingBsn>.feature}
	 * projects — and nothing else, which matters because a native-PDE {@code targetRoot} is the workspace root
	 * (blindly scanning it would re-import every existing project). A project whose name is already in the
	 * workspace is left as-is. Runs in a workspace operation; returns the failure or null.
	 */
	private Throwable importModules(Path targetRoot, LegacySplitExtractEngine.Result result) {
		java.util.LinkedHashSet<Path> projectDirs = new java.util.LinkedHashSet<Path>();
		for (Path written : result.getWritten()) {
			if (written != null && ".project".equals(written.getFileName().toString()) && written.getParent() != null) {
				projectDirs.add(written.getParent());
			}
		}
		return EngineProgress.run(PlatformUI.getWorkbench().getProgressService(), "Importing split modules...",
				monitor -> {
					IWorkspace ws = ResourcesPlugin.getWorkspace();
					for (Path projectDir : projectDirs) {
						importProjectAt(ws, projectDir, monitor);
					}
				});
	}

	/** Imports the project whose {@code .project} sits in {@code dir}, in place; a no-op if it is absent or already in. */
	private static void importProjectAt(IWorkspace ws, Path dir, org.eclipse.core.runtime.IProgressMonitor monitor)
			throws Exception {
		Path dotProject = dir.resolve(".project");
		if (!Files.isRegularFile(dotProject)) {
			return;
		}
		IProjectDescription desc = ws.loadProjectDescription(new org.eclipse.core.runtime.Path(dotProject.toString()));
		desc.setLocationURI(dir.toUri());
		IProject imported = ws.getRoot().getProject(desc.getName());
		if (!imported.exists()) {
			imported.create(desc, monitor);
			imported.open(monitor);
		}
	}

	/**
	 * The framework version the generated modules should depend on: the version of the <b>running</b>
	 * tooling, so a scaffolded project resolves against the same framework build that produced it. Read
	 * authoritatively from the tools bundle's OSGi version (which cannot go stale like a packaged
	 * resource), keeping the resource-derived Maven version only when it agrees with that bundle (so a dev
	 * {@code -SNAPSHOT} suffix is preserved). Falls back to the resource version outside OSGi.
	 */
	private static String toolingFrameworkVersion() {
		String maven = new EModelProjectSpec().getEmodelVersion();
		try {
			org.osgi.framework.Bundle bundle = org.osgi.framework.FrameworkUtil.getBundle(EModelProjectSpec.class);
			if (bundle != null && bundle.getVersion() != null) {
				org.osgi.framework.Version v = bundle.getVersion();
				String numeric = v.getMajor() + "." + v.getMinor() + "." + v.getMicro();
				if (maven != null && maven.replace("-SNAPSHOT", "").equals(numeric)) {
					return maven; // the resource matches the running bundle — trust its exact (maybe -SNAPSHOT) form
				}
				return numeric; // the resource is stale/missing — the bundle's own version is authoritative
			}
		} catch (Throwable notOsgi) {
			// not in an OSGi runtime — use the resource-based version
		}
		return maven;
	}

	/** Reads {@code [groupId, artifactId, emodelVersion]} from the project's pom.xml, any element null if absent. */
	private static String[] readCoordinates(Path root) {
		String[] coords = new String[3];
		Path pom = root.resolve("pom.xml");
		if (!Files.isRegularFile(pom)) {
			return coords;
		}
		try {
			DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
			factory.setNamespaceAware(false);
			Document doc = factory.newDocumentBuilder().parse(pom.toFile());
			Element project = doc.getDocumentElement();
			coords[0] = firstNonBlank(childText(project, "groupId"), parentChildText(project, "groupId"));
			coords[1] = childText(project, "artifactId");
			coords[2] = propertyText(project, "emodelVersion");
		} catch (Exception ignored) {
			// unreadable pom — fall back to defaults
		}
		return coords;
	}

	private static String childText(Element parent, String name) {
		for (org.w3c.dom.Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && name.equals(n.getNodeName())) {
				return ((Element) n).getTextContent().trim();
			}
		}
		return null;
	}

	private static String parentChildText(Element project, String name) {
		for (org.w3c.dom.Node n = project.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && "parent".equals(n.getNodeName())) {
				return childText((Element) n, name);
			}
		}
		return null;
	}

	private static String propertyText(Element project, String name) {
		NodeList props = project.getElementsByTagName("properties");
		if (props.getLength() > 0 && props.item(0) instanceof Element) {
			return childText((Element) props.item(0), name);
		}
		return null;
	}

	/** Whether {@code dir} is an existing directory that contains at least one entry (a leftover to warn about). */
	private static boolean isNonEmptyDir(Path dir) {
		if (!Files.isDirectory(dir)) {
			return false;
		}
		try (java.util.stream.Stream<Path> entries = Files.list(dir)) {
			return entries.findAny().isPresent();
		} catch (Exception e) {
			return false; // unreadable — do not block on it
		}
	}

	private static boolean isSet(String s) {
		return s != null && !s.trim().isEmpty();
	}

	private static String firstNonBlank(String a, String b) {
		return isSet(a) ? a.trim() : b;
	}

	private IProject selectedProject(ExecutionEvent event) {
		Object sel = HandlerUtil.getCurrentSelection(event);
		if (sel instanceof IStructuredSelection) {
			Object first = ((IStructuredSelection) sel).getFirstElement();
			if (first instanceof IResource) {
				return ((IResource) first).getProject();
			}
			if (first instanceof IAdaptable) {
				IResource res = ((IAdaptable) first).getAdapter(IResource.class);
				if (res != null) {
					return res.getProject();
				}
			}
		}
		return null;
	}
}
