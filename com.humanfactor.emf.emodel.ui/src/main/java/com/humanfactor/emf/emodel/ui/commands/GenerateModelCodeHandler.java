package com.humanfactor.emf.emodel.ui.commands;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.URI;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.tools.GenmodelDiscovery;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.codegen.ModelCodeGenerator;

/**
 * Command handler for <b>Cambium: Generate Model Code</b> — the in-IDE / native-PDE equivalent of {@code
 * mvn emodel:generate-all}. It finds the selected EModel project's {@code .genmodel}s (the living tip and,
 * for a split, the sibling legacy project's frozen versions) via {@link GenmodelDiscovery} and runs EMF's
 * model-code generator on each ({@link ModelCodeGenerator}), so a <b>native PDE</b> project — which has no
 * pom to run the Maven codegen goal — can regenerate its Java from the genmodels with one action. Output
 * lands in each genmodel's own {@code modelDirectory} (resolved against the workspace); JMerge preserves
 * {@code @generated NOT} hand edits.
 */
public class GenerateModelCodeHandler extends AbstractHandler {

	private static final String TITLE = "Cambium: Generate Model Code";

	public Object execute(ExecutionEvent event) {
		Shell shell = HandlerUtil.getActiveShell(event);
		IProject project = selectedProject(event);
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

		List<Path> genmodels;
		try {
			genmodels = GenmodelDiscovery.findGenmodels(ctx.root(), ctx.settings());
		} catch (Exception e) {
			MessageDialog.openError(shell, TITLE, "Could not scan for genmodels: " + e.getMessage());
			return null;
		}
		if (genmodels.isEmpty()) {
			MessageDialog.openInformation(shell, TITLE, "No .genmodel files were found under '" + project.getName()
					+ "'. Generate Model Code needs a genmodel (a generated model); a dynamic (.ecore-only) model "
					+ "has nothing to generate.");
			return null;
		}

		final List<String> errors = new ArrayList<String>();
		final int[] generated = { 0 };
		Throwable failure = EngineProgress.run(PlatformUI.getWorkbench().getProgressService(),
				"Generating model code...", monitor -> {
					monitor.beginTask("Generating model code", genmodels.size() + 1);
					for (Path genmodel : genmodels) {
						monitor.subTask(genmodel.getFileName().toString());
						Diagnostic diagnostic = ModelCodeGenerator.generate(toURI(genmodel));
						if (diagnostic.getSeverity() == Diagnostic.ERROR) {
							errors.add(genmodel.getFileName() + ": " + ModelCodeGenerator.format(diagnostic));
						} else {
							generated[0]++;
						}
						monitor.worked(1);
					}
					// Bring the freshly-written .java into the workspace.
					project.getWorkspace().getRoot().refreshLocal(IResource.DEPTH_INFINITE, monitor);
					monitor.worked(1);
				});

		if (failure != null) {
			MessageDialog.openError(shell, TITLE, "Generate Model Code failed: " + failure.getMessage());
			return null;
		}
		if (!errors.isEmpty()) {
			MessageDialog.openError(shell, TITLE, "Generated " + generated[0] + " of " + genmodels.size()
					+ " genmodel(s); the following failed:\n\n" + String.join("\n\n", errors));
		} else {
			MessageDialog.openInformation(shell, TITLE, "Generated model code from " + generated[0]
					+ " genmodel(s). JMerge preserved any @generated NOT hand edits.");
		}
		return null;
	}

	/** A {@code platform:/resource} URI for a workspace file (so output lands in the workspace), else a file URI. */
	private static URI toURI(Path path) {
		IFile file = ResourcesPlugin.getWorkspace().getRoot()
				.getFileForLocation(new org.eclipse.core.runtime.Path(path.toString()));
		if (file != null && file.exists()) {
			return URI.createPlatformResourceURI(file.getFullPath().toString(), true);
		}
		return URI.createFileURI(path.toString());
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
