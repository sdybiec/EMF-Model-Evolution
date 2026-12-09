package com.humanfactor.emf.emodel.ui.docshots;

import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;
import org.eclipse.swtbot.eclipse.finder.widgets.SWTBotView;
import org.eclipse.ui.PlatformUI;

/** Puts the workbench in the state every capture starts from. */
final class Workbench {

	private Workbench() {
	}

	/** Closes the Welcome page, maximizes the window, and opens the Package Explorer, as a developer's workbench. */
	static void prepare(SWTWorkbenchBot bot) {
		for (SWTBotView view : bot.views()) {
			if ("Welcome".equals(view.getTitle())) {
				view.close();
			}
		}
		UIThreadRunnable.syncExec(() -> {
			Shell shell = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
			// Xvfb runs no window manager, so "maximized" means nothing: size the window to the screen.
			shell.setBounds(Display.getDefault().getBounds());
		});
		bot.resetActivePerspective();
		bot.perspectiveById("org.eclipse.jdt.ui.JavaPerspective").activate();
		Capture.settle();
	}
}
