package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.tools.render.BundleLayout;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.Lineage.Kind;
import com.humanfactor.emf.tools.model.LineageImporter;
import com.humanfactor.emf.tools.render.ProjectReconcile;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.SelectionProjects;

/**
 * Command handler for <b>Cambium: Reconcile Project</b> — the in-IDE counterpart to {@code mvn emodel:reconcile}.
 * It projects the framework-managed surface of the selected EModel project ({@code plugin.xml}, {@code
 * META-INF/MANIFEST.MF}, {@code build.properties}) from the canonical model and reports the drift, then applies
 * it on confirmation. The plan/apply split is a preview: the handler first computes the {@link ProjectReconcile}
 * read-only (writing nothing), shows what would change, and only writes when the user confirms — so a reconcile
 * is never a surprise. The apply is registered as an undoable operation, so Edit &gt; Undo reverts it.
 *
 * <p>Like the mojo, the manifest and {@code build.properties} content is spec-level knowledge a {@code
 * plugin.xml} does not carry, so the handler rebuilds the {@link EModelProjectSpec} from the project's {@code
 * .settings} (model identity), its packaging (native PDE vs Maven/Tycho), and its living tip's kind — reading
 * whether the tip is generated straight from the lineage reconstructed out of the {@code plugin.xml}, so the
 * living manifest exports its generated package only when there is one. A split reconciles all three sibling
 * bundles; a single project reconciles its one bundle.
 */
public class ReconcileProjectHandler extends AbstractHandler {

	private static final String TITLE = "Cambium: Reconcile Project";

	public Object execute(ExecutionEvent event) {
		Shell shell = HandlerUtil.getActiveShell(event);
		IProject project = SelectionProjects.fromEvent(event);
		if (project == null) {
			return null;
		}

		EModelProjectContext ctx;
		try {
			ctx = EModelProjectContext.of(project);
		} catch (Exception e) {
			MessageDialog.openError(shell, TITLE, "Could not read '" + project.getName() + "': " + e.getMessage());
			return null;
		}

		boolean split = ctx.isSplit();
		PackagingStyle packaging = ctx.isNativePde() ? PackagingStyle.PDE : PackagingStyle.MAVEN;
		BundleLayout layout = BundleLayout.of(packaging);

		// Resolve the module root(s). A split reconciles the living project plus its legacy/migration siblings.
		final Path livingRoot;
		final Path legacyRoot;
		final Path migrationRoot;
		final Path singleRoot;
		if (split) {
			IProject legacyP = ctx.legacyProject();
			IProject migrationP = ctx.migrationProject();
			if (location(legacyP) == null || location(migrationP) == null) {
				MessageDialog.openInformation(shell, TITLE, "This is a split project, but its legacy/migration "
						+ "sibling projects are not both open in the workspace. Import them (or run mvn "
						+ "emodel:reconcile on the reactor) so the whole split can be reconciled together.");
				return null;
			}
			livingRoot = ctx.root();
			legacyRoot = location(legacyP);
			migrationRoot = location(migrationP);
			singleRoot = null;
		} else {
			livingRoot = null;
			legacyRoot = null;
			migrationRoot = null;
			singleRoot = ctx.root();
		}

		// Read whether the living tip is generated straight from the lineage reconstructed out of the plugin.xml
		// (the framework's own definition), so the living manifest exports its tip package only when generated.
		// This first reconstruction also surfaces a project with no reconcilable registrations up front.
		boolean generated;
		try {
			Lineage lineage = split
					? LineageImporter.fromSplit(layout.pluginXml(livingRoot), layout.pluginXml(legacyRoot),
							layout.pluginXml(migrationRoot))
					: LineageImporter.fromSingleProject(layout.pluginXml(singleRoot));
			generated = lineage.livingVersion() != null && lineage.livingVersion().kind() == Kind.GENERATED;
		} catch (Exception e) {
			MessageDialog.openError(shell, TITLE, "Could not read the model from '" + project.getName()
					+ "': " + e.getMessage() + "\n\nReconcile needs the framework registrations in plugin.xml "
					+ "(a generated_package / dynamic_package) to reconstruct the model.");
			return null;
		}

		final EModelProjectSpec spec = buildSpec(ctx, project, packaging, split, generated);

		// Plan (read-only): compute what a reconcile would change without touching disk.
		final AtomicReference<ProjectReconcile> planRef = new AtomicReference<ProjectReconcile>();
		Throwable planFailure = EngineProgress.run(progressService(), "Planning reconcile...", monitor -> {
			planRef.set(split
					? ProjectReconcile.forSplit(spec, livingRoot, legacyRoot, migrationRoot)
					: ProjectReconcile.forSingleProject(spec, singleRoot));
		});
		if (planFailure != null) {
			MessageDialog.openError(shell, TITLE, "Reconcile planning failed: " + planFailure.getMessage());
			return null;
		}
		final ProjectReconcile plan = planRef.get();
		if (plan.isClean()) {
			MessageDialog.openInformation(shell, TITLE, "Clean — every managed artifact (plugin.xml, MANIFEST.MF, "
					+ "build.properties) is already canonical and consistent with the model.");
			return null;
		}

		// Preview + confirm: nothing is written until the user says so.
		boolean apply = MessageDialog.openConfirm(shell, TITLE,
				"Reconcile would update the following:\n\n" + plan.render() + "\nApply these changes?");
		if (!apply) {
			return null;
		}

		// Apply (undoable): write the reconciled content, then bring it into the workspace.
		final int[] count = { 0 };
		Throwable applyFailure = EngineProgress.runUndoable(progressService(), project, "Applying reconcile...",
				"Reconcile Project", monitor -> {
					List<Path> written = plan.apply();
					count[0] = written.size();
					project.getWorkspace().getRoot().refreshLocal(IResource.DEPTH_INFINITE, monitor);
				});
		if (applyFailure != null) {
			MessageDialog.openError(shell, TITLE, "Reconcile failed: " + applyFailure.getMessage());
			return null;
		}
		MessageDialog.openInformation(shell, TITLE, "Reconciled " + count[0] + " file(s). Edit > Undo reverts the change.");
		return null;
	}

