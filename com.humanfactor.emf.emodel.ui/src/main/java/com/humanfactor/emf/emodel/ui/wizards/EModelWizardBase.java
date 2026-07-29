package com.humanfactor.emf.emodel.ui.wizards;

import org.eclipse.core.resources.IProject;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.wizard.Wizard;
import org.eclipse.ui.INewWizard;
import org.eclipse.ui.IWorkbench;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.SelectionProjects;

/**
 * Shared plumbing for the EModel authoring wizards launched on a project: it resolves the selected
 * {@link IProject} into an {@link EModelProjectContext} (root path + settings) so subclasses work
 * against the engines, not resources. Subclasses add pages and implement {@link #performFinish()}.
 */
public abstract class EModelWizardBase extends Wizard implements INewWizard {

	private EModelProjectContext context;

	public void init(IWorkbench workbench, IStructuredSelection selection) {
		IProject project = SelectionProjects.fromSelection(selection);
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

}
