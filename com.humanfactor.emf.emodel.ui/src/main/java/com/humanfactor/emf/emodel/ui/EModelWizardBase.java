package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.wizard.Wizard;
import org.eclipse.ui.INewWizard;
import org.eclipse.ui.IWorkbench;

/**
 * Shared plumbing for the EModel authoring wizards launched on a project: it resolves the selected
 * {@link IProject} into an {@link EModelProjectContext} (root path + settings) so subclasses work
 * against the engines, not resources. Subclasses add pages and implement {@link #performFinish()}.
 */
public abstract class EModelWizardBase extends Wizard implements INewWizard {

	private EModelProjectContext context;

	public void init(IWorkbench workbench, IStructuredSelection selection) {
		IProject project = projectOf(selection);
		if (project != null) {
			try {
				context = EModelProjectContext.of(project);
			} catch (Exception e) {
				context = null;
			}
		}
	}

	protected EModelProjectContext context() {
		return context;
	}

	/** Adds {@code natureId} to the project (which runs the nature's {@code configure()}). */
	protected static void addNature(IProject project, String natureId) throws Exception {
		org.eclipse.core.resources.IProjectDescription desc = project.getDescription();
		if (desc.hasNature(natureId)) {
			return;
		}
		String[] natures = desc.getNatureIds();
		String[] with = new String[natures.length + 1];
		System.arraycopy(natures, 0, with, 0, natures.length);
		with[natures.length] = natureId;
		desc.setNatureIds(with);
		project.setDescription(desc, null);
	}

	/**
	 * A readable message for {@code t}. A {@link CoreException}'s {@code getMessage()} is often a
	 * generic summary (e.g. "Problems encountered while setting project description") whose real cause
	 * lives in its {@link IStatus} children; this flattens those in so the wizard's error line — and not
	 * just the (often empty) Eclipse error log — carries the actual detail.
	 */
	protected static String describe(Throwable t) {
		String base = t.getMessage() != null ? t.getMessage() : t.toString();
		if (t instanceof CoreException) {
			StringBuilder sb = new StringBuilder(base);
			appendStatus(sb, ((CoreException) t).getStatus());
			return sb.toString();
		}
		return base;
	}

	private static void appendStatus(StringBuilder sb, IStatus status) {
		for (IStatus child : status.getChildren()) {
			String message = child.getMessage();
			if (message != null && !message.isEmpty() && sb.indexOf(message) < 0) {
				sb.append(" — ").append(message);
			}
			appendStatus(sb, child);
		}
	}

	private static IProject projectOf(IStructuredSelection selection) {
		if (selection == null || selection.isEmpty()) {
			return null;
		}
		Object first = selection.getFirstElement();
		if (first instanceof IResource) {
			return ((IResource) first).getProject();
		}
		if (first instanceof org.eclipse.core.runtime.IAdaptable) {
			IResource res = ((org.eclipse.core.runtime.IAdaptable) first).getAdapter(IResource.class);
			if (res != null) {
				return res.getProject();
			}
		}
		return null;
	}
}