	/**
	 * Rebuilds the {@link EModelProjectSpec} the reconcile needs from the project: model identity from {@code
	 * .settings}, packaging + split from the layout, generated-ness from the lineage. The bundle symbolic names
	 * the manifest reconcile derives must match the real sibling projects, so a native-PDE split keys off the
	 * living project's own name (the dotted convention {@code <living>.legacy} / {@code .migration}) while a
	 * Maven/Tycho split keys off the reactor artifactId ({@code <id>-model} / {@code -legacy} / {@code -migration}).
	 */
	private static EModelProjectSpec buildSpec(EModelProjectContext ctx, IProject project, PackagingStyle packaging,
			boolean split, boolean generated) {
		EModelSettings s = ctx.settings();
		EModelProjectSpec spec = new EModelProjectSpec()
				.setModelName(s.get(EModelSettings.MODEL_NAME))
				.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
				.setNsUriBase(s.get(EModelSettings.NS_URI_BASE))
				.setHost(ctx.host())
				.setModelFileBaseName(ctx.modelFileBaseName())
				.setGenerated(generated)
				.setSplit(split)
				.setPackaging(packaging);
		String livingName = project.getName();
		if (packaging == PackagingStyle.PDE) {
			// Native PDE: bundle names track the living project's own name (livingBsn.legacy / .migration).
			spec.setLivingProjectName(livingName).setArtifactId(livingName);
		} else {
			// Maven/Tycho: bundle names track the reactor artifactId (<id>-model / -legacy / -migration). The
			// living module is <id>-model, so recover <id> from the recorded reactor name or by stripping -model.
			String base = s.get(EModelSettings.PROJECT_NAME);
			if (base == null || base.trim().isEmpty()) {
				base = livingName.endsWith("-model")
						? livingName.substring(0, livingName.length() - "-model".length())
						: livingName;
			}
			spec.setArtifactId(base);
		}
		return spec;
	}

	private static Path location(IProject project) {
		return project == null || project.getLocation() == null
				? null : new File(project.getLocation().toOSString()).toPath();
	}

	private static org.eclipse.jface.operation.IRunnableContext progressService() {
		return PlatformUI.getWorkbench().getProgressService();
	}
}
