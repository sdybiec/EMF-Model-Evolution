package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IMarkerResolution2;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;

/** Opens an EModel wizard (New Migrator / Adopt) with the marker's project selected. */
class OpenWizardResolution implements IMarkerResolution2 {

	enum Kind {
		MIGRATOR, ADOPT
	}

	private final String label;
	private final Kind kind;

	OpenWizardResolution(String label, Kind kind) {
		this.label = label;
		this.kind = kind;
	}

	public String getLabel() {
		return label;
	}

	public String getDescription() {
		return label;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		IWorkbench workbench = PlatformUI.getWorkbench();
		Shell shell = workbench.getActiveWorkbenchWindow().getShell();
		EModelWizardBase wizard = (kind == Kind.MIGRATOR) ? new NewMigratorWizard() : new AdoptWizard();
		wizard.init(workbench, new StructuredSelection(project));
		new WizardDialog(shell, wizard).open();
	}
}

/** Opens the step's copier (from the marker's copier-path attribute) in an editor. */
class OpenCopierResolution implements IMarkerResolution2 {

	public String getLabel() {
		return "Open the copier";
	}

	public String getDescription() {
		return "Open the step's copier to fill in its migration hooks.";
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		String relative = marker.getAttribute(EModelBuilder.ATTR_COPIER_PATH, null);
		if (relative == null) {
			return;
		}
		IFile file = marker.getResource().getProject().getFile(relative);
		if (!file.exists()) {
			MessageDialog.openInformation(shell(), "EModel", "Copier not found: " + relative);
			return;
		}
		try {
			IWorkbenchPage page = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage();
			IDE.openEditor(page, file);
		} catch (Exception e) {
			MessageDialog.openError(shell(), "EModel", "Could not open the copier: " + e.getMessage());
		}
	}

	private static Shell shell() {
		return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
	}
}

/** Explains a lineage-integrity violation in a dialog. */
class ExplainResolution implements IMarkerResolution2 {

	public String getLabel() {
		return "Explain this integrity violation";
	}

	public String getDescription() {
		return "Show the details of the lineage-integrity violation.";
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		String message = marker.getAttribute(IMarker.MESSAGE, "(no detail)");
		Shell shell = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
		MessageDialog.openInformation(shell, "EModel lineage integrity", message);
	}
}
