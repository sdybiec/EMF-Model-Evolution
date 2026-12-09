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

import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.identity.LegacyAliases;
import com.humanfactor.emf.tools.project.ModelIntrospector;
import com.humanfactor.emf.tools.project.GenmodelDiscovery;
import com.humanfactor.emf.tools.project.ModelIntrospector.ModelFacts;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjectContext;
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
	private boolean recommendReversion;

	public AdoptWizard() {
		setWindowTitle(Messages.adopt_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-adopt.svg"));
	}

	/** Pre-fills the Existing-Ecore field (e.g. from an {@code .ecore} popup action). */
	public void setInitialEcore(String projectRelativePath) {
		this.initialEcore = projectRelativePath;
	}

	/**
	 * Pre-selects the recommended Strategy B (reversion) rather than the default Strategy A (keep) — used by
	 * the Start Here front door, which paves the recommended default. The user can still switch on the page.
	 */
	public void setRecommendReversion(boolean recommend) {
		this.recommendReversion = recommend;
	}

	@Override
	public void addPages() {
		page = new AdoptPage(context(), initialEcore, recommendReversion);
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
		String enteredBasePackage = page.basePackage();
		String enteredProject = page.projectName();
		String outputFolder = page.outputFolder();
		String modelFolder = page.modelFolder();
		String[] warnNsUri = { null };
		if (!runOutcome(page, context().project(), Messages.progress_adopt, Messages.adopt_windowTitle,
				Messages.adopt_error_failed, monitor -> {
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

			boolean versionFreeBaseline = AdoptionScaffold.isVersionFree(facts.getNsURI());
			String versionPrefix = AdoptionScaffold.versionPrefix(facts.getNsURI(), facts.getNsUriBase());
			String model = facts.getModelName();
			// The developer's Base package field wins (pre-filled from the genmodel or derived from the nsURI when
			// there is no genmodel), so a dynamic Ecore-only adopt still records a base package; fall back to the
			// introspected value only if the field somehow came through empty.
			String base = enteredBasePackage.isEmpty() ? facts.getBasePackage() : enteredBasePackage;
			String project = enteredProject.isEmpty() ? AdoptionScaffold.lastSegment(versionPrefix)
					: enteredProject;

			// Generate into the project's own Java source folder (detected/entered), not the Maven default,
			// so the copier/builder land on the build path of a standard EMF/PDE project too. A version-free
			// tip (Strategy A) is declared at the baseline so it is still a versioned EModel in the evolution.
			Path outDir = outputFolder.isEmpty() ? context().outputDir() : context().root().resolve(outputFolder);
			AdoptionScaffold.generateBaseCopier(model, base, versionPrefix, outDir, false);
			// When the genmodel generates a <Model>ResourceImpl, the overlay defers the save options that
			// Resource owns (encoding) to it rather than overriding them during migration.
			boolean generatesResource = genmodelOrNull != null
					&& GenmodelDiscovery.generatesResourceClasses(genmodelOrNull);
			AdoptionScaffold.generateEvolutionOverlay(model, base, outDir, false, generatesResource);
			AdoptionScaffold.generateEvolutionBuilder(model, base, versionPrefix, facts.getModelFileBaseName(),
					baseline, project, outDir, false, versionFreeBaseline);

			EModelSettings s = context().settings();
			s.set(EModelSettings.MODEL_NAME, model).set(EModelSettings.BASE_PACKAGE, base)
					.set(EModelSettings.NS_URI_BASE, facts.getNsUriBase())
					.set(EModelSettings.HOST, facts.getHost())
					.set(EModelSettings.MODEL_FILE_BASE_NAME, facts.getModelFileBaseName())
					.set(EModelSettings.BASELINE_VERSION, baseline)
					.set(EModelSettings.NS_URI_STRATEGY, reversion ? "reversion" : "keep")
					.set(EModelSettings.PROJECT_NAME, project);
			// A brown-field model whose nsURI segment (the packageId) is not the model name — e.g. the EMF
			// sample's '.../extlibrary.ecore/<version>' vs model 'EXTLibrary' — records that segment so
			// new-migrator / freeze-and-bump reconstruct <base>/<segment>/<version> instead of assuming the
			// segment is the model name. Green-field projects (segment == model name) leave it unset.
			String nsUriSegment = AdoptionScaffold.lastSegment(versionPrefix);
			if (!nsUriSegment.equals(model)) {
				s.set(EModelSettings.NS_URI_SEGMENT, nsUriSegment);
			}
			// Persist the resolved layout so freeze-and-bump / new-migrator / the builder all agree with it.
			if (!outputFolder.isEmpty()) {
				s.set(EModelSettings.OUTPUT_DIRECTORY, outputFolder);
			}
			if (!modelFolder.isEmpty()) {
				s.set(EModelSettings.MODEL_DIRECTORY, modelFolder);
			}
			if (legacyNsUri != null) {
				s.set(EModelSettings.LEGACY_NS_URI, LegacyAliases.format(legacyNsUri, baseline));
			}
			context().saveSettings();
			addNature(context().project(), EModelNature.NATURE_ID);
			// PDE: make sure the model folder ships in the bundle, and that the generated copier/builder's
			// framework bundles are on Require-Bundle so they resolve (both no-op for a Maven project).
			PdeBuildProperties.ensure(context().root(), modelFolder, null);
			PdeManifest.ensureFrameworkRequireBundle(context().root());
			context().refresh();

			if (legacyNsUri != null) {
				warnNsUri[0] = facts.getNsURI();
			}
		})) {
			return false;
		}
		if (warnNsUri[0] != null) {
			// The next steps after a re-version. A message set on the page would vanish as the wizard closes.
			org.eclipse.jface.dialogs.MessageDialog.openWarning(getShell(), Messages.adopt_windowTitle,
					NLS.bind(Messages.adopt_warn_reversioned, warnNsUri[0]));
		}
		return true;
	}

}

