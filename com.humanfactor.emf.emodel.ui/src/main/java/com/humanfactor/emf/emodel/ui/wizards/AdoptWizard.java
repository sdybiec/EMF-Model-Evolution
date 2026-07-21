package com.humanfactor.emf.emodel.ui.wizards;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.osgi.util.NLS;

import com.humanfactor.emf.tools.AdoptionScaffold;
import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.ModelIntrospector;
import com.humanfactor.emf.tools.ModelIntrospector.ModelFacts;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.nature.EModelNature;

/**
 * The <b>Adopt (Add EModel Evolution)</b> wizard — the brown-field on-ramp. It detects an existing
 * model, presents the Strategy A/B baseline decision, and additively scaffolds (base copier +
 * evolution builder) — re-versioning the nsURI under Strategy B. Thin over {@link ModelIntrospector}
 * and {@link AdoptionScaffold}; the same engines the {@code adopt} goal uses.
 */
public class AdoptWizard extends EModelWizardBase {

	private AdoptPage page;
	private String initialEcore;

	public AdoptWizard() {
		setWindowTitle(Messages.adopt_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-adopt.svg"));
	}

	/** Pre-fills the Existing-Ecore field (e.g. from an {@code .ecore} popup action). */
	public void setInitialEcore(String projectRelativePath) {
		this.initialEcore = projectRelativePath;
	}

	@Override
	public void addPages() {
		page = new AdoptPage(context(), initialEcore);
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		if (context() == null) {
			return false;
		}
		// Read every widget value on the UI thread; EngineProgress.run forks a worker thread, where any SWT
		// widget access throws "Invalid thread access".
		String livingEcoreRel = page.livingEcore();
		String baseline = page.baselineVersion();
		boolean reversion = page.reversion();
		String enteredProject = page.projectName();
		String[] warnNsUri = { null };
		Throwable t = EngineProgress.run(getContainer(), Messages.progress_adopt, monitor -> {
			Path ecore = context().root().resolve(livingEcoreRel);
			Path genmodel = ecore.resolveSibling(livingEcoreRel
					.substring(livingEcoreRel.lastIndexOf('/') + 1).replaceAll("\\.ecore$", ".genmodel"));
			Path genmodelOrNull = Files.isRegularFile(genmodel) ? genmodel : null;

			ModelFacts facts = ModelIntrospector.introspect(ecore, genmodelOrNull);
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
			String project = enteredProject.isEmpty() ? AdoptionScaffold.lastSegment(versionPrefix)
					: enteredProject;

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
				warnNsUri[0] = facts.getNsURI();
			}
		});
		if (t instanceof InterruptedException) {
			return false;
		}
		if (t != null) {
			String message = NLS.bind(Messages.adopt_error_failed, EModelStatus.describe(t));
			EModelStatus.log(message, t);
			page.setErrorMessage(message);
			return false;
		}
		if (warnNsUri[0] != null) {
			page.setMessage(NLS.bind(Messages.adopt_warn_reversioned, warnNsUri[0]), WizardPage.WARNING);
		}
		return true;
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
	private final String initialEcore;
	private Text livingEcore;
	private Text baselineVersion;
	private Text projectName;
	private Button keep;
	private Button reversion;
	private boolean noEcoreCandidate;

	AdoptPage(EModelProjectContext context, String initialEcore) {
		super("adopt");
		this.context = context;
		this.initialEcore = initialEcore;
		setTitle(Messages.adopt_pageTitle);
		setDescription(Messages.adopt_pageDescription);
	}

	public void createControl(Composite parent) {
		Composite root = new Composite(parent, SWT.NONE);
		root.setLayout(new GridLayout(2, false));
		if (context == null) {
			setErrorMessage(Messages.adopt_validate_selectProject);
			setControl(root);
			setPageComplete(false);
			return;
		}
		new Label(root, SWT.NONE).setText(Messages.adopt_field_existingEcore);
		Composite ecoreRow = new Composite(root, SWT.NONE);
		ecoreRow.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout ecoreLayout = new GridLayout(2, false);
		ecoreLayout.marginWidth = 0;
		ecoreLayout.marginHeight = 0;
		ecoreRow.setLayout(ecoreLayout);
		livingEcore = new Text(ecoreRow, SWT.BORDER);
		livingEcore.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		livingEcore.addModifyListener(e -> validate());
		Button browse = new Button(ecoreRow, SWT.PUSH);
		browse.setText(Messages.ecore_browse_button);
		browse.addListener(SWT.Selection, e -> {
			String picked = EcoreProjectFiles.browse(getShell(), context.project());
			if (picked != null) {
				livingEcore.setText(picked);
			}
		});

		new Label(root, SWT.NONE).setText(Messages.adopt_field_baselineVersion);
		baselineVersion = new Text(root, SWT.BORDER);
		baselineVersion.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		baselineVersion.setText("1.0.0");
		baselineVersion.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText(Messages.adopt_field_projectToScan);
		projectName = new Text(root, SWT.BORDER);
		projectName.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		projectName.setText(context.project().getName());

		new Label(root, SWT.NONE).setText(Messages.adopt_field_baselineIdentity);
		Composite radios = new Composite(root, SWT.NONE);
		radios.setLayout(new GridLayout(1, false));
		keep = new Button(radios, SWT.RADIO);
		keep.setText(Messages.adopt_radio_keep);
		keep.setToolTipText(Messages.adopt_radio_keep_tooltip);
		keep.setSelection(true);
		reversion = new Button(radios, SWT.RADIO);
		reversion.setText(Messages.adopt_radio_reversion);
		reversion.setToolTipText(Messages.adopt_radio_reversion_tooltip);

		// A fuller explanation of the two baseline-identity strategies, wrapped under the radios.
		new Label(root, SWT.NONE); // column-1 spacer
		Label help = new Label(root, SWT.WRAP);
		help.setText(Messages.adopt_baselineIdentity_help);
		GridData helpData = new GridData(SWT.FILL, SWT.TOP, true, false);
		helpData.widthHint = 420;
		help.setLayoutData(helpData);

		// Seed the Ecore field by scanning the project for a candidate (error if none is found). Done
		// after every widget exists, so the livingEcore modify listener's validate() sees them all.
		if (initialEcore != null && !initialEcore.trim().isEmpty()) {
			livingEcore.setText(initialEcore.trim());
		} else {
			List<String> candidates = EcoreProjectFiles.scan(context.project());
			if (candidates.isEmpty()) {
				noEcoreCandidate = true;
			} else {
				livingEcore.setText(candidates.get(0));
			}
		}

		org.eclipse.ui.PlatformUI.getWorkbench().getHelpSystem()
				.setHelp(root, "com.humanfactor.emf.emodel.ui.adopt_wizard");
		setControl(root);
		validate();
	}

	private void validate() {
		boolean hasEcore = !livingEcore.getText().trim().isEmpty();
		boolean hasBaseline = !baselineVersion.getText().trim().isEmpty();
		if (!hasEcore && noEcoreCandidate) {
			setErrorMessage(Messages.ecore_error_noneFound);
			setPageComplete(false);
			return;
		}
		boolean ok = hasEcore && hasBaseline;
		setErrorMessage(ok ? null : Messages.adopt_validate_required);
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
