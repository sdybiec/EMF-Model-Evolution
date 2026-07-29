package com.humanfactor.emf.emodel.ui.wizards;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.osgi.util.NLS;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.EvolutionWiringEngine;
import com.humanfactor.emf.tools.MigratorScaffold;
import com.humanfactor.emf.tools.MigratorSpec;
import com.humanfactor.emf.tools.ModelDiscovery;
import com.humanfactor.emf.tools.SchemaDiffEngine;
import com.humanfactor.emf.tools.SchemaDelta;

import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.preferences.CambiumPreferences;

/**
 * The <b>New Migrator</b> wizard: scaffold the copier + migrator for a version step, previewing the
 * schema delta the engines compute. Source/target come from the discovered versions; Finish is thin
 * over {@link MigratorScaffold} (generate, or reconcile when the copier already exists).
 */
public class NewMigratorWizard extends EModelWizardBase {

	private MigratorPage page;

	public NewMigratorWizard() {
		setWindowTitle(Messages.migrator_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-new-migrator.svg"));
	}

	@Override
	public void addPages() {
		page = new MigratorPage(context());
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
		// Read every widget value on the UI thread; EngineProgress.run forks a worker thread, where any SWT
		// widget access throws "Invalid thread access".
		String source = page.source();
		String target = page.target();
		boolean autoDetectRenames = page.autoDetectRenames();
		String renameMatcher = page.renameMatcher();
		boolean wirePluginXml = page.wirePluginXml();
		String pluginXmlPath = page.pluginXmlPath();
		boolean[] nothingChanged = { false };
		// Option B split routing (mirrors Freeze and Bump): the copier/migrator + their plugin.xml registration
		// belong in the MIGRATION project, under its base package — not this living project. Undo must snapshot
		// wherever the files land, so resolve the target project up front. All via the shared EModelProjectContext
		// derivations, so new-migrator, freeze-and-bump and Open Copier/Migrator agree on the location.
		IProject migProject = context().migrationProject();
		boolean split = migProject != null && context().isSplit();
		IProject undoTarget = split ? migProject : context().project();
		Throwable t = EngineProgress.runUndoable(getContainer(), undoTarget, Messages.progress_migrator,
				Messages.migrator_windowTitle, monitor -> {
			EModelProjectContext ctx = context();
			EModelSettings s = ctx.settings();
			MigratorSpec spec = new MigratorSpec()
					.setModelName(s.get(EModelSettings.MODEL_NAME))
					.setSourceVersion(source)
					.setTargetVersion(target)
					// On a split the migrator lives in the migration bundle under its package; else the shared base.
					.setBasePackage(split ? ctx.migrationBasePackage() : s.get(EModelSettings.BASE_PACKAGE))
					.setNsUriBase(s.get(EModelSettings.NS_URI_BASE))
					// Brown-field: the nsURI segment (packageId) is not the model name; adopt recorded it so
					// the migrator's source/target nsURIs match the corpus. Null (green-field) keeps the default.
					.setNsUriSegment(s.get(EModelSettings.NS_URI_SEGMENT));
			if (autoDetectRenames) {
				applyDetectedRenames(spec, s, source, target, renameMatcher);
			}
			if (monitor.isCanceled()) {
				throw new InterruptedException();
			}
			List<Path> written = MigratorScaffold.generate(spec, split ? ctx.copierOutputDir() : ctx.outputDir(), false);
			boolean wired = false;
			if (wirePluginXml) {
				// The emodel_migrator extension must go in the bundle that owns the migrator class: the migration
				// bundle's plugin.xml on a split, else this project's (the user-chosen path).
				Path pluginXml = split ? ctx.pluginXmlIn(migProject) : ctx.root().resolve(pluginXmlPath);
				EvolutionWiringEngine.Result wiring = EvolutionWiringEngine.wire(pluginXml,
						EvolutionWiringEngine.wiringSpecFor(spec));
				wired = wiring.isChanged();
				// PDE: ship the wired plugin.xml in the bundle (the migration bundle has no model/ corpus).
				if (split) {
					PdeBuildProperties.ensure(pluginXml.getParent(), null, pluginXml.getFileName().toString());
				} else {
					PdeBuildProperties.ensure(ctx.root(),
							ctx.setting(EModelSettings.MODEL_DIRECTORY, "src/main/resources/model"), pluginXmlPath);
				}
			}
			ctx.refresh();
			if (split) {
				migProject.refreshLocal(org.eclipse.core.resources.IResource.DEPTH_INFINITE, null);
			}
			nothingChanged[0] = written.isEmpty() && !wired;
		});
		if (t instanceof InterruptedException) {
			return false;
		}
		if (t != null) {
			String message = NLS.bind(Messages.migrator_error_failed, EModelStatus.describe(t));
			EModelStatus.log(message, t);
			page.setErrorMessage(message);
			return false;
		}
		if (nothingChanged[0]) {
			page.setMessage(Messages.migrator_warn_nothing, WizardPage.WARNING);
			return false;
		}
		return true;
	}

	/**
	 * Runs the chosen rename matcher over the two Ecores and bakes the detected renames into the spec.
	 * Takes the source/target versions and matcher name as values (captured on the UI thread), since it
	 * runs on the forked worker thread where reading the page's SWT widgets would be illegal.
	 */
	private void applyDetectedRenames(MigratorSpec spec, EModelSettings s, String source, String target,
			String renameMatcher) throws Exception {
		String segment = context().corpusSegment();
		String base = s.get(EModelSettings.MODEL_FILE_BASE_NAME);
		String host = context().host();
		Path srcEcore = com.humanfactor.emf.tools.ModelDiscovery.findVersionEcore(context().modelDir(), host, segment,
				source, base);
		Path tgtEcore = com.humanfactor.emf.tools.ModelDiscovery.findVersionEcore(context().modelDir(), host, segment,
				target, base);
		if (srcEcore == null || tgtEcore == null) {
			return;
		}
		com.humanfactor.emf.tools.RenameDetector detector = com.humanfactor.emf.tools.RenameDetector
				.forName(renameMatcher);
		com.humanfactor.emf.tools.DetectedRenames detected = detector.detect(srcEcore, tgtEcore);
		detected.applyTo(spec);
	}
}

class MigratorPage extends WizardPage {