class AdoptPage extends WizardPage {

	private final EModelProjectContext context;
	private final String initialEcore;
	private Text livingEcore;
	private Text baselineVersion;
	private Text basePackage;
	private Text projectName;
	private Text outputFolder;
	private Text modelFolder;
	private Button keep;
	private Button reversion;
	private final boolean recommendReversion;
	private boolean noEcoreCandidate;
	private boolean userChoseStrategy;
	private boolean userEditedBasePackage;
	private boolean settingBasePackage;

	AdoptPage(EModelProjectContext context, String initialEcore, boolean recommendReversion) {
		super("adopt");
		this.context = context;
		this.initialEcore = initialEcore;
		this.recommendReversion = recommendReversion;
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
		livingEcore.addModifyListener(e -> {
			validate();
			updateStrategyForEcore();
			updateBasePackageForEcore();
		});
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

		// The base Java package the generated copiers/builder/runtime live under. Pre-filled from the genmodel
		// (or derived from the nsURI when there is no genmodel), so a dynamic Ecore-only model still records one;
		// editable, and a manual edit stops the pre-fill from overriding it.
		new Label(root, SWT.NONE).setText(Messages.adopt_field_basePackage);
		basePackage = new Text(root, SWT.BORDER);
		basePackage.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		basePackage.addModifyListener(e -> {
			if (!settingBasePackage) {
				userEditedBasePackage = true;
			}
			validate();
		});

		new Label(root, SWT.NONE).setText(Messages.adopt_field_projectToScan);
		projectName = new Text(root, SWT.BORDER);
		projectName.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		projectName.setText(context.project().getName());

		// Where the generated copier/builder are written (the project's Java source folder) and where its
		// Ecores live — detected from the project's layout so a standard EMF/PDE plug-in (src/, model/) is
		// handled as cleanly as a Maven project. Seeded below, once the Ecore field is known.
		new Label(root, SWT.NONE).setText(Messages.adopt_field_outputFolder);
		outputFolder = new Text(root, SWT.BORDER);
		outputFolder.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		new Label(root, SWT.NONE).setText(Messages.adopt_field_modelFolder);
		modelFolder = new Text(root, SWT.BORDER);
		modelFolder.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		new Label(root, SWT.NONE).setText(Messages.adopt_field_baselineIdentity);
		Composite radios = new Composite(root, SWT.NONE);
		radios.setLayout(new GridLayout(1, false));
		keep = new Button(radios, SWT.RADIO);
		keep.setText(Messages.adopt_radio_keep);
		keep.setToolTipText(Messages.adopt_radio_keep_tooltip);
		reversion = new Button(radios, SWT.RADIO);
		reversion.setText(Messages.adopt_radio_reversion);
		reversion.setToolTipText(Messages.adopt_radio_reversion_tooltip);
		// Initial default; refined by updateStrategyForEcore() once the nsURI is known (version-free -> recommend
		// B, already-versioned -> force A). A manual click stops the auto-default from overriding the developer.
		keep.setSelection(!recommendReversion);
		reversion.setSelection(recommendReversion);
		keep.addListener(SWT.Selection, e -> userChoseStrategy = true);
		reversion.addListener(SWT.Selection, e -> userChoseStrategy = true);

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

		seedOutputAndModelFolders();

		org.eclipse.ui.PlatformUI.getWorkbench().getHelpSystem()
				.setHelp(root, "com.humanfactor.emf.emodel.ui.adopt_wizard");
		setControl(root);
		validate();
	}

