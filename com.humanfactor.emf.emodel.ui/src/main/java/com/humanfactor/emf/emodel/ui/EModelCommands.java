package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.commands.Command;
import org.eclipse.core.commands.ParameterizedCommand;
import org.eclipse.core.expressions.EvaluationContext;
import org.eclipse.core.expressions.IEvaluationContext;
import org.eclipse.core.resources.IProject;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.ui.ISources;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.handlers.IHandlerService;

/**
 * Runs a Cambium command against a specific project, reusing that command's registered handler rather than
 * duplicating its logic. Used where an action needs to fire outside its usual selection context — the
 * Lineage view's menu (which targets the view's project) and a marker quick-fix (which targets the marker's
 * project) — so there stays one implementation per action.
 */
public final class EModelCommands {

	private EModelCommands() {
	}

	/**
	 * Execute {@code commandId} as if {@code project} were the current selection, so the command's handler
	 * (which resolves its target from the selection) acts on that project.
	 */
	public static void runOnProject(IProject project, String commandId) throws Exception {
		IHandlerService handlers = PlatformUI.getWorkbench().getService(IHandlerService.class);
		ICommandService commands = PlatformUI.getWorkbench().getService(ICommandService.class);
		Command command = commands.getCommand(commandId);
		IEvaluationContext context = new EvaluationContext(handlers.createContextSnapshot(true), project);
		StructuredSelection selection = new StructuredSelection(project);
		context.addVariable(ISources.ACTIVE_CURRENT_SELECTION_NAME, selection);
		context.addVariable(ISources.ACTIVE_MENU_SELECTION_NAME, selection);
		handlers.executeCommandInContext(new ParameterizedCommand(command, null), null, context);
	}
}
