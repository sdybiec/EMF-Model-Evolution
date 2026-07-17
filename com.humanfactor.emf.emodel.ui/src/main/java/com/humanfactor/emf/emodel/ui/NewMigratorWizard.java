package com.humanfactor.emf.emodel.ui;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.wizard.WizardPage;

import com.humanfactor.emf.tools.EModelSettings;
import com.humanfactor.emf.tools.EvolutionWiringEngine;
import com.humanfactor.emf.tools.MigratorScaffold;
import com.humanfactor.emf.tools.MigratorSpec;
import com.humanfactor.emf.tools.ModelDiscovery;
import com.humanfactor.emf.tools.SchemaDiffEngine;
import com.humanfactor.emf.tools.SchemaDelta;

/**
 * The <b>New Migrator</b> wizard: scaffold the copier + migrator for a version step, previewing the
 * schema delta the engines compute. Source/target come from the discovered versions; Finish is thin
 * over {@link MigratorScaffold} (generate, or reconcile when the copier already exists).
 */
public class NewMigratorWizard extends EModelWizardBase {

	private MigratorPage page;

	public NewMigratorWizard() {
		setWindowTitle("Cambium — New EModel Migrator");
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
		try {
			EModelSettings s = context().settings();
			MigratorSpec spec = new MigratorSpec()
					.setModelName(s.get(EModelSettings.MODEL_NAME))
					.setSourceVersion(page.source())
					.setTargetVersion(page.target())
					.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
					.setNsUriBase(s.get(EModelSettings.NS_URI_BASE));
			if (page.autoDetectRenames()) {
				applyDetectedRenames(spec, s);
			}
			List<Path> written = MigratorScaffold.generate(spec, context().outputDir(), false);
			boolean wired = false;
			if (page.wirePluginXml()) {
				Path pluginXml = context().root().resolve(page.pluginXmlPath());
				EvolutionWiringEngine.Result wiring = EvolutionWiringEngine.wire(pluginXml,
						EvolutionWiringEngine.wiringSpecFor(spec));
				wired = wiring.isChanged();
			}
			context().refresh();
			if (written.isEmpty() && !wired) {
				page.setMessage("Nothing written — the copier/migrator already exist and plugin.xml was already wired "
						+ "(use Reconcile to update generated code).", WizardPage.WARNING);
				return false;
			}
			return true;
		} catch (Exception e) {
			page.setErrorMessage("New migrator failed: " + e.getMessage());
			return false;
		}
	}

	/** Runs the chosen rename matcher over the two Ecores and bakes the detected renames into the spec. */
	private void applyDetectedRenames(MigratorSpec spec, EModelSettings s) throws Exception {
		String model = s.get(EModelSettings.MODEL_NAME);
		String base = s.get(EModelSettings.MODEL_FILE_BASE_NAME);
		String host = context().host();
		Path srcEcore = com.humanfactor.emf.tools.ModelDiscovery.findVersionEcore(context().modelDir(), host, model,
				page.source(), base);
		Path tgtEcore = com.humanfactor.emf.tools.ModelDiscovery.findVersionEcore(context().modelDir(), host, model,
				page.target(), base);
		if (srcEcore == null || tgtEcore == null) {
			return;
		}
		com.humanfactor.emf.tools.RenameDetector detector = com.humanfactor.emf.tools.RenameDetector
				.forName(page.renameMatcher());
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
		setTitle("Cambium: New Migrator");
		setDescription("Scaffold the copier + migrator for a version step; the delta is previewed below.");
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
		String[] versions = discoverVersions();
		new Label(root, SWT.NONE).setText("Source version");
		source = combo(root, versions, versions.length > 1 ? versions.length - 2 : 0);
		new Label(root, SWT.NONE).setText("Target version");
		target = combo(root, versions, versions.length > 0 ? versions.length - 1 : 0);

		Label pl = new Label(root, SWT.NONE);
		pl.setText("Schema delta");
		pl.setLayoutData(new GridData(SWT.LEFT, SWT.TOP, false, false, 2, 1));
		preview = new Text(root, SWT.BORDER | SWT.MULTI | SWT.V_SCROLL | SWT.READ_ONLY | SWT.WRAP);
		GridData pd = new GridData(SWT.FILL, SWT.FILL, true, true, 2, 1);
		pd.heightHint = 160;
		preview.setLayoutData(pd);

		createRenameControls(root);
		createPluginXmlControls(root);

		setControl(root);
		refreshPreview();
	}

	/** The rename-matcher chooser; {@code compare} is enabled only when EMF Compare is on the classpath. */
	private void createRenameControls(Composite parent) {
		boolean compareAvailable = com.humanfactor.emf.tools.RenameDetector.availableNames().stream()
				.anyMatch(n -> n.equalsIgnoreCase("compare"));

		autoDetect = new Button(parent, SWT.CHECK);
		autoDetect.setText("Detect renames and bake them in as declarations");
		autoDetect.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));

		new Label(parent, SWT.NONE).setText("Rename matcher");
		Composite radios = new Composite(parent, SWT.NONE);
		radios.setLayout(new GridLayout(3, false));
		heuristic = new Button(radios, SWT.RADIO);
		heuristic.setText("heuristic");
		heuristic.setSelection(true);
		compare = new Button(radios, SWT.RADIO);
		compare.setText("compare");
		compare.setEnabled(compareAvailable);
		compare.setToolTipText(compareAvailable ? "EMF Compare proximity matcher"
				: "Requires EMF Compare (the emodel-tools-compare bundle) to be installed.");
		all = new Button(radios, SWT.RADIO);
		all.setText("all");
		all.setEnabled(compareAvailable);
		all.setToolTipText(compareAvailable ? "Run every matcher and union the results"
				: "Requires EMF Compare; with only the heuristic present it equals 'heuristic'.");
	}

	/** Opt-in to register the migrator (and bump the terminal uri) in the project's plugin.xml. */
	private void createPluginXmlControls(Composite parent) {
		wirePluginXml = new Button(parent, SWT.CHECK);
		wirePluginXml.setText("Register the migrator in plugin.xml (and bump the terminal evolution uri)");
		wirePluginXml.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));

		new Label(parent, SWT.NONE).setText("plugin.xml (project-relative)");
		pluginXmlPath = new Text(parent, SWT.BORDER);
		pluginXmlPath.setText("plugin.xml");
		pluginXmlPath.setEnabled(false);
		pluginXmlPath.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		wirePluginXml.addListener(SWT.Selection, e -> pluginXmlPath.setEnabled(wirePluginXml.getSelection()));
	}

	private String[] discoverVersions() {
		try {
			List<String> v = ModelDiscovery.findVersions(context.modelDir(), context.host(),
					context.setting(EModelSettings.MODEL_NAME, ""));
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
		setErrorMessage(ok ? null : "Pick distinct source and target versions.");
		setPageComplete(ok);
		if (!ok || preview == null) {
			return;
		}
		try {
			String model = context.setting(EModelSettings.MODEL_NAME, "");
			String base = context.setting(EModelSettings.MODEL_FILE_BASE_NAME, "");
			Path se = ModelDiscovery.findVersionEcore(context.modelDir(), context.host(), model, src, base);
			Path te = ModelDiscovery.findVersionEcore(context.modelDir(), context.host(), model, tgt, base);
			if (se == null || te == null) {
				preview.setText("(ecore not found for one of the selected versions)");
				return;
			}
			SchemaDelta delta = SchemaDiffEngine.diff(se, te, true);
			preview.setText(delta.isEmpty() ? "(no structural changes)" : delta.render());
		} catch (Exception e) {
			preview.setText("preview unavailable: " + e.getMessage());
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