	private void validate() {
		boolean hasEcore = !livingEcore.getText().trim().isEmpty();
		boolean hasBaseline = !baselineVersion.getText().trim().isEmpty();
		boolean hasBasePackage = basePackage != null && !basePackage.getText().trim().isEmpty();
		if (!hasEcore && noEcoreCandidate) {
			setErrorMessage(Messages.ecore_error_noneFound);
			setPageComplete(false);
			return;
		}
		boolean ok = hasEcore && hasBaseline && hasBasePackage;
		setErrorMessage(ok ? null : Messages.adopt_validate_required);
		setPageComplete(ok);
	}

	/**
	 * Drives the Strategy A/B choice from the selected Ecore's nsURI. A <b>version-free</b> nsURI can't
	 * freeze-and-bump until it is re-versioned, so Strategy B is recommended (pre-selected) while A stays
	 * available for a genuine keep-the-identity adoption. An <b>already-versioned</b> nsURI has nothing to
	 * re-version — B would only double-version it — so B is disabled and A (already evolvable) is forced.
	 * A manual radio click ({@link #userChoseStrategy}) freezes the choice so re-seeding does not fight the
	 * developer; an unreadable/incomplete Ecore path leaves the radios as they are.
	 */
	private void updateStrategyForEcore() {
		if (keep == null || reversion == null) {
			return; // radios not built yet
		}
		Boolean versionFree = versionFreeOfSelectedEcore();
		if (versionFree == null) {
			return;
		}
		if (versionFree) {
			reversion.setEnabled(true);
			reversion.setToolTipText(Messages.adopt_radio_reversion_tooltip);
			if (!userChoseStrategy) {
				reversion.setSelection(true);
				keep.setSelection(false);
			}
		} else {
			reversion.setEnabled(false);
			reversion.setToolTipText(Messages.adopt_radio_reversion_tooltip_versioned);
			reversion.setSelection(false);
			keep.setSelection(true);
		}
	}

