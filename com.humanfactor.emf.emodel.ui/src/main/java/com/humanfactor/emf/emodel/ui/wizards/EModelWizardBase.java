package com.humanfactor.emf.emodel.ui.wizards;

import org.eclipse.core.resources.IProject;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.wizard.Wizard;
import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.osgi.util.NLS;
import org.eclipse.ui.INewWizard;
import org.eclipse.ui.IWorkbench;

import com.humanfactor.emf.tools.project.EModelSettings;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;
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

	/**
	 * The engine-run + outcome half of {@code performFinish()}, shared by every authoring wizard: run
	 * {@code work} under an undoable progress dialog on {@code undoTarget} (snapshotting it for Undo), then
	 * translate the result — user-cancel or failure returns {@code false} (a failure is logged and shown on
	 * {@code page} via {@code errorKey}); success returns {@code true}. The caller reads its widgets on the UI
	 * thread first, builds {@code work}, and adds any wizard-specific post-check after a {@code true} return.
	 * No precondition on the project's settings — the Adopt wizard, which creates them, calls this directly.
	 */
	protected boolean runOutcome(WizardPage page, IProject undoTarget, String taskName, String undoLabel,
			String errorKey, EngineProgress.Work work) {
		Throwable t = EngineProgress.runUndoable(getContainer(), undoTarget, taskName, undoLabel, work);
		if (t instanceof InterruptedException) {
			return false;
		}
		if (t != null) {
			String message = NLS.bind(errorKey, EModelStatus.describe(t));
			EModelStatus.log(message, t);
			page.setErrorMessage(message);
			return false;
		}
		return true;
	}

	/**
	 * The full {@code performFinish()} spine for an authoring wizard run on an <em>existing</em> EModel
	 * project: guard that the project resolved and already carries model settings (else show
	 * {@code error_noSettings} on {@code page}), then {@link #runOutcome}. Undo is snapshotted against
	 * {@code undoTarget} — the project the files actually land in, which on an Option-B split is a sibling
	 * migration project rather than {@link #context()}'s own.
	 */
	protected boolean runFinish(WizardPage page, IProject undoTarget, String taskName, String undoLabel,
			String errorKey, EngineProgress.Work work) {
		if (context() == null) {
			return false;
		}
		if (context().setting(EModelSettings.MODEL_NAME, "").isEmpty()) {
			page.setErrorMessage(Messages.error_noSettings);
			return false;
		}
		return runOutcome(page, undoTarget, taskName, undoLabel, errorKey, work);
	}

	/** {@link #runFinish} with the undo target defaulting to this wizard's own project. */
	protected boolean runFinish(WizardPage page, String taskName, String undoLabel, String errorKey,
			EngineProgress.Work work) {
		if (context() == null) {
			return false;
		}
		return runFinish(page, context().project(), taskName, undoLabel, errorKey, work);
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
