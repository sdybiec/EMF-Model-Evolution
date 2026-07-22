package com.humanfactor.emf.emodel.ui.commands;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.osgi.util.NLS;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.emodel.ui.Messages;

/**
 * Command handler for <b>Generate Migration Tests</b>: scaffolds a delta-driven functional round-trip
 * test (plus a sample source-version fixture) for every lineage step of the selected EModel project
 * that lacks one, delegating to {@link MigrationTestGeneratorUI}. Already-tested steps are skipped, so
 * it is safe to re-run after each add-version. The per-step {@code missing-test} builder marker offers
 * the same generation as a quick-fix.
 */
public class GenerateMigrationTestHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) throws ExecutionException {
		IProject project = selectedProject(event);
		if (project == null) {
			return null;
		}
		try {
			List<Path> written = MigrationTestGeneratorUI.generateMissing(project);
			String message = written.isEmpty()
					? Messages.gen_info_noMissingTests
					: NLS.bind(Messages.gen_info_testsGenerated, written.size());
			MessageDialog.openInformation(shell(), Messages.dialogTitle, message);
		} catch (Exception e) {
			com.humanfactor.emf.emodel.ui.EModelStatus.error(
					"Generate Migration Tests failed: " + com.humanfactor.emf.emodel.ui.EModelStatus.describe(e), e);
		}
		return null;
	}

	private static org.eclipse.swt.widgets.Shell shell() {
		return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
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
