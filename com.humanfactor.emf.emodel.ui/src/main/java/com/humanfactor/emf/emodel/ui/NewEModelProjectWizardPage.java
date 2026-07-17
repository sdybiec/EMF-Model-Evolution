package com.humanfactor.emf.emodel.ui;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.wizard.WizardPage;

import com.humanfactor.emf.tools.EModelProjectSpec;

/**
 * The single input page of the New EModel Project wizard: project name + the model constants the
 * archetype collects. Defaults are filled in and derived (base package tracks group/artifact) so the
 * common path is one field. Validation is minimal — the engine owns the real rules.
 */
public class NewEModelProjectWizardPage extends WizardPage {

	private Text projectName;
	private Text groupId;
	private Text artifactId;
	private Text basePackage;
	private Text modelName;
	private Text initialVersion;
	private Text nsUriBase;
	private Text host;
	private Text modelFileBaseName;
	private Button generated;

	protected NewEModelProjectWizardPage() {
		super("newEModelProject");
		setTitle("Cambium: New EModel Project");
		setDescription("Create an evolvable EModel project — initial version, base copier, evolution builder.");
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));

		projectName = field(root, "Project name", "my-model");
		groupId = field(root, "Group id", "com.example");
		artifactId = field(root, "Artifact id", "my-model");
		basePackage = field(root, "Base package", "com.example.mymodel");
		modelName = field(root, "Model name", "MyModel");
		initialVersion = field(root, "Initial version", "1.0.0");
		nsUriBase = field(root, "nsURI base", "http://www.example.com");
		host = field(root, "Host", "www.example.com");
		modelFileBaseName = field(root, "Model file base name", "model");

		new Label(root, SWT.NONE).setText("Generated model");
		generated = new Button(root, SWT.CHECK);
		generated.setText("ship a genmodel (else dynamic .ecore-only)");

		setControl(root);
		validate();
	}

	private Text field(Composite parent, String label, String initial) {
		new Label(parent, SWT.NONE).setText(label);
		Text text = new Text(parent, SWT.BORDER);
		text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		text.setText(initial);
		text.addModifyListener(e -> validate());
		return text;
	}

	private void validate() {
		if (projectName.getText().trim().isEmpty()) {
			setErrorMessage("Project name is required.");
			setPageComplete(false);
		} else if (modelName.getText().trim().isEmpty()) {
			setErrorMessage("Model name is required.");
			setPageComplete(false);
		} else {
			setErrorMessage(null);
			setPageComplete(true);
		}
	}

	public String getEnteredProjectName() {
		return projectName.getText().trim();
	}

	public EModelProjectSpec buildSpec() {
		return new EModelProjectSpec()
				.setGroupId(groupId.getText().trim())
				.setArtifactId(artifactId.getText().trim())
				.setBasePackage(basePackage.getText().trim())
				.setModelName(modelName.getText().trim())
				.setInitialVersion(initialVersion.getText().trim())
				.setNsUriBase(nsUriBase.getText().trim())
				.setHost(host.getText().trim())
				.setModelFileBaseName(modelFileBaseName.getText().trim())
				.setGenerated(generated.getSelection());
	}
}
