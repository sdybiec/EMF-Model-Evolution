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

	/**
	 * Clicks a button of {@code shell}, then waits for the shell to close and the work it started to finish. Ends
	 * a clip being recorded once the shell has closed.
	 */
	static void finish(SWTWorkbenchBot bot, SWTBotShell shell, String button) {
		bot.button(button).click();
		bot.waitUntil(Conditions.shellCloses(shell), 120_000);
		Capture.pause(1500); // the result appearing, in a clip
		Capture.stop(); // background work (m2e downloads, builds) is not worth watching
		waitForJobs();
	}

	/**
	 * Grows a dialog to the size its content asks for, within the screen, so no text is cut off in a capture. A
	 * wizard opens at the size of its first page; a later, taller page would otherwise be clipped.
	 */
	static void fit(SWTBotShell shell) {
		UIThreadRunnable.syncExec(() -> {
			org.eclipse.swt.widgets.Shell s = shell.widget;
			org.eclipse.swt.graphics.Rectangle screen = s.getDisplay().getBounds();
			org.eclipse.swt.graphics.Point want = s.computeSize(Math.max(s.getSize().x, 720), org.eclipse.swt.SWT.DEFAULT);
			int w = Math.min(want.x, screen.width - 40);
			int h = Math.min(Math.max(want.y, s.getSize().y), screen.height - 40);
			s.setBounds((screen.width - w) / 2, (screen.height - h) / 2, w, h);
			s.layout(true, true);
		});
		Capture.settle();
	}

	/**
	 * The Package Explorer's item for a project. Its label carries the decorator's suffix (the model's version),
	 * so it is found by the start of its text; waits until the item appears.
	 */
	static org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem project(SWTWorkbenchBot bot, String name) {
		org.eclipse.swtbot.eclipse.finder.widgets.SWTBotView explorer = bot.viewByPartName("Package Explorer");
		explorer.show();
		org.eclipse.swtbot.swt.finder.widgets.SWTBotTree tree = explorer.bot().tree();
		bot.waitUntil(new org.eclipse.swtbot.swt.finder.waits.DefaultCondition() {
			public boolean test() {
				return find(tree, name) != null;
			}

			public String getFailureMessage() {
				return "No project " + name + " in the Package Explorer";
			}
		}, 60_000);
		return find(tree, name);
	}

	private static org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem find(
			org.eclipse.swtbot.swt.finder.widgets.SWTBotTree tree, String name) {
		for (org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem item : tree.getAllItems()) {
			String text = item.getText();
			if (text.equals(name) || text.startsWith(name + " ")) {
				return item;
			}
		}
		return null;
	}

	/** Prints the workspace's problem markers to the build log, so a capture that shows errors can be explained. */
	static void printProblems() {
		try {
			for (org.eclipse.core.resources.IMarker m : org.eclipse.core.resources.ResourcesPlugin.getWorkspace().getRoot()
					.findMarkers(org.eclipse.core.resources.IMarker.PROBLEM, true, org.eclipse.core.resources.IResource.DEPTH_INFINITE)) {
				System.out.println("[docshots] problem " + m.getAttribute(org.eclipse.core.resources.IMarker.SEVERITY, -1) + " "
						+ m.getType() + " " + m.getResource().getFullPath() + ": " + m.getAttribute(org.eclipse.core.resources.IMarker.MESSAGE, ""));
			}
		} catch (org.eclipse.core.runtime.CoreException e) {
			throw new IllegalStateException(e);
		}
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
