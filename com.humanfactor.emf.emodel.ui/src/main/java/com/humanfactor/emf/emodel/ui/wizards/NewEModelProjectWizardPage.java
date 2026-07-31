package com.humanfactor.emf.emodel.ui.wizards;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.wizard.WizardPage;

import com.humanfactor.emf.tools.spec.EModelProjectSpec;

import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.preferences.CambiumPreferences;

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
	private Button example;
	private Button split;
	private Combo packaging;

	/** The packaging dropdown items, index-aligned with {@link #PACKAGING_STYLES}. */
	private static final String[] PACKAGING_LABELS = {
			"Maven", "Tycho (Maven-built PDE)", "Native PDE (pom-less)" };
	private static final EModelProjectSpec.PackagingStyle[] PACKAGING_STYLES = {
			EModelProjectSpec.PackagingStyle.MAVEN, EModelProjectSpec.PackagingStyle.TYCHO,
			EModelProjectSpec.PackagingStyle.PDE };

	/** The pre-selected packaging (the paved default) — its index into {@link #PACKAGING_STYLES}. */
	private final int recommendedPackagingIndex;

	/** Whether the generated-model box starts checked (the paved default is dynamic — {@code false}). */
	private final boolean recommendGenerated;

	protected NewEModelProjectWizardPage(EModelProjectSpec.PackagingStyle recommendedPackaging,
			boolean recommendGenerated) {
		super("newEModelProject");
		this.recommendedPackagingIndex = packagingIndex(recommendedPackaging);
		this.recommendGenerated = recommendGenerated;
		setTitle(Messages.newProject_pageTitle);
		setDescription(Messages.newProject_pageDescription);
	}

	/** The dropdown index of {@code style} (Maven if unrecognised, so the combo always has a valid default). */
	private static int packagingIndex(EModelProjectSpec.PackagingStyle style) {
		for (int i = 0; i < PACKAGING_STYLES.length; i++) {
			if (PACKAGING_STYLES[i] == style) {
				return i;
			}
		}
		return 0;
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));

		projectName = field(root, Messages.newProject_field_projectName, "my-model");
		groupId = field(root, Messages.newProject_field_groupId, "com.example");
		artifactId = field(root, Messages.newProject_field_artifactId, "my-model");
		basePackage = field(root, Messages.newProject_field_basePackage, "com.example.mymodel");
		modelName = field(root, Messages.newProject_field_modelName, "MyModel");
		initialVersion = field(root, Messages.newProject_field_initialVersion, "1.0.0");
		nsUriBase = field(root, Messages.newProject_field_nsUriBase, CambiumPreferences.nsUriBase());
		host = field(root, Messages.newProject_field_host, CambiumPreferences.host());
		modelFileBaseName = field(root, Messages.newProject_field_modelFileBaseName, "model");

		new Label(root, SWT.NONE).setText(Messages.newProject_field_generatedModel);
		generated = new Button(root, SWT.CHECK);
		generated.setText(Messages.newProject_check_genmodel);
		// The paved default is a dynamic (.ecore-only, no codegen) model; the front door sets this.
		generated.setSelection(recommendGenerated);

		new Label(root, SWT.NONE).setText(Messages.newProject_field_example);
		example = new Button(root, SWT.CHECK);
		example.setText(Messages.newProject_check_example);
		new Label(root, SWT.NONE).setText(Messages.newProject_field_split);
		split = new Button(root, SWT.CHECK);
		split.setText(Messages.newProject_check_split);

		// Packaging of a split reactor's modules: Maven, Tycho (Maven-built eclipse-plugin), or native
		// (pom-less) Eclipse PDE plug-ins. Only meaningful for a split, so it is enabled only when Split is on.
		new Label(root, SWT.NONE).setText("Packaging");
		packaging = new Combo(root, SWT.READ_ONLY);
		packaging.setItems(PACKAGING_LABELS);
		packaging.select(recommendedPackagingIndex);
		packaging.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		packaging.setEnabled(false);

		// The example is a dynamic model (compiles without codegen), so it and "generated" are exclusive.
		// The split is the three-module living/legacy/migration reactor and has no worked example, so it and
		// "example" are exclusive too; a split may still be generated (type-safe frozen versions).
		example.addListener(SWT.Selection, e -> {
			if (example.getSelection()) {
				generated.setSelection(false);
				split.setSelection(false);
				packaging.select(recommendedPackagingIndex);
			}
			generated.setEnabled(!example.getSelection());
			split.setEnabled(!example.getSelection());
			packaging.setEnabled(split.getSelection());
		});
		split.addListener(SWT.Selection, e -> {
			if (split.getSelection()) {
				example.setSelection(false);
			} else {
				packaging.select(recommendedPackagingIndex);
			}
			example.setEnabled(!split.getSelection());
			packaging.setEnabled(split.getSelection()); // packaging choice only applies to a split reactor
		});

		org.eclipse.ui.PlatformUI.getWorkbench().getHelpSystem()
				.setHelp(root, "com.humanfactor.emf.emodel.ui.newProject_wizard");
		setControl(root);
		validate();
		ensureAllFieldsVisible(root);
	}

	/**
	 * Grow the wizard dialog so all rows are visible without a manual resize. The container's
	 * fill layout does not carry the page's preferred height into the dialog's initial size, so with
	 * this many fields the shell opens too short. Deferred (asyncExec) until after the dialog has laid
	 * itself out, then the shell is enlarged to its preferred size — never shrunk — and that becomes
	 * the minimum so it can't collapse back below the fields.
	 */
	private static void ensureAllFieldsVisible(Composite root) {
		root.getDisplay().asyncExec(() -> {
			if (root.isDisposed()) {
				return;
			}
			org.eclipse.swt.widgets.Shell shell = root.getShell();
			org.eclipse.swt.graphics.Point preferred = shell.computeSize(SWT.DEFAULT, SWT.DEFAULT);
			org.eclipse.swt.graphics.Point current = shell.getSize();
			int width = Math.max(current.x, preferred.x);
			int height = Math.max(current.y, preferred.y);
			if (width > current.x || height > current.y) {
				shell.setSize(width, height);
			}
			shell.setMinimumSize(width, height);
		});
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
			setErrorMessage(Messages.newProject_validate_projectNameRequired);
			setPageComplete(false);
		} else if (modelName.getText().trim().isEmpty()) {
			setErrorMessage(Messages.newProject_validate_modelNameRequired);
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
				.setGenerated(generated.getSelection())
				.setExample(example.getSelection())
				.setSplit(split.getSelection())
				.setPackaging(split.getSelection() ? PACKAGING_STYLES[packaging.getSelectionIndex()]
						: EModelProjectSpec.PackagingStyle.MAVEN)
				.setEmodelVersion(frameworkVersion());
	}

	/**
	 * The framework version to stamp into the generated pom's {@code <emodelVersion>} — the version the
	 * generated project's framework dependencies (emodel-tools-core, projectmap.standalone, …) resolve
	 * against. Derived from the emodel-tools-core bundle this plugin ships with (its {@code major.minor.micro}
	 * is the Maven release coordinate), so a wizard-generated project always references the same framework
	 * version as the running IDE — not the {@link EModelProjectSpec} default, which only fits the archetype's
	 * headless generate. Falls back to that default if the bundle is somehow unavailable.
	 */
	private static String frameworkVersion() {
		try {
			org.osgi.framework.Bundle bundle = org.osgi.framework.FrameworkUtil.getBundle(EModelProjectSpec.class);
			if (bundle != null) {
				org.osgi.framework.Version v = bundle.getVersion();
				return v.getMajor() + "." + v.getMinor() + "." + v.getMicro();
			}
		} catch (Throwable ignore) {
			// Not in an OSGi runtime, or the framework classes are unavailable — fall through to the default.
		}
		return new EModelProjectSpec().getEmodelVersion();
	}
}
