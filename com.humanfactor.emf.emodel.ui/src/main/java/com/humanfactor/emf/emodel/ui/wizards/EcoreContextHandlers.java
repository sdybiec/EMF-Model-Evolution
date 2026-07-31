package com.humanfactor.emf.emodel.ui.wizards;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IFile;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

/**
 * Popup-menu handlers on {@code .ecore} files: open an authoring wizard already scoped to the file's
 * project and pre-filled with the selected model, so a developer can act where the schema lives rather
 * than launching a wizard and re-typing the path. The menu contributions in {@code plugin.xml} keep
 * these visible only for a single selected {@code .ecore}.
 */
public final class EcoreContextHandlers {

	private EcoreContextHandlers() {
	}

	private static IFile selectedEcore(ExecutionEvent event) {
		Object sel = HandlerUtil.getCurrentSelection(event);
		if (sel instanceof IStructuredSelection) {
			Object first = ((IStructuredSelection) sel).getFirstElement();
			if (first instanceof IFile && "ecore".equalsIgnoreCase(((IFile) first).getFileExtension())) {
				return (IFile) first;
			}
		}
		return null;
	}

	/** Opens the Adopt (Add EModel Evolution) wizard with the selected {@code .ecore} as its baseline. */
	public static final class AdoptFromEcore extends AbstractHandler {
		@Override
		public Object execute(ExecutionEvent event) {
			IFile ecore = selectedEcore(event);
			if (ecore == null) {
				return null;
			}
			AdoptWizard wizard = new AdoptWizard();
			wizard.init(PlatformUI.getWorkbench(), new StructuredSelection(ecore.getProject()));
			wizard.setInitialEcore(ecore.getProjectRelativePath().toString());
			new WizardDialog(HandlerUtil.getActiveShell(event), wizard).open();
			return null;
		}
	}

	/**
	 * Opens the Adopt wizard <b>pre-selecting Strategy B (re-version)</b> for the selected {@code .ecore}. This is
	 * the escape hatch for a version-free Strategy-A baseline (its nsURI has no version segment): freeze-and-bump
	 * cannot bump it in place, so the developer re-versions it here — the same wizard as Adopt, but defaulted to
	 * reversion. Shown on the menu only for that stuck case (see {@code EModelEcoreTester.reversionableEcore}).
	 */
	public static final class ReversionFromEcore extends AbstractHandler {
		@Override
		public Object execute(ExecutionEvent event) {
			IFile ecore = selectedEcore(event);
			if (ecore == null) {
				return null;
			}
			AdoptWizard wizard = new AdoptWizard();
			wizard.init(PlatformUI.getWorkbench(), new StructuredSelection(ecore.getProject()));
			wizard.setInitialEcore(ecore.getProjectRelativePath().toString());
			wizard.setRecommendReversion(true);
			new WizardDialog(HandlerUtil.getActiveShell(event), wizard).open();
			return null;
		}
	}

	/** Opens the Freeze-and-Bump wizard with the selected {@code .ecore} as its living schema. */
	public static final class FreezeFromEcore extends AbstractHandler {
		@Override
		public Object execute(ExecutionEvent event) {
			IFile ecore = selectedEcore(event);
			if (ecore == null) {
				return null;
			}
			FreezeAndBumpWizard wizard = new FreezeAndBumpWizard();
			wizard.init(PlatformUI.getWorkbench(), new StructuredSelection(ecore.getProject()));
			wizard.setInitialEcore(ecore.getProjectRelativePath().toString());
			new WizardDialog(HandlerUtil.getActiveShell(event), wizard).open();
			return null;
		}
	}
}