	private final EModelProjectContext context;
	private Combo source;
	private Combo target;
	private Text preview;
	private Button autoDetect;
	private Button heuristic;
	private Button compare;
	private Button all;
	private Button wirePluginXml;
	private Text pluginXmlPath;

	MigratorPage(EModelProjectContext context) {
		super("newMigrator");
		this.context = context;
		setTitle(Messages.migrator_pageTitle);
		setDescription(Messages.migrator_pageDescription);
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
		String[] versions = discoverVersions();
		new Label(root, SWT.NONE).setText(Messages.migrator_field_sourceVersion);
		source = combo(root, versions, versions.length > 1 ? versions.length - 2 : 0);
		new Label(root, SWT.NONE).setText(Messages.migrator_field_targetVersion);
		target = combo(root, versions, versions.length > 0 ? versions.length - 1 : 0);

		Label pl = new Label(root, SWT.NONE);
		pl.setText(Messages.migrator_field_schemaDelta);
		pl.setLayoutData(new GridData(SWT.LEFT, SWT.TOP, false, false, 2, 1));
		preview = new Text(root, SWT.BORDER | SWT.MULTI | SWT.V_SCROLL | SWT.READ_ONLY | SWT.WRAP);
		GridData pd = new GridData(SWT.FILL, SWT.FILL, true, true, 2, 1);
		pd.heightHint = 160;
		preview.setLayoutData(pd);

		createRenameControls(root);
		createPluginXmlControls(root);

		org.eclipse.ui.PlatformUI.getWorkbench().getHelpSystem()
				.setHelp(root, "com.humanfactor.emf.emodel.ui.migrator_wizard");
		setControl(root);
		refreshPreview();
	}

	/** The rename-matcher chooser; {@code compare} is enabled only when EMF Compare is on the classpath. */
	private void createRenameControls(Composite parent) {
		boolean compareAvailable = com.humanfactor.emf.tools.RenameDetector.availableNames().stream()
				.anyMatch(n -> n.equalsIgnoreCase("compare"));

		autoDetect = new Button(parent, SWT.CHECK);
		autoDetect.setText(Messages.migrator_check_detectRenames);
		autoDetect.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));

