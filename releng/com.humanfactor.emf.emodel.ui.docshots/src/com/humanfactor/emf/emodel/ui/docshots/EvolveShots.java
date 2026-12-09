package com.humanfactor.emf.emodel.ui.docshots;

import org.eclipse.core.resources.IFile;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcoreFactory;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.eclipse.finder.widgets.SWTBotView;
import org.eclipse.swtbot.swt.finder.finders.UIThreadRunnable;
import org.eclipse.swtbot.swt.finder.junit.SWTBotJunit4ClassRunner;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

/**
 * Evolving a model: Freeze and Bump from the Lineage view, a change to the living model, the New Migrator
 * wizard's schema delta, and the lineage with its generated migration tests.
 */
@RunWith(SWTBotJunit4ClassRunner.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class EvolveShots {

	static final String LINEAGE = "com.humanfactor.emf.emodel.ui.lineageView";

	private static SWTWorkbenchBot bot;

	@BeforeClass
	public static void workbench() {
		bot = new SWTWorkbenchBot();
		Workbench.prepare(bot);
		Projects.ensureOrders(bot);
	}

	/** The Lineage view, showing the Orders project. */
	static SWTBotView lineage(SWTWorkbenchBot bot) {
		Ui.project(bot, Projects.ORDERS).select();
		Ui.showView(LINEAGE);
		return bot.viewById(LINEAGE);
	}

	@Test
	public void a_freezeAndBump() {
		SWTBotView lineage = lineage(bot);
		Capture.start("evolve-freeze-and-bump");
		lineage.toolbarButton("Freeze-and-Bump").click();
		SWTBotShell freeze = bot.shell("Cambium — Freeze and Bump");
		freeze.activate();
		bot.textWithLabel("New version").setText("1.1.0");
		Capture.shell("freeze-and-bump", freeze.widget);
		bot.button("Finish").click();
		// The freeze then writes the evolution snapshot, which needs the runtime adapter; a new project has none,
		// so the tooling offers to generate it.
		Ui.answer(bot, "Cambium: Write Evolution", "Yes", "freeze-offers-runtime-adapter");
		Ui.answer(bot, "Cambium: Write Evolution", "OK", "runtime-adapter-generated");
		Ui.closed(bot, freeze);
		Ui.printProblems();
	}

	@Test
	public void b_changeTheLivingModel() {
		IFile living = Projects.ecore(Projects.ORDERS, "www.example.com", "Orders", "1.1.0");
		Projects.editEcore(living, pkg -> {
			EcoreFactory f = EcoreFactory.eINSTANCE;
			EcorePackage e = EcorePackage.eINSTANCE;
			EClass orders = (EClass) pkg.getEClassifier("Orders");
			EAttribute placedOn = f.createEAttribute();
			placedOn.setName("placedOn");
			placedOn.setEType(e.getEDate());
			orders.getEStructuralFeatures().add(placedOn);
			EClass line = f.createEClass();
			line.setName("OrderLine");
			EAttribute product = f.createEAttribute();
			product.setName("product");
			product.setEType(e.getEString());
			EAttribute quantity = f.createEAttribute();
			quantity.setName("quantity");
			quantity.setEType(e.getEInt());
			line.getEStructuralFeatures().add(product);
			line.getEStructuralFeatures().add(quantity);
			pkg.getEClassifiers().add(line);
			EReference lines = f.createEReference();
			lines.setName("lines");
			lines.setEType(line);
			lines.setContainment(true);
			lines.setUpperBound(-1);
			orders.getEStructuralFeatures().add(lines);
		});
		UIThreadRunnable.syncExec(() -> {
			try {
				IDE.openEditor(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage(), living);
			} catch (org.eclipse.ui.PartInitException ex) {
				throw new IllegalStateException(ex);
			}
		});
		Capture.settle();
		bot.activeEditor().bot().tree().getAllItems()[0].expand().expandNode("orders").expandNode("Orders").select("placedOn : EDate");
		Capture.screen("living-model-changed");
	}

	@Test
	public void c_newMigratorShowsTheDelta() {
		SWTBotView lineage = lineage(bot);
		Capture.start("evolve-new-migrator");
		lineage.toolbarButton("New Migrator").click();
		SWTBotShell migrator = bot.shell("Cambium — New EModel Migrator");
		migrator.activate();
		Ui.fit(migrator);
		Capture.shell("new-migrator-delta", migrator.widget);
		// Freeze and Bump already scaffolded and wired this step's migrator, so there is nothing for New Migrator
		// to write here (it would say so): the preview is the point. Close it.
		bot.button("Cancel").click();
		Ui.closed(bot, migrator);
		Ui.printProblems();
	}

	@Test
	public void d_migrationTestsAndTheLineage() {
		SWTBotView lineage = lineage(bot);
		lineage.toolbarButton("Generate Migration Tests").click();
		Ui.acknowledge(bot, "migration-tests-generated");
		Ui.waitForJobs();
		lineage = lineage(bot);
		lineage.toolbarButton("Refresh").click();
		Ui.printProblems();
		Capture.screen("lineage-two-versions");
	}
}
