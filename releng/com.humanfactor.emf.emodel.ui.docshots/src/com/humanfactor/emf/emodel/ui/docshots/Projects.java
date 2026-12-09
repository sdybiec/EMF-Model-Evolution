package com.humanfactor.emf.emodel.ui.docshots;

import java.io.IOException;
import java.util.Collections;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.impl.EcoreResourceFactoryImpl;
import org.eclipse.swtbot.eclipse.finder.SWTWorkbenchBot;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotShell;

/** The projects the captures work on, made through the tooling's own wizards when a capture needs one. */
final class Projects {

	static final String ORDERS = "orders-model";

	private Projects() {
	}

	static IProject project(String name) {
		return ResourcesPlugin.getWorkspace().getRoot().getProject(name);
	}

	/** The Orders project of the golden path, made with New EModel Project if an earlier capture did not. */
	static void ensureOrders(SWTWorkbenchBot bot) {
		if (project(ORDERS).exists()) {
			return;
		}
		bot.menu("File").menu("New").menu("Project...").click();
		bot.shell("New Project").activate();
		bot.tree().expandNode("Cambium").select("EModel Project");
		bot.button("Next >").click();
		SWTBotShell wizard = bot.activeShell();
		fillOrders(bot);
		Ui.finish(bot, wizard, "Finish");
	}

	/** The New EModel Project page's fields, as the golden path fills them. */
	static void fillOrders(SWTWorkbenchBot bot) {
		bot.textWithLabel("Project name").setText(ORDERS);
		bot.textWithLabel("Model name").setText("Orders");
		bot.textWithLabel("Base package").setText("com.example.orders");
		bot.textWithLabel("Artifact id").setText(ORDERS);
	}

	/** The project's model file at {@code version}: {@code src/main/resources/model/<host>/<Model>/<version>/model.ecore}. */
	static IFile ecore(String projectName, String host, String model, String version) {
		return project(projectName).getFile("src/main/resources/model/" + host + "/" + model + "/" + version + "/model.ecore");
	}

	/** Loads, changes and saves an Ecore file, as a developer's edit in the Ecore editor would. */
	static void editEcore(IFile file, java.util.function.Consumer<EPackage> change) {
		ResourceSetImpl rs = new ResourceSetImpl();
		rs.getResourceFactoryRegistry().getExtensionToFactoryMap().put("ecore", new EcoreResourceFactoryImpl());
		Resource r = rs.getResource(URI.createPlatformResourceURI(file.getFullPath().toString(), true), true);
		change.accept((EPackage) r.getContents().get(0));
		try {
			r.save(Collections.emptyMap());
			file.refreshLocal(IResource.DEPTH_ZERO, null);
		} catch (IOException | CoreException e) {
			throw new IllegalStateException(e);
		}
		Ui.waitForJobs();
	}
}
