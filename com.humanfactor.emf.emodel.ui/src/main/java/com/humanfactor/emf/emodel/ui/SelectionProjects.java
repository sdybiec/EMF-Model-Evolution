package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.ui.handlers.HandlerUtil;

/**
 * Resolves the {@link IProject} a workbench selection targets — the {@code IStructuredSelection -> firstElement
 * -> (IResource | IAdaptable -> IResource) -> getProject()} dance that was copy-pasted into every command
 * handler, the Lineage view, and the wizard base. One home so it can't drift.
 */
public final class SelectionProjects {

	private SelectionProjects() {
	}

	/** The project the command's current selection targets, or {@code null}. */
	public static IProject fromEvent(ExecutionEvent event) {
		return fromSelection(HandlerUtil.getCurrentSelection(event));
	}

	/** The project a selection targets (its first structured element), or {@code null}. */
	public static IProject fromSelection(ISelection selection) {
		return selection instanceof IStructuredSelection
				? fromElement(((IStructuredSelection) selection).getFirstElement()) : null;
	}

	/** The project a single selected element belongs to — directly ({@link IResource}) or adapted, else {@code null}. */
	public static IProject fromElement(Object element) {
		if (element instanceof IResource) {
			return ((IResource) element).getProject();
		}
		if (element instanceof IAdaptable) {
			IResource res = ((IAdaptable) element).getAdapter(IResource.class);
			if (res != null) {
				return res.getProject();
			}
		}
		return null;
	}
}
