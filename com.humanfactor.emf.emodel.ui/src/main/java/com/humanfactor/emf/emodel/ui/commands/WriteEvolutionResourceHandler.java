package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.tools.EModelSettings;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;

/**
 * Command handler for <b>Write Evolution Resource</b>: re-emits a portable {@code <model>.evolution}
 * snapshot for the selected EModel project by launching {@code WriteEvolutionCli} on the project's
 * runtime classpath (see {@link WriteEvolutionLauncher}). The facade FQN and the output path are
 * derived from the project's {@code .settings}. Run it after add-version / freeze-and-bump so a
 * committed snapshot stays current for read-mode; the builder's {@code evolution-resource} check
 * flags a stale one.
 */
public class WriteEvolutionResourceHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			EModelSettings s = ctx.settings();
			String model = s.get(EModelSettings.MODEL_NAME);
			String base = s.get(EModelSettings.BASE_PACKAGE);
			if (model == null || base == null) {
				throw new IllegalStateException("Project has no EModel settings — adopt or create it first.");
			}
			String facadeFqn = base + ".runtime." + model + "Upgrade";
			String fileBase = ctx.setting(EModelSettings.MODEL_FILE_BASE_NAME, model.toLowerCase());
			// Write the .evolution at the project's own resource root (derived from the model folder), so
			// a standard EMF/PDE plug-in gets it at its bundle root rather than a Maven src/main/resources.
			String resourceDir = com.humanfactor.emf.tools.ProjectLayout.resolveResourceDirectory(
					ctx.setting(EModelSettings.MODEL_DIRECTORY, "src/main/resources/model"));
			String outputRel = (resourceDir.isEmpty() ? "" : resourceDir + "/") + fileBase + ".evolution";
			WriteEvolutionLauncher.launch(project, facadeFqn, outputRel);
		} catch (Exception e) {
			throw new ExecutionException("Write evolution resource failed: " + e.getMessage(), e);
		}
		return null;
	}

	private IProject selectedProject(ExecutionEvent event) {
		Object sel = HandlerUtil.getCurrentSelection(event);
		if (sel instanceof IStructuredSelection) {
			Object first = ((IStructuredSelection) sel).getFirstElement();
			if (first instanceof IResource) {
				return ((IResource) first).getProject();
			}
			if (first instanceof org.eclipse.core.runtime.IAdaptable) {
				IResource res = ((org.eclipse.core.runtime.IAdaptable) first).getAdapter(IResource.class);
				if (res != null) {
					return res.getProject();
				}
			}
		}
		return null;
	}
}
