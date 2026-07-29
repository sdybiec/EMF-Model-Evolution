package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.tools.EModelSettings;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;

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
		Shell shell = HandlerUtil.getActiveShell(event);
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
				MessageDialog.openError(shell, "Cambium: Write Evolution",
						"'" + project.getName() + "' has no EModel settings — adopt or create it first.");
				return null;
			}
			// The facade lives in the split's dedicated runtime project (under that project's own package for a
			// native-PDE split), not necessarily this model project — resolve where it is + how it's named.
			RuntimeAdapterGenerator.RuntimeCoordinates coords = RuntimeAdapterGenerator.coordinates(project);
			String facadeFqn = coords.facadeFqn();
			IProject classpathProject = coords.classpathProject;

			// Preflight (the common, preventable failure): the CLI loads the generated <Model>Upgrade facade
			// off the runtime classpath. If it hasn't been generated, catch it here — with a
			// "Generate it now?" offer — instead of launching a JVM that fails with a console-only message.
			if (JdtTypeCheck.missing(classpathProject, facadeFqn)) {
				if (MessageDialog.openQuestion(shell, "Cambium: Write Evolution",
						"The runtime facade\n    " + facadeFqn + "\nhas not been generated, so Write Evolution "
								+ "cannot run yet.\n\nGenerate the runtime adapter now? (You will then need to build "
								+ "the project before running Write Evolution.)")) {
					RuntimeAdapterGenerator.generate(project);
					MessageDialog.openInformation(shell, "Cambium: Write Evolution",
							"Generated the runtime adapter (" + facadeFqn + ").\n\nBuild the project (it builds "
									+ "automatically if Build Automatically is on), then run Write Evolution again.");
				}
				return null;
			}

			// The .evolution belongs at THIS (the model) project's resource root — one shared derivation
			// (EModelProjectContext), so it stays put even when the facade runs off the runtime project's classpath.
			WriteEvolutionLauncher.launch(classpathProject, facadeFqn, ctx.evolutionResourceFile());
		} catch (Exception e) {
			// Show it — a handler that throws ExecutionException is only logged, so the command would
			// otherwise look like it did nothing.
			EModelStatus.error("Write Evolution failed: " + EModelStatus.describe(e), e);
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
