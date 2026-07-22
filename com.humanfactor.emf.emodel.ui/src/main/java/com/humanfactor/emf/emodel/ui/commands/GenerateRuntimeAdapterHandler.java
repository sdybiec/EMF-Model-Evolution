package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.handlers.HandlerUtil;

/**
 * Command handler for <b>Generate Runtime Adapter</b>: writes {@code <Model>Upgrade} +
 * {@code <Model>BatchUpgradeConfigurer} for the selected EModel project, threading the Strategy-B
 * {@code legacyNsUri} bridge from {@code .settings}. Delegates to {@link RuntimeAdapterGenerator},
 * which the Lineage view's action shares.
 */
public class GenerateRuntimeAdapterHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}
		try {
			RuntimeAdapterGenerator.generate(project);
		} catch (Exception e) {
			// Show it — an ExecutionException out of a handler is only logged.
			com.humanfactor.emf.emodel.ui.EModelStatus.error(
					"Generate Runtime Adapter failed: " + com.humanfactor.emf.emodel.ui.EModelStatus.describe(e), e);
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