		new Label(parent, SWT.NONE).setText(Messages.migrator_field_renameMatcher);
		Composite radios = new Composite(parent, SWT.NONE);
		radios.setLayout(new GridLayout(3, false));
		heuristic = new Button(radios, SWT.RADIO);
		heuristic.setText(Messages.migrator_radio_heuristic);
		compare = new Button(radios, SWT.RADIO);
		compare.setText(Messages.migrator_radio_compare);
		compare.setEnabled(compareAvailable);
		compare.setToolTipText(compareAvailable ? Messages.migrator_tooltip_compareAvailable
				: Messages.migrator_tooltip_compareUnavailable);
		all = new Button(radios, SWT.RADIO);
		all.setText(Messages.migrator_radio_all);
		all.setEnabled(compareAvailable);
		all.setToolTipText(compareAvailable ? Messages.migrator_tooltip_allAvailable
				: Messages.migrator_tooltip_allUnavailable);

		// Default the matcher from preferences, falling back to heuristic when compare is unavailable.
		String defMatcher = CambiumPreferences.renameMatcher();
		boolean pickCompare = "compare".equals(defMatcher) && compareAvailable;
		boolean pickAll = "all".equals(defMatcher) && compareAvailable;
		compare.setSelection(pickCompare);
		all.setSelection(pickAll);
		heuristic.setSelection(!pickCompare && !pickAll);
	}

	/** Opt-in to register the migrator (and bump the terminal uri) in the project's plugin.xml. */
	private void createPluginXmlControls(Composite parent) {
		wirePluginXml = new Button(parent, SWT.CHECK);
		wirePluginXml.setText(Messages.check_registerMigrator);
		wirePluginXml.setSelection(CambiumPreferences.wirePluginXml());
		wirePluginXml.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));

		new Label(parent, SWT.NONE).setText(Messages.field_pluginXml);
		pluginXmlPath = new Text(parent, SWT.BORDER);
		pluginXmlPath.setText(EcoreProjectFiles.pluginXml(context.project(), CambiumPreferences.pluginXmlPath()));
		pluginXmlPath.setEnabled(wirePluginXml.getSelection());
		pluginXmlPath.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		wirePluginXml.addListener(SWT.Selection, e -> pluginXmlPath.setEnabled(wirePluginXml.getSelection()));
	}

	private String[] discoverVersions() {
		try {
			List<String> v = ModelDiscovery.findVersions(context.modelDir(), context.host(),
					context.corpusSegment());
			return v.toArray(new String[0]);
		} catch (Exception e) {
			return new String[0];
		}
	}

	private Combo combo(Composite parent, String[] items, int select) {
		Combo c = new Combo(parent, SWT.READ_ONLY | SWT.DROP_DOWN);
		c.setItems(items);
		if (items.length > 0) {
			c.select(Math.max(0, Math.min(select, items.length - 1)));
		}
		c.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		c.addModifyListener(e -> refreshPreview());
		return c;
	}

	private void refreshPreview() {
		String src = source(), tgt = target();
		boolean ok = !src.isEmpty() && !tgt.isEmpty() && !src.equals(tgt);
		setErrorMessage(ok ? null : Messages.migrator_validate_distinct);
		setPageComplete(ok);
		if (!ok || preview == null) {
			return;
		}
		try {
			String segment = context.corpusSegment();
			String base = context.setting(EModelSettings.MODEL_FILE_BASE_NAME, "");
			Path se = ModelDiscovery.findVersionEcore(context.modelDir(), context.host(), segment, src, base);
			Path te = ModelDiscovery.findVersionEcore(context.modelDir(), context.host(), segment, tgt, base);
			if (se == null || te == null) {
				preview.setText(Messages.migrator_preview_ecoreNotFound);
				return;
			}
			SchemaDelta delta = SchemaDiffEngine.diff(se, te, true);
			preview.setText(delta.isEmpty() ? Messages.migrator_preview_noChanges : delta.render());
		} catch (Exception e) {
			preview.setText(NLS.bind(Messages.migrator_preview_unavailable, e.getMessage()));
		}
	}

	String source() {
		return source == null || source.getText() == null ? "" : source.getText().trim();
	}

	String target() {
		return target == null || target.getText() == null ? "" : target.getText().trim();
	}

	boolean autoDetectRenames() {
		return autoDetect != null && autoDetect.getSelection();
	}

	boolean wirePluginXml() {
		return wirePluginXml != null && wirePluginXml.getSelection();
	}

	String pluginXmlPath() {
		String p = pluginXmlPath == null ? null : pluginXmlPath.getText().trim();
		return p == null || p.isEmpty() ? "plugin.xml" : p;
	}

	/** The selected matcher name for {@code RenameDetector.forName}. */
	String renameMatcher() {
		if (compare != null && compare.getSelection()) {
			return "compare";
		}
		if (all != null && all.getSelection()) {
			return "all";
		}
		return "heuristic";
	}
}
