package com.humanfactor.emf.emodel.ui.wizards;

import java.io.File;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IPath;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.wizard.Wizard;
import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.INewWizard;
import org.eclipse.ui.IWorkbench;

import com.humanfactor.emf.tools.scaffold.ExtLibraryExampleScaffold;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.nature.EModelNature;

/**
 * The <b>Extended Library example</b> wizard: provisions a ready-to-explore brown-field example — EMF's
 * familiar Extended Library model, adopted into the framework and evolved one version — with a couple of
 * clicks, the way EMF's own "Example…" wizards do. Thin over the JDK-only {@link ExtLibraryExampleScaffold}
 * (so it is identical to a headless generation), then activates the EModel nature to install the builder.
 */
public class ExtLibraryExampleWizard extends Wizard implements INewWizard {

	private ExtLibraryExamplePage page;

	public ExtLibraryExampleWizard() {
		setWindowTitle(Messages.extLibraryExample_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-new-project.svg"));
	}

	@Override
	public void init(IWorkbench workbench, IStructuredSelection selection) {
		// No selection context needed — the example is self-contained.
	}

	@Override
	public void addPages() {
		page = new ExtLibraryExamplePage();
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		String projectName = page.projectName();
		Throwable t = EngineProgress.run(getContainer(), Messages.progress_extLibraryExample, monitor -> {
			IWorkspace workspace = ResourcesPlugin.getWorkspace();
			IProject project = workspace.getRoot().getProject(projectName);
			if (!project.exists()) {
				project.create(null);
			}
			project.open(null);

			IPath location = project.getLocation();
			ExtLibraryExampleScaffold.generate(new File(location.toOSString()).toPath());
			project.refreshLocal(IResource.DEPTH_INFINITE, null);
			activateNatures(project);
		});
		if (t instanceof InterruptedException) {
			return false;
		}
		if (t != null) {
			String message = NLS.bind(Messages.extLibraryExample_error_create, EModelStatus.describe(t));
			EModelStatus.log(message, t);
			page.setErrorMessage(message);
			return false;
		}
		return true;
	}

	/**
	 * Ensure the PDE + Java + EModel natures are active; adding the EModel nature runs its configure(). This is a
	 * native PDE plug-in (it resolves the Cambium runtime through Require-Bundle against the target platform), so
	 * the PDE plug-in nature — not m2e — drives the build.
	 */
	private void activateNatures(IProject project) throws Exception {
		IProjectDescription desc = project.getDescription();
		java.util.List<String> natures = new java.util.ArrayList<String>();
		for (String n : desc.getNatureIds()) {
			natures.add(n);
		}
		addIfAbsent(natures, "org.eclipse.pde.PluginNature");
		addIfAbsent(natures, "org.eclipse.jdt.core.javanature");
		addIfAbsent(natures, EModelNature.NATURE_ID);
		desc.setNatureIds(natures.toArray(new String[0]));
		project.setDescription(desc, null);
	}

	private void addIfAbsent(java.util.List<String> natures, String id) {
		if (!natures.contains(id)) {
			natures.add(id);
		}
	}
}

class ExtLibraryExamplePage extends WizardPage {

	private Text projectName;

	ExtLibraryExamplePage() {
		super("extLibraryExample");
		setTitle(Messages.extLibraryExample_pageTitle);
		setDescription(Messages.extLibraryExample_pageDescription);
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));

		new Label(root, SWT.NONE).setText(Messages.newProject_field_projectName);
		projectName = new Text(root, SWT.BORDER);
		projectName.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		projectName.setText("extlibrary-example");
		projectName.addModifyListener(e -> validate());

		Label blurb = new Label(root, SWT.WRAP);
		blurb.setText(Messages.extLibraryExample_blurb);
		GridData gd = new GridData(SWT.FILL, SWT.TOP, true, false, 2, 1);
		gd.widthHint = 460;
		blurb.setLayoutData(gd);

		setControl(root);
		validate();
	}

	private void validate() {
		boolean ok = projectName != null && !projectName.getText().trim().isEmpty();
		setErrorMessage(ok ? null : Messages.newProject_validate_projectNameRequired);
		setPageComplete(ok);
	}

	String projectName() {
		return projectName.getText().trim();
	}
}