	/**
	 * Pre-fills the Base package field from the selected Ecore: the genmodel's {@code basePackage}, or — for a
	 * dynamic (Ecore-only) model — one derived from the nsURI, so the field is never empty. Leaves it alone once
	 * the developer has edited it, or when the Ecore can't be introspected.
	 */
	private void updateBasePackageForEcore() {
		if (basePackage == null || userEditedBasePackage) {
			return;
		}
		String rel = livingEcore.getText().trim();
		if (rel.isEmpty()) {
			return;
		}
		try {
			java.nio.file.Path ecore = context.root().resolve(rel);
			if (!java.nio.file.Files.isRegularFile(ecore)) {
				return;
			}
			java.nio.file.Path genmodel = ecore.resolveSibling(
					ecore.getFileName().toString().replaceAll("\\.ecore$", ".genmodel"));
			ModelFacts facts = ModelIntrospector.introspect(ecore,
					java.nio.file.Files.isRegularFile(genmodel) ? genmodel : null);
			setBasePackageText(facts.getBasePackage());
		} catch (Exception ignored) {
			// leave the field as-is if the Ecore can't be introspected yet
		}
	}

	/** Sets the Base package field without tripping the user-edited flag (the modify listener guards on this). */
	private void setBasePackageText(String value) {
		settingBasePackage = true;
		basePackage.setText(value == null ? "" : value);
		settingBasePackage = false;
	}

	/** Whether the selected Ecore's root nsURI is version-free; {@code null} when the path can't be read. */
	private Boolean versionFreeOfSelectedEcore() {
		String rel = livingEcore.getText().trim();
		if (rel.isEmpty()) {
			return null;
		}
		try {
			java.nio.file.Path ecore = context.root().resolve(rel);
			if (!java.nio.file.Files.isRegularFile(ecore)) {
				return null;
			}
			String xml = new String(java.nio.file.Files.readAllBytes(ecore),
					java.nio.charset.StandardCharsets.UTF_8);
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("nsURI\\s*=\\s*\"([^\"]*)\"").matcher(xml);
			return m.find() ? Boolean.valueOf(AdoptionScaffold.isVersionFree(m.group(1))) : null;
		} catch (Exception unreadable) {
			return null;
		}
	}

	String livingEcore() {
		return livingEcore.getText().trim();
	}

	String baselineVersion() {
		return baselineVersion.getText().trim();
	}

	String basePackage() {
		return basePackage.getText().trim();
	}

	String projectName() {
		return projectName.getText().trim();
	}

	String outputFolder() {
		return outputFolder.getText().trim();
	}

	String modelFolder() {
		return modelFolder.getText().trim();
	}

	boolean reversion() {
		return reversion.getSelection();
	}

	/**
	 * Seeds the Java-source and model folders from the project's actual layout: an existing setting wins
	 * (a re-adopt keeps the earlier choice); otherwise {@link com.humanfactor.emf.tools.project.ProjectLayout}
	 * detects them from the selected Ecore's genmodel / {@code .classpath} (falling back to the Maven
	 * convention). The developer can still override either field.
	 */
	private void seedOutputAndModelFolders() {
		String detectedOutput = "src/main/java";
		String detectedModel = "src/main/resources/model";
		String ecoreRel = livingEcore.getText().trim();
		if (!ecoreRel.isEmpty()) {
			try {
				java.nio.file.Path root = context.root();
				java.nio.file.Path ecore = root.resolve(ecoreRel);
				java.nio.file.Path genmodel = ecore.resolveSibling(
						ecore.getFileName().toString().replaceAll("\\.ecore$", ".genmodel"));
				detectedOutput = com.humanfactor.emf.tools.project.ProjectLayout.resolveOutputDirectory(root,
						java.nio.file.Files.isRegularFile(genmodel) ? genmodel : null, null, detectedOutput);
				detectedModel = com.humanfactor.emf.tools.project.ProjectLayout.resolveModelDirectory(root, ecore, detectedModel);
			} catch (Exception ignored) {
				// detection is best-effort; the developer can still type the folders
			}
		}
		outputFolder.setText(context.setting(com.humanfactor.emf.tools.project.EModelSettings.OUTPUT_DIRECTORY, detectedOutput));
		modelFolder.setText(context.setting(com.humanfactor.emf.tools.project.EModelSettings.MODEL_DIRECTORY, detectedModel));
	}
}
