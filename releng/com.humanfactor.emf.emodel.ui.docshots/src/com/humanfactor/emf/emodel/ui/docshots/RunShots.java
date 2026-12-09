package com.humanfactor.emf.emodel.ui.docshots;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.runtime.CoreException;

import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.eclipse.finder.widgets.SWTBotView;
import org.eclipse.swtbot.swt.finder.junit.SWTBotJunit4ClassRunner;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

/**
 * Running and upgrading: Batch Upgrade on a folder of 1.0.0 instance files, the upgraded file, and the Cambium
 * preference and project property pages. Works on the project {@link EvolveShots} left at 1.1.0.
 */
@RunWith(SWTBotJunit4ClassRunner.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class RunShots {

	private static SWTWorkbenchBot bot;

	@BeforeClass
	public static void workbench() {
		bot = new SWTWorkbenchBot();
		Workbench.prepare(bot);
		Projects.ensureOrders(bot);
	}

	@Test
	public void a_batchUpgrade() throws CoreException {
		IFolder in = Projects.project(Projects.ORDERS).getFolder("instances");
		if (!in.exists()) {
			in.create(true, true, null);
		}
		instance(in.getFile("spring.model"), "Spring catalogue");
		instance(in.getFile("autumn.model"), "Autumn catalogue");
		Ui.waitForJobs();

		SWTBotView lineage = EvolveShots.lineage(bot);
		Capture.start("run-batch-upgrade");
		lineage.toolbarButton("Batch-upgrade instances").click();
		SWTBotShell dialog = bot.shell("Batch-upgrade instances");
		dialog.activate();
		bot.textWithLabel("Input folder (project-relative)").setText("instances");
		bot.textWithLabel("Output folder (project-relative)").setText("upgraded");
		Capture.shell("batch-upgrade-dialog", dialog.widget);
		bot.button("OK").click();
		bot.waitUntil(org.eclipse.swtbot.swt.finder.waits.Conditions.shellCloses(dialog), 60_000);
		Ui.waitForLaunches();
		Ui.showView("org.eclipse.ui.console.ConsoleView");
		Capture.pause(1500);
		Capture.stop();
		Capture.screen("batch-upgrade-console");
	}

	@Test
	public void b_theUpgradedFile() {
		IFile upgraded = Projects.project(Projects.ORDERS).getFile("upgraded/spring.model");
		// The launch refreshes its output when it ends, on the UI thread; wait for the workspace to have it.
		bot.waitUntil(new org.eclipse.swtbot.swt.finder.waits.DefaultCondition() {
			public boolean test() {
				return upgraded.exists();
			}

			public String getFailureMessage() {
				return "The workspace never showed " + upgraded.getFullPath() + " after the Batch Upgrade";
			}
		}, 30_000);
		Ui.project(bot, Projects.ORDERS).select().expand().expandNode("upgraded").select("spring.model");
		org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable.syncExec(() -> {
			try {
				org.eclipse.ui.ide.IDE.openEditor(org.eclipse.ui.PlatformUI.getWorkbench().getActiveWorkbenchWindow()
						.getActivePage(), upgraded, "org.eclipse.ui.DefaultTextEditor");
			} catch (org.eclipse.ui.PartInitException e) {
				throw new IllegalStateException(e);
			}
		});
		Ui.command("org.eclipse.ui.edit.text.toggleWordWrap"); // so the long root line, nsURI included, shows
		Capture.settle();
		Capture.screen("upgraded-instance");
	}

	@Test
	public void c_preferences() {
		bot.menu("Window").menu("Preferences...").click();
		SWTBotShell prefs = bot.shell("Preferences");
		prefs.activate();
		bot.tree().select("Cambium");
		Capture.shell("preferences-cambium", prefs.widget);
		bot.button("Cancel").click();
	}

	@Test
	public void d_projectProperties() {
		Ui.project(bot, Projects.ORDERS).select();
		Ui.command("org.eclipse.ui.file.properties"); // Project ▸ Properties, Alt+Enter
		SWTBotShell props = Ui.activeShellStartingWith(bot, "Properties for");
		bot.tree().select("Cambium");
		Capture.shell("project-properties-cambium", props.widget);
		bot.button("Cancel").click();
	}

	private static void instance(IFile file, String name) throws CoreException {
		String xmi = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<orders:Orders xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\"\n"
				+ "    xmlns:orders=\"http://www.example.com/Orders/1.0.0\" name=\"" + name + "\"/>\n";
		ByteArrayInputStream content = new ByteArrayInputStream(xmi.getBytes(StandardCharsets.UTF_8));
		if (file.exists()) {
			file.setContents(content, true, false, null);
		} else {
			file.create(content, true, null);
		}
	}
}
