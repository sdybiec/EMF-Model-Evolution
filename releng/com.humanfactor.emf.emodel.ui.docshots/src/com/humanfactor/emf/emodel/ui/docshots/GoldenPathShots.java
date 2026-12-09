package com.humanfactor.emf.emodel.ui.docshots;

import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.junit.SWTBotJunit4ClassRunner;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotTreeItem;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

/**
 * The golden path: Start Here, a new EModel project, the project's badge and the builder's markers, and the
 * Lineage view. The project is a plain one (no runnable example), so it is an EModel project straight away;
 * {@link EvolveShots} then cuts its second version.
 */
@RunWith(SWTBotJunit4ClassRunner.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class GoldenPathShots {

	static final String PROJECT = "orders-model";

	private static SWTWorkbenchBot bot;

	@BeforeClass
	public static void workbench() {
		bot = new SWTWorkbenchBot();
		Workbench.prepare(bot);
	}

	@Test
	public void a_startHereToANewProject() {
		Capture.start("golden-path-new-project");
		bot.menu("File").menu("New").menu("Project...").click();
		SWTBotShell newProject = bot.shell("New Project");
		newProject.activate();
		SWTBotTreeItem cambium = bot.tree().expandNode("Cambium");
		cambium.select("Start Here (choose your path)");
		Capture.shell("new-project-cambium-category", newProject.widget);
		bot.button("Next >").click();

		SWTBotShell startHere = bot.shell("Cambium — Start Here");
		Ui.fit(startHere);
		bot.radio("Start a new evolvable model").click();
		Capture.shell("start-here", startHere.widget);
		bot.button("Next >").click();

		bot.textWithLabel("Project name").setText(PROJECT);
		bot.textWithLabel("Model name").setText("Orders");
		bot.textWithLabel("Base package").setText("com.example.orders");
		bot.textWithLabel("Artifact id").setText(PROJECT);
		Capture.shell("new-emodel-project", startHere.widget);
		Ui.finish(bot, startHere, "Finish");
	}

	@Test
	public void b_theProjectAndItsMarkers() {
		Ui.project(bot, PROJECT).select().expand();
		Ui.waitForJobs();
		Ui.printProblems();
		Ui.showView("org.eclipse.ui.views.ProblemView");
		Capture.screen("project-badge-and-markers");
	}

	@Test
	public void c_theLineageView() {
		Ui.project(bot, PROJECT).select();
		Ui.showView("com.humanfactor.emf.emodel.ui.lineageView");
		Capture.screen("lineage-view");
	}
}
