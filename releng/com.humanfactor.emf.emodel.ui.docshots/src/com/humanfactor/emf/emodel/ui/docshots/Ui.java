package com.humanfactor.emf.emodel.ui.docshots;

import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;
import org.eclipse.swtbot.swt.finder.waits.Conditions;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;

/** Small steps the captures share. */
final class Ui {

	private Ui() {
	}

	/** Waits for the workspace to build, and for every running job to finish. */
	static void waitForJobs() {
		try {
			Job.getJobManager().join(ResourcesPlugin.FAMILY_AUTO_BUILD, null);
			Job.getJobManager().join(ResourcesPlugin.FAMILY_MANUAL_BUILD, null);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		for (int i = 0; i < 120 && !Job.getJobManager().isIdle(); i++) {
			Capture.pause(250);
		}
		Capture.settle();
	}

	/** Clicks a button of {@code shell}, then waits for the shell to close and the work it started to finish. */
	static void finish(SWTWorkbenchBot bot, SWTBotShell shell, String button) {
		bot.button(button).click();
		bot.waitUntil(Conditions.shellCloses(shell), 120_000);
		waitForJobs();
	}

	/** Shows a view by its ID. */
	static void showView(String id) {
		UIThreadRunnable.syncExec(() -> {
			try {
				PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage().showView(id);
			} catch (PartInitException e) {
				throw new IllegalStateException(e);
			}
		});
		Capture.settle();
	}
}
