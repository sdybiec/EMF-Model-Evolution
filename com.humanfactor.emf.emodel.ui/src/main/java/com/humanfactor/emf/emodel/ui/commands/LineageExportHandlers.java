package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.SelectionProjects;

/**
 * Command handlers for the lineage <b>exports</b> — the standalone (Quick Access / menu) entry points to the
 * same actions the Lineage view hosts. Each resolves the selected EModel project and delegates to
 * {@link LineageExportUI}.
 */
public final class LineageExportHandlers {

	private LineageExportHandlers() {
	}

	private static IProject project(ExecutionEvent event) {
		IProject project = SelectionProjects.fromEvent(event);
		if (project == null) {
			MessageDialog.openInformation(HandlerUtil.getActiveShell(event), Messages.dialogTitle,
					Messages.validate_selectEModelProject);
		}
		return project;
	}

	private static org.eclipse.ui.IWorkbenchPage page(ExecutionEvent event) {
		IWorkbenchWindow window = HandlerUtil.getActiveWorkbenchWindow(event);
		return window == null ? null : window.getActivePage();
	}

	/** Export the selected project's lineage as a Mermaid document. */
	public static class ExportMermaid extends AbstractHandler {
		public Object execute(ExecutionEvent event) {
			IProject project = project(event);
			if (project != null) {
				LineageExportUI.exportMermaid(page(event), project);
			}
			return null;
		}
	}

	/** Export the selected project's lineage as an SVG. */
	public static class ExportSvg extends AbstractHandler {
		public Object execute(ExecutionEvent event) {
			IProject project = project(event);
			if (project != null) {
				LineageExportUI.exportSvg(page(event), project);
			}
			return null;
		}
	}
}
