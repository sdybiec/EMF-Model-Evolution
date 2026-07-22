package com.humanfactor.emf.emodel.ui.wizards;

import java.util.List;
import java.nio.file.Path;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.osgi.util.NLS;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.VersionScaffold;
import com.humanfactor.emf.tools.VersionSpec;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * The <b>Add Version</b> wizard: add the next version's Ecore (+ genmodel when generated) in the
 * corpus layout. Thin over {@link VersionScaffold}; model constants come from {@code .settings}.
 */
public class AddVersionWizard extends EModelWizardBase {

	private AddVersionPage page;

	public AddVersionWizard() {
		setWindowTitle(Messages.addVersion_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-add-version.svg"));
	}

	@Override
	public void addPages() {
		page = new AddVersionPage(context());
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		if (context() == null) {
			return false;
		}
		if (context().setting(EModelSettings.MODEL_NAME, "").isEmpty()) {
			page.setErrorMessage(Messages.error_noSettings);
			return false;
		}
		// Read widget values on the UI thread; EngineProgress.run forks a worker thread, where any SWT
		// widget access throws "Invalid thread access".
		String version = page.version();
		boolean generated = page.generated();
		boolean[] nothingWritten = { false };
		Throwable t = EngineProgress.runUndoable(getContainer(), context().project(), Messages.progress_addVersion,
				Messages.addVersion_windowTitle, monitor -> {
			EModelSettings s = context().settings();
			VersionSpec spec = new VersionSpec()
					.setModelName(s.get(EModelSettings.MODEL_NAME))
					.setVersion(version)
					.setGenerated(generated)
					.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
					.setNsUriBase(s.get(EModelSettings.NS_URI_BASE))
					.setModelFileBaseName(s.get(EModelSettings.MODEL_FILE_BASE_NAME));
			List<Path> written = VersionScaffold.generate(spec, context().modelDir(), false);
			context().refresh();
			nothingWritten[0] = written.isEmpty();
		});
		if (t instanceof InterruptedException) {
			return false;
		}
		if (t != null) {
			String message = NLS.bind(Messages.addVersion_error_failed, EModelStatus.describe(t));
			EModelStatus.log(message, t);
			page.setErrorMessage(message);
			return false;
		}
		if (nothingWritten[0]) {
			page.setMessage(Messages.addVersion_warn_exists, WizardPage.WARNING);
			return false;
		}
		return true;
	}
}

class AddVersionPage extends WizardPage {

	private final EModelProjectContext context;
	private Text version;
	private Button generated;

	AddVersionPage(EModelProjectContext context) {
		super("addVersion");
		this.context = context;
		setTitle(Messages.addVersion_pageTitle);
		setDescription(Messages.addVersion_pageDescription);
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));
		if (context == null) {
			setErrorMessage(Messages.validate_selectEModelProject);
			setControl(root);
			setPageComplete(false);
			return;
		}
		String model = context.setting(EModelSettings.MODEL_NAME, "(model)");
		new Label(root, SWT.NONE).setText(Messages.addVersion_field_model);
		Label m = new Label(root, SWT.NONE);
		m.setText(model);

		new Label(root, SWT.NONE).setText(Messages.field_newVersion);
		version = new Text(root, SWT.BORDER);
		version.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		version.setText("1.1.0");
		version.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText(Messages.addVersion_field_generated);
		generated = new Button(root, SWT.CHECK);
		generated.setText(Messages.addVersion_check_genmodel);

		org.eclipse.ui.PlatformUI.getWorkbench().getHelpSystem()
				.setHelp(root, "com.humanfactor.emf.emodel.ui.addVersion_wizard");
		setControl(root);
		validate();
	}

	private void validate() {
		boolean ok = version != null && !version.getText().trim().isEmpty();
		setErrorMessage(ok ? null : Messages.addVersion_validate_versionRequired);
		setPageComplete(ok);
	}

	String version() {
		return version.getText().trim();
	}

	boolean generated() {
		return generated.getSelection();
	}
}
