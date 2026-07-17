package com.humanfactor.emf.emodel.ui;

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

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.VersionScaffold;
import com.humanfactor.emf.tools.VersionSpec;

/**
 * The <b>Add Version</b> wizard: add the next version's Ecore (+ genmodel when generated) in the
 * corpus layout. Thin over {@link VersionScaffold}; model constants come from {@code .settings}.
 */
public class AddVersionWizard extends EModelWizardBase {

	private AddVersionPage page;

	public AddVersionWizard() {
		setWindowTitle("Cambium — Add EModel Version");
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
		try {
			EModelSettings s = context().settings();
			VersionSpec spec = new VersionSpec()
					.setModelName(s.get(EModelSettings.MODEL_NAME))
					.setVersion(page.version())
					.setGenerated(page.generated())
					.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
					.setNsUriBase(s.get(EModelSettings.NS_URI_BASE))
					.setModelFileBaseName(s.get(EModelSettings.MODEL_FILE_BASE_NAME));
			List<Path> written = VersionScaffold.generate(spec, context().modelDir(), false);
			context().refresh();
			if (written.isEmpty()) {
				page.setMessage("Nothing written — that version already exists.", WizardPage.WARNING);
				return false;
			}
			return true;
		} catch (Exception e) {
			page.setErrorMessage("Add version failed: " + e.getMessage());
			return false;
		}
	}
}

class AddVersionPage extends WizardPage {

	private final EModelProjectContext context;
	private Text version;
	private Button generated;

	AddVersionPage(EModelProjectContext context) {
		super("addVersion");
		this.context = context;
		setTitle("Cambium: Add Version");
		setDescription("Scaffold the next version's Ecore in the corpus layout.");
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));
		if (context == null) {
			setErrorMessage("Select an EModel project first.");
			setControl(root);
			setPageComplete(false);
			return;
		}
		String model = context.setting(EModelSettings.MODEL_NAME, "(model)");
		new Label(root, SWT.NONE).setText("Model");
		Label m = new Label(root, SWT.NONE);
		m.setText(model);

		new Label(root, SWT.NONE).setText("New version");
		version = new Text(root, SWT.BORDER);
		version.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		version.setText("1.1.0");
		version.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText("Generated");
		generated = new Button(root, SWT.CHECK);
		generated.setText("ship a genmodel (else dynamic)");

		setControl(root);
		validate();
	}

	private void validate() {
		boolean ok = version != null && !version.getText().trim().isEmpty();
		setErrorMessage(ok ? null : "A version is required.");
		setPageComplete(ok);
	}

	String version() {
		return version.getText().trim();
	}

	boolean generated() {
		return generated.getSelection();
	}
}
