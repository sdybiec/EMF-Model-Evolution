package com.humanfactor.emf.emodel.ui.docshots;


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
 * Running and upgrading: the Batch Upgrade dialog, and the Cambium preference and project property pages. Works
 * on the project {@link EvolveShots} left at 1.1.0. (The upgrade run itself is not captured yet: on a single
 * Maven project the launched upgrade finds no versions, a tooling bug to fix first.)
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
	public void a_batchUpgradeDialog() {
		SWTBotView lineage = EvolveShots.lineage(bot);
		lineage.toolbarButton("Batch-upgrade instances").click();
		SWTBotShell dialog = bot.shell("Batch-upgrade instances");
		dialog.activate();
		bot.textWithLabel("Input folder (project-relative)").setText("instances");
		bot.textWithLabel("Output folder (project-relative)").setText("upgraded");
		Capture.shell("batch-upgrade-dialog", dialog.widget);
		bot.button("Cancel").click();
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
}
