package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * Command handler for <b>Generate Runtime Adapter</b>: writes {@code <Model>Upgrade} +
 * {@code <Model>BatchUpgradeConfigurer} for the selected EModel project, threading the Strategy-B
 * {@code legacyNsUri} bridge from {@code .settings}. Delegates to {@link RuntimeAdapterGenerator},
 * which the Lineage view's action shares.
 */
public class GenerateRuntimeAdapterHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		final IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}
		try {
			// Snapshot the project the generation actually writes into (the dedicated .runtime plug-in for a
			// native-PDE split, the migration module otherwise), so the work is batched into one workspace change
			// and registered as a single undoable operation — otherwise Ctrl+Z would fall through to the previous
			// command (e.g. the Freeze and Bump), reverting its files while leaving the adapter behind and the
			// project full of errors.
			IProject target = RuntimeAdapterGenerator.prepareTargetProject(project);
			Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), target,
					Messages.progress_generateRuntimeAdapter, Messages.progress_generateRuntimeAdapter,
					monitor -> RuntimeAdapterGenerator.generate(project));
			if (t != null && !(t instanceof InterruptedException)) {
				EModelStatus.error("Generate Runtime Adapter failed: " + EModelStatus.describe(t), t);
			}
		} catch (Exception e) {
			// Show it — an ExecutionException out of a handler is only logged.
			EModelStatus.error("Generate Runtime Adapter failed: " + EModelStatus.describe(e), e);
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
