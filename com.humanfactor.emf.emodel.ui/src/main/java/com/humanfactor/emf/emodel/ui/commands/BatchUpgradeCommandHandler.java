package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.handlers.HandlerUtil;

import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.SelectionProjects;

/**
 * Command handler for <b>Batch Upgrade</b> — the standalone (Quick Access / menu) entry point to the same
 * action the Lineage view hosts. Resolves the selected EModel project and delegates to {@link BatchUpgradeUI}.
 */
public class BatchUpgradeCommandHandler extends AbstractHandler {

	public Object execute(ExecutionEvent event) {
		Shell shell = HandlerUtil.getActiveShell(event);
		IProject project = SelectionProjects.fromEvent(event);
		if (project == null) {
			MessageDialog.openInformation(shell, Messages.dialogTitle, Messages.validate_selectEModelProject);
			return null;
		}
		BatchUpgradeUI.run(shell, project);
		return null;
	}
}
