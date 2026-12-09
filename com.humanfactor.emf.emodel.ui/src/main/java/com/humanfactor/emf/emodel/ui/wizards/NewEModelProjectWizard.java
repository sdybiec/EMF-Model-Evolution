package com.humanfactor.emf.emodel.ui.wizards;

import java.io.File;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IPath;
import org.eclipse.osgi.util.NLS;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.wizard.Wizard;
import org.eclipse.ui.INewWizard;
import org.eclipse.ui.IWorkbench;

import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.nature.EModelNature;

/**
 * The <b>New EModel Project</b> wizard. Collects the project + model constants (one page) and, on
 * Finish, creates the workspace project, writes the scaffold with the JDK-only {@link ProjectScaffold}
 * engine (so it is identical to a headless generate), and activates the EModel nature — which installs
 * the builder. The wizard is deliberately thin: all file content comes from the engine.
 */
public class NewEModelProjectWizard extends Wizard implements INewWizard {

	private NewEModelProjectWizardPage page;
	private EModelProjectSpec.PackagingStyle recommendedPackaging = EModelProjectSpec.PackagingStyle.MAVEN;
	private boolean recommendGenerated;

	public NewEModelProjectWizard() {
		setWindowTitle(Messages.newProject_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-new-project.svg"));
	}

	public void init(IWorkbench workbench, IStructuredSelection selection) {
		// No selection context needed.
	}

	/**
	 * Pre-selects the packaging (the paved default) — used by the Start Here front door. Defaults to Maven,
	 * so a standalone launch is unchanged; the user can still switch on the page.
	 */
	public void setRecommendedPackaging(EModelProjectSpec.PackagingStyle packaging) {
		this.recommendedPackaging = packaging;
	}

	/**
	 * Pre-checks the generated-model box — used by the Start Here front door. Defaults to {@code false}
	 * (dynamic, the paved default), so a standalone launch is unchanged; the user can still switch it.
	 */
	public void setRecommendGenerated(boolean generated) {
		this.recommendGenerated = generated;
	}

	@Override
	public void addPages() {
		page = new NewEModelProjectWizardPage(recommendedPackaging, recommendGenerated);
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		EModelProjectSpec spec = page.buildSpec();
		String projectName = page.getEnteredProjectName();
		Throwable t = EngineProgress.run(getContainer(), Messages.progress_newProject, monitor -> {
			IWorkspace workspace = ResourcesPlugin.getWorkspace();
			IProject project = workspace.getRoot().getProject(projectName);
			if (!project.exists()) {
				project.create(null);
			}
			project.open(null);

			IPath location = project.getLocation();
			ProjectScaffold.generate(spec, new File(location.toOSString()).toPath());
			project.refreshLocal(IResource.DEPTH_INFINITE, null);

			// The runnable example is a multi-module reactor: the created project is the parent
			// aggregator (no model, no .settings), and the EModel nature belongs on the model/ module —
			// ProjectScaffold already writes model/.project with it. Activating the nature on the parent
			// would run the builder against a settings-less project. Import the modules (m2e "Existing
			// Maven Projects") to get the natured model + the consumer as projects; see the README.
			if (!spec.isExample()) {
				activateNatures(project);
			}
		});
		if (t instanceof InterruptedException) {
			return false;
		}
		if (t != null) {
			String message = NLS.bind(Messages.newProject_error_create, EModelStatus.describe(t));
			EModelStatus.log(message, t);
			page.setErrorMessage(message);
			return false;
		}
		return true;
	}

	/**
	 * Ensure the m2e + Java + EModel natures are active; adding the EModel nature runs its configure(). The m2e
	 * nature is added only when m2e is installed: the tooling does not require it, and the workspace refuses a
	 * description that adds a nature it does not know ("Unknown referenced nature"), which failed the wizard.
	 */
	private void activateNatures(IProject project) throws Exception {
		IProjectDescription desc = project.getDescription();
		java.util.List<String> natures = new java.util.ArrayList<String>();
		for (String n : desc.getNatureIds()) {
			natures.add(n);
		}
		if (ResourcesPlugin.getWorkspace().getNatureDescriptor(MAVEN_NATURE) != null) {
			addIfAbsent(natures, MAVEN_NATURE);
		}
		addIfAbsent(natures, "org.eclipse.jdt.core.javanature");
		addIfAbsent(natures, EModelNature.NATURE_ID);
		desc.setNatureIds(natures.toArray(new String[0]));
		project.setDescription(desc, null);
	}

	private static final String MAVEN_NATURE = "org.eclipse.m2e.core.maven2Nature";

	private void addIfAbsent(java.util.List<String> natures, String id) {
		if (!natures.contains(id)) {
			natures.add(id);
		}
	}
}
