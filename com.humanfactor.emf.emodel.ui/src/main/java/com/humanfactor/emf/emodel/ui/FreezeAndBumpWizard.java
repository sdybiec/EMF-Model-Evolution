package com.humanfactor.emf.emodel.ui;

import java.nio.file.Files;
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
import com.humanfactor.emf.tools.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.FreezeAndBumpSpec;

/**
 * The <b>Freeze-and-Bump</b> wizard: snapshot the current schema as the frozen version, bump the
 * living model's nsURI, and scaffold the migrator — in one step. Thin over {@link FreezeAndBumpEngine}.
 */
public class FreezeAndBumpWizard extends EModelWizardBase {

	private FreezeAndBumpPage page;

	public FreezeAndBumpWizard() {
		setWindowTitle(Messages.freeze_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-freeze-and-bump.svg"));
	}

	@Override
	public void addPages() {
		page = new FreezeAndBumpPage(context());
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		if (context() == null) {
			return false;
		}
		try {
			EModelSettings s = context().settings();
			Path livingEcore = context().root().resolve(page.livingEcore());
			Path genmodel = livingEcore.resolveSibling(page.livingEcore()
					.substring(page.livingEcore().lastIndexOf('/') + 1).replaceAll("\\.ecore$", ".genmodel"));
			FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
					.setModelName(s.get(EModelSettings.MODEL_NAME))
					.setNewVersion(page.newVersion())
					.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
					.setLivingEcore(livingEcore)
					.setLivingGenmodel(Files.isRegularFile(genmodel) ? genmodel : null)
					.setModelDirectory(context().modelDir())
					.setOutputDirectory(context().outputDir())
					.setRepointPrevious(page.repoint());
			if (page.wirePluginXml()) {
				spec.setPluginXml(context().root().resolve(page.pluginXmlPath()));
			}
			FreezeAndBumpEngine.run(spec);
			context().refresh();
			return true;
		} catch (Exception e) {
			page.setErrorMessage(NLS.bind(Messages.freeze_error_failed, e.getMessage()));
			return false;
		}
	}
}

class FreezeAndBumpPage extends WizardPage {

	private final EModelProjectContext context;
	private Text livingEcore;
	private Text newVersion;
	private Button repoint;
	private Button wirePluginXml;
	private Text pluginXmlPath;

	FreezeAndBumpPage(EModelProjectContext context) {
		super("freezeAndBump");
		this.context = context;
		setTitle(Messages.freeze_pageTitle);
		setDescription(Messages.freeze_pageDescription);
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
		String base = context.setting(EModelSettings.MODEL_FILE_BASE_NAME, "model");
		new Label(root, SWT.NONE).setText(Messages.freeze_field_livingEcore);
		livingEcore = new Text(root, SWT.BORDER);
		livingEcore.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		livingEcore.setText("src/main/resources/model/" + base + ".ecore");
		livingEcore.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText(Messages.field_newVersion);
		newVersion = new Text(root, SWT.BORDER);
		newVersion.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		newVersion.setText("2.0.0");
		newVersion.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText(Messages.freeze_field_repoint);
		repoint = new Button(root, SWT.CHECK);
		repoint.setSelection(true);

		wirePluginXml = new Button(root, SWT.CHECK);
		wirePluginXml.setText(Messages.check_registerMigrator);
		wirePluginXml.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
		new Label(root, SWT.NONE).setText(Messages.field_pluginXml);
		pluginXmlPath = new Text(root, SWT.BORDER);
		pluginXmlPath.setText("plugin.xml");
		pluginXmlPath.setEnabled(false);
		pluginXmlPath.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		wirePluginXml.addListener(SWT.Selection, e -> pluginXmlPath.setEnabled(wirePluginXml.getSelection()));

		setControl(root);
		validate();
	}

	private void validate() {
		boolean ok = !livingEcore.getText().trim().isEmpty() && !newVersion.getText().trim().isEmpty();
		setErrorMessage(ok ? null : Messages.freeze_validate_required);
		setPageComplete(ok);
	}

	String livingEcore() {
		return livingEcore.getText().trim();
	}

	String newVersion() {
		return newVersion.getText().trim();
	}

	boolean repoint() {
		return repoint.getSelection();
	}

	boolean wirePluginXml() {
		return wirePluginXml != null && wirePluginXml.getSelection();
	}

	String pluginXmlPath() {
		String p = pluginXmlPath == null ? null : pluginXmlPath.getText().trim();
		return p == null || p.isEmpty() ? "plugin.xml" : p;
	}
}
