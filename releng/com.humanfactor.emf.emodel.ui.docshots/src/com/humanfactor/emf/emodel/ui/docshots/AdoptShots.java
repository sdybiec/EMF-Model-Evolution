package com.humanfactor.emf.emodel.ui.docshots;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.junit.SWTBotJunit4ClassRunner;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

/**
 * Adopting an existing model: an ordinary project with a version-free {@code .ecore}, Start Here's Adopt route,
 * the wizard's Strategy B (pre-selected) and A, the next steps it reports, and the adopted project.
 */
@RunWith(SWTBotJunit4ClassRunner.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class AdoptShots {

	static final String PROJECT = "shapes";

	private static SWTWorkbenchBot bot;

	@BeforeClass
	public static void workbench() throws CoreException {
		bot = new SWTWorkbenchBot();
		Workbench.prepare(bot);
		existingModel();
	}

	/** An existing EMF project: a model folder with a .ecore whose nsURI carries no version. */
	private static void existingModel() throws CoreException {
		IProject project = Projects.project(PROJECT);
		if (project.exists()) {
			return;
		}
		project.create(null);
		project.open(null);
		IFolder model = project.getFolder("model");
		model.create(true, true, null);
		String ecore = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\""
				+ " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"\n"
				+ "    xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"shapes\""
				+ " nsURI=\"http://www.example.com/shapes\" nsPrefix=\"shapes\">\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Drawing\">\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EReference\" name=\"shapes\" upperBound=\"-1\""
				+ " eType=\"#//Shape\" containment=\"true\"/>\n"
				+ "  </eClassifiers>\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Shape\" abstract=\"true\">\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"x\""
				+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt\"/>\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"y\""
				+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt\"/>\n"
				+ "  </eClassifiers>\n"
				+ "  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Circle\" eSuperTypes=\"#//Shape\">\n"
				+ "    <eStructuralFeatures xsi:type=\"ecore:EAttribute\" name=\"radius\""
				+ " eType=\"ecore:EDataType http://www.eclipse.org/emf/2002/Ecore#//EInt\"/>\n"
				+ "  </eClassifiers>\n"
				+ "</ecore:EPackage>\n";
		model.getFile("shapes.ecore").create(new ByteArrayInputStream(ecore.getBytes(StandardCharsets.UTF_8)), true,
				null);
		Ui.waitForJobs();
	}

	@Test
	public void a_addEModelEvolution() {
		Capture.start("adopt-existing-model");
		Ui.project(bot, PROJECT).select().expand().expandNode("model").select("shapes.ecore");
		bot.menu("File").menu("New").menu("Project...").click();
		bot.shell("New Project").activate();
		bot.tree().expandNode("Cambium").select("Start Here (choose your path)");
		bot.button("Next >").click();
		SWTBotShell adopt = bot.shell("Cambium — Start Here");
		Ui.fit(adopt);
		bot.radio("Adopt an existing EMF model").click();
		bot.button("Next >").click();
		// Start Here pre-selects the recommended Strategy B; A keeps the nsURI.
		Capture.shell("adopt-strategy-b", adopt.widget);
		bot.radio("A · keep the nsURI (old data loads; defer the identity change)").click();
		Capture.shell("adopt-strategy-a", adopt.widget);
		bot.radio("B · assign a version: <nsURI>/<version> (standard loop now; regenerates the model)").click();
		bot.button("Finish").click();
		Ui.answer(bot, "Cambium — Add EModel Evolution", "OK", "adopt-next-steps");
		Ui.closed(bot, adopt);
		Ui.printProblems();
	}

	@Test
	public void b_theAdoptedProject() {
		Ui.project(bot, PROJECT).select().expand();
		Ui.showView(EvolveShots.LINEAGE);
		Capture.screen("adopted-project");
	}
}
