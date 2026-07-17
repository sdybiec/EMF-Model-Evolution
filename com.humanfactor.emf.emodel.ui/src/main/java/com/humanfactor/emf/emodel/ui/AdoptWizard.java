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

import com.humanfactor.emf.tools.AdoptionScaffold;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.ModelIntrospector;
import com.humanfactor.emf.tools.ModelIntrospector.ModelFacts;

/**
 * The <b>Adopt (Add EModel Evolution)</b> wizard — the brown-field on-ramp. It detects an existing
 * model, presents the Strategy A/B baseline decision, and additively scaffolds (base copier +
 * evolution builder) — re-versioning the nsURI under Strategy B. Thin over {@link ModelIntrospector}
 * and {@link AdoptionScaffold}; the same engines the {@code adopt} goal uses.
 */
public class AdoptWizard extends EModelWizardBase {

	private AdoptPage page;

	public AdoptWizard() {
		setWindowTitle("Cambium — Add EModel Evolution");
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-adopt.svg"));
	}

	@Override
	public void addPages() {
		page = new AdoptPage(context());
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		if (context() == null) {
			return false;
		}
		try {
			Path ecore = context().root().resolve(page.livingEcore());
			Path genmodel = ecore.resolveSibling(page.livingEcore()
					.substring(page.livingEcore().lastIndexOf('/') + 1).replaceAll("\\.ecore$", ".genmodel"));
			Path genmodelOrNull = Files.isRegularFile(genmodel) ? genmodel : null;

			ModelFacts facts = ModelIntrospector.introspect(ecore, genmodelOrNull);
			String baseline = page.baselineVersion();
			boolean reversion = page.reversion();
			String legacyNsUri = null;

			if (reversion) {
				String oldNsUri = facts.getNsURI();
				String newNsUri = AdoptionScaffold.conventionalNsUri(oldNsUri, baseline);
				if (AdoptionScaffold.rewriteEcoreNsUri(ecore, oldNsUri, newNsUri)) {
					legacyNsUri = oldNsUri;
					facts = ModelIntrospector.introspect(ecore, genmodelOrNull);
				}
			}

			String versionPrefix = isVersionFree(facts.getNsURI())
					? stripSlash(facts.getNsURI()) : facts.getNsUriBase();
			String model = facts.getModelName();
			String base = facts.getBasePackage();
			String project = page.projectName().isEmpty() ? AdoptionScaffold.lastSegment(versionPrefix)
					: page.projectName();

			AdoptionScaffold.generateBaseCopier(model, base, versionPrefix, context().outputDir(), false);
			AdoptionScaffold.generateEvolutionBuilder(model, base, versionPrefix, facts.getModelFileBaseName(),
					baseline, project, context().outputDir(), false);

			EModelSettings s = context().settings();
			s.set(EModelSettings.MODEL_NAME, model).set(EModelSettings.BASE_PACKAGE, base)
					.set(EModelSettings.NS_URI_BASE, facts.getNsUriBase())
					.set(EModelSettings.HOST, facts.getHost())
					.set(EModelSettings.MODEL_FILE_BASE_NAME, facts.getModelFileBaseName())
					.set(EModelSettings.BASELINE_VERSION, baseline)
					.set(EModelSettings.NS_URI_STRATEGY, reversion ? "reversion" : "keep")
					.set(EModelSettings.PROJECT_NAME, project);
			if (legacyNsUri != null) {
				s.set(EModelSettings.LEGACY_NS_URI, legacyNsUri + "=" + baseline);
			}
			context().saveSettings();
			addNature(context().project(), EModelNature.NATURE_ID);
			context().refresh();

			if (legacyNsUri != null) {
				page.setMessage("Re-versioned to " + facts.getNsURI() + " — regenerate the model, then "
						+ "Generate Runtime Adapter (the legacy bridge is remembered).", WizardPage.WARNING);
			}
			return true;
		} catch (Exception e) {
			page.setErrorMessage("Adopt failed: " + describe(e));
			return false;
		}
	}

	private static boolean isVersionFree(String nsUri) {
		String t = stripSlash(nsUri);
		String last = t.substring(t.lastIndexOf('/') + 1);
		return !last.matches("\\d+\\.\\d+\\.\\d+");
	}

	private static String stripSlash(String s) {
		return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
	}
}

class AdoptPage extends WizardPage {

	private final EModelProjectContext context;
	private Text livingEcore;
	private Text baselineVersion;
	private Text projectName;
	private Button keep;
	private Button reversion;

	AdoptPage(EModelProjectContext context) {
		super("adopt");
		this.context = context;
		setTitle("Cambium: Add EModel Evolution");
		setDescription("Onboard an existing model. Choose the baseline identity — keep the nsURI (A) or re-version (B).");
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));
		if (context == null) {
			setErrorMessage("Select a project first.");
			setControl(root);
			setPageComplete(false);
			return;
		}
		new Label(root, SWT.NONE).setText("Existing Ecore (project-relative)");
		livingEcore = new Text(root, SWT.BORDER);
		livingEcore.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		livingEcore.setText("src/main/resources/model/model.ecore");
		livingEcore.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText("Baseline version");
		baselineVersion = new Text(root, SWT.BORDER);
		baselineVersion.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		baselineVersion.setText("1.0.0");
		baselineVersion.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText("Project to scan");
		projectName = new Text(root, SWT.BORDER);
		projectName.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		projectName.setText(context.project().getName());

		new Label(root, SWT.NONE).setText("Baseline identity");
		Composite radios = new Composite(root, SWT.NONE);
		radios.setLayout(new GridLayout(1, false));
		keep = new Button(radios, SWT.RADIO);
		keep.setText("A · keep the nsURI (old data loads; defer the identity change)");
		keep.setSelection(true);
		reversion = new Button(radios, SWT.RADIO);
		reversion.setText("B · re-version to <nsURI>/<version> (standard loop now; regenerates the model)");

		setControl(root);
		validate();
	}

	private void validate() {
		boolean ok = !livingEcore.getText().trim().isEmpty() && !baselineVersion.getText().trim().isEmpty();
		setErrorMessage(ok ? null : "Ecore and baseline version are required.");
		setPageComplete(ok);
	}

	String livingEcore() {
		return livingEcore.getText().trim();
	}

	String baselineVersion() {
		return baselineVersion.getText().trim();
	}

	String projectName() {
		return projectName.getText().trim();
	}

	boolean reversion() {
		return reversion.getSelection();
	}
}
