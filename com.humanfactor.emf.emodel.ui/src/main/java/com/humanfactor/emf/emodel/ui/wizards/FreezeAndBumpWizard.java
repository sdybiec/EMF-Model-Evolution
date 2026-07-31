package com.humanfactor.emf.emodel.ui.wizards;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.wizard.WizardPage;

import com.humanfactor.emf.tools.project.EModelSettings;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;

import org.eclipse.osgi.util.NLS;

import com.humanfactor.emf.emodel.ui.EModelCommands;
import com.humanfactor.emf.emodel.ui.EModelImages;
import com.humanfactor.emf.emodel.ui.EModelProjects;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.WorkspaceUri;
import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.codegen.ModelCodeGenerator;
import com.humanfactor.emf.emodel.ui.preferences.CambiumPreferences;

/**
 * The <b>Freeze-and-Bump</b> wizard: snapshot the current schema as the frozen version, bump the
 * living model's nsURI, and scaffold the migrator — in one step. Thin over {@link FreezeAndBumpEngine}.
 */
public class FreezeAndBumpWizard extends EModelWizardBase {

	private FreezeAndBumpPage page;
	private String initialEcore;

	public FreezeAndBumpWizard() {
		setWindowTitle(Messages.freeze_windowTitle);
		setDefaultPageImageDescriptor(EModelImages.wizardBanner("wizard-freeze-and-bump.svg"));
	}

	/** Pre-fills the Living-Ecore field (e.g. from an {@code .ecore} popup action). */
	public void setInitialEcore(String projectRelativePath) {
		this.initialEcore = projectRelativePath;
	}

	@Override
	public void addPages() {
		page = new FreezeAndBumpPage(context(), initialEcore);
		addPage(page);
	}

	@Override
	public boolean performFinish() {
		// Read every widget value here, on the UI thread. EngineProgress.run forks a worker thread for the
		// engine, and any SWT widget access off the UI thread throws "Invalid thread access".
		String livingEcoreRel = page.livingEcore();
		String newVersion = page.newVersion();
		boolean repoint = page.repoint();
		boolean generateCode = page.generateFrozenCode();
		boolean writeEvolution = page.writeEvolution();
		boolean wirePluginXml = page.wirePluginXml();
		String pluginXmlPath = page.pluginXmlPath();
		// Codegen errors are collected (not thrown) so the freeze — which already succeeded — is not rolled
		// back by a downstream generation problem; they are surfaced as a warning after the operation.
		final java.util.List<String> codegenErrors = new java.util.ArrayList<String>();
		if (!runFinish(page, Messages.progress_freeze, Messages.freeze_windowTitle, Messages.freeze_error_failed,
				monitor -> {
			EModelSettings s = context().settings();
			Path root = context().root();
			Path livingEcore = root.resolve(livingEcoreRel);
			Path genmodel = livingEcore.resolveSibling(livingEcoreRel
					.substring(livingEcoreRel.lastIndexOf('/') + 1).replaceAll("\\.ecore$", ".genmodel"));

			// Option B split routing: when the living project's settings name sibling legacy/migration projects
			// (a living/legacy/migration split), freeze the snapshot into the LEGACY project's corpus and
			// scaffold the copier/migrator into the MIGRATION project's source root — not back into the living
			// project. Absent (single-project) -> this project's own model/output dirs (the pre-split behaviour).
			// The split-aware roots come from the shared EModelProjectContext/SplitLayout derivations that
			// Lineage/Check and the other authoring actions use, so freeze can't drift from them.
			boolean split = isSet(s.get(EModelSettings.LEGACY_MODEL_DIRECTORY))
					&& isSet(s.get(EModelSettings.MIGRATION_OUTPUT_DIRECTORY));
			Path modelDirectory = context().corpusInputDir();
			Path outputDirectory = context().copierOutputDir();

			FreezeAndBumpSpec spec = new FreezeAndBumpSpec()
					.setModelName(s.get(EModelSettings.MODEL_NAME))
					.setNewVersion(newVersion)
					.setBasePackage(s.get(EModelSettings.BASE_PACKAGE))
					// Native-PDE split: the migration code lands under the migration bundle's own package (its
					// BSN); Maven/Tycho splits + single-project share the base package. One shared derivation.
					.setMigrationBasePackage(context().migrationBasePackage())
					.setLivingEcore(livingEcore)
					.setLivingGenmodel(Files.isRegularFile(genmodel) ? genmodel : null)
					.setModelDirectory(modelDirectory)
					.setOutputDirectory(outputDirectory)
					.setRepointPrevious(repoint);
			if (split) {
				// Stamp the legacy project's Eclipse source root into each frozen genmodel, so running Generate
				// Model Code / generate-all on it emits the version-stamped types into the LEGACY project rather
				// than the living one (no-op for a dynamic model with no genmodel). The legacy project mirrors
				// the living project's source-folder layout, so reuse OUTPUT_DIRECTORY.
				String legacyProject = s.get(EModelSettings.LEGACY_PROJECT_NAME);
				if (isSet(legacyProject)) {
					String srcDir = context().setting(EModelSettings.OUTPUT_DIRECTORY, "src/main/java");
					spec.setFrozenGenmodelModelDirectory("/" + legacyProject + "/" + srcDir);
					// Re-identify the frozen genmodel as the legacy bundle (via the modelDirectory above) and
					// give it a modern compliance, so codegen writes the legacy Bundle-SymbolicName + a
					// JavaSE-17 execution environment (the framework's) instead of the living model's identity
					// and the EMF sample's stale J2SE-1.5.
					spec.setFrozenGenmodelComplianceLevel("17.0");
				}
			}
			Path migrationPluginXml = null;
			if (wirePluginXml) {
				spec.setPluginXml(root.resolve(pluginXmlPath));
				if (split) {
					// The migrator class lives in the MIGRATION bundle, so its emodel_migrator extension must go
					// in that bundle's plugin.xml — an extension can only load a class from its own bundle. The
					// living bundle keeps the terminal emodel_evolution wiring (its plugin.xml, set above, gets
					// only the uri bump). Resolve the sibling projects + their plugin.xml at the packaging layout
					// via the shared EModelProjectContext derivations.
					IProject migProj = context().migrationProject();
					if (migProj != null) {
						migrationPluginXml = context().pluginXmlIn(migProj);
						spec.setMigrationPluginXml(migrationPluginXml);
					}
					// The frozen version's ecore ships in the LEGACY bundle, so its dynamic_package must be
					// declared in that bundle's plugin.xml for the standalone classpath scan; the engine also
					// advances the living bundle's tip declaration to the new version (and keeps native-PDE
					// bin.includes in step so the file ships).
					IProject legProj = context().legacyProject();
					if (legProj != null) {
						spec.setLegacyPluginXml(context().pluginXmlIn(legProj));
					}
				}
			}
			FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);
			if (wirePluginXml) {
				// PDE: ship the model folder + the newly-wired plugin.xml in the bundle (no-op for Maven).
				PdeBuildProperties.ensure(context().root(),
						context().setting(EModelSettings.MODEL_DIRECTORY, "src/main/resources/model"), pluginXmlPath);
				if (migrationPluginXml != null) {
					// Ship the migration bundle's newly-wired plugin.xml too (its build.properties, PDE only).
					PdeBuildProperties.ensure(migrationPluginXml.getParent(), null,
							migrationPluginXml.getFileName().toString());
				}
			}
			context().refresh();
			// A split freeze writes into the sibling legacy/migration projects (outside context().refresh()'s
			// living project); codegen also needs the frozen genmodel visible before it can resolve it. Refresh
			// the whole workspace up front in both cases.
			boolean workspaceScope = split || generateCode;
			if (workspaceScope) {
				ResourcesPlugin.getWorkspace().getRoot().refreshLocal(IResource.DEPTH_INFINITE, monitor);
			}
			// Automate the frozen version's model code: the scaffolded copier casts to the frozen
			// <model><digits> generated types (e.g. extlibrary100.Book), so they must exist. Run EMF's
			// generator on each frozen genmodel — the IDE / native-PDE equivalent of the Maven codegen goal —
			// so the migration project compiles without a manual Generate Model Code step. A dynamic model
			// froze no genmodel, so this loop is empty there.
			if (generateCode) {
				for (Path frozen : result.getFrozenFiles()) {
					if (frozen.getFileName().toString().endsWith(".genmodel")) {
						Diagnostic diagnostic = ModelCodeGenerator.generate(WorkspaceUri.of(frozen));
						if (diagnostic.getSeverity() == Diagnostic.ERROR) {
							codegenErrors.add(frozen.getFileName() + ": " + ModelCodeGenerator.format(diagnostic));
						}
					}
				}
				// Regenerate the LIVING model code too when the bump advanced its nsURI. Codegen stamps the
				// generated <Prefix>Package.eNS_URI from the .ecore, so a bump that leaves the living code
				// unregenerated ships a stale eNS_URI (the pre-bump version) — the living package then registers
				// under that old nsURI and collides with the frozen package that now legitimately owns it, an
				// opaque ClassCastException at the runtime registry scan (Write Evolution). Regenerating in the
				// same step closes that window; JMerge preserves any @generated NOT hand edits. A dynamic model
				// (no living genmodel) skips this.
				if (result.isBumpApplied() && Files.isRegularFile(genmodel)) {
					Diagnostic diagnostic = ModelCodeGenerator.generate(WorkspaceUri.of(genmodel));
					if (diagnostic.getSeverity() == Diagnostic.ERROR) {
						codegenErrors.add(genmodel.getFileName() + " (living): " + ModelCodeGenerator.format(diagnostic));
					}
				}
				// The frozen genmodel was re-identified as the legacy bundle (modelPluginID + complianceLevel
				// set at freeze time), so codegen already wrote the correct legacy Bundle-SymbolicName + EE —
				// no post-hoc manifest reconcile needed. Bring the freshly-generated .java into the project.
				ResourcesPlugin.getWorkspace().getRoot().refreshLocal(IResource.DEPTH_INFINITE, monitor);
			}
		})) {
			return false;
		}
		// The freeze succeeded; if generating the frozen model code hit errors, warn (don't fail the freeze).
		if (!codegenErrors.isEmpty()) {
			MessageDialog.openWarning(getShell(), Messages.freeze_windowTitle,
					"The freeze completed, but generating the frozen version's model code reported errors. "
							+ "Run Cambium: Generate Model Code on the legacy project once its dependencies "
							+ "resolve.\n\n" + String.join("\n\n", codegenErrors));
		}
		// Re-emit the <model>.evolution snapshot the bumped terminal uri now points at, so the reference the
		// plugin.xml declares resolves (no dangling "referenced resource cannot be found") and the committed
		// snapshot stays current. Reuses the standalone Write Evolution command — same facade preflight, so it
		// degrades gracefully (offers to generate the runtime adapter) when the facade isn't built yet. Kept
		// out of the worker block above: it launches a JVM and must run on the UI thread after the refresh.
		if (writeEvolution) {
			try {
				EModelCommands.runOnProject(context().project(), WRITE_EVOLUTION_COMMAND_ID);
			} catch (Exception e) {
				// Best-effort: the freeze already succeeded; a snapshot problem is reported by the command itself.
				EModelStatus.error(NLS.bind(Messages.freeze_writeEvolution_error, EModelStatus.describe(e)), e);
			}
		}
		return true;
	}

	private static final String WRITE_EVOLUTION_COMMAND_ID = "com.humanfactor.emf.emodel.ui.writeEvolutionResource";

	private static boolean isSet(String value) {
		return value != null && !value.trim().isEmpty();
	}
}

class FreezeAndBumpPage extends WizardPage {

	private final EModelProjectContext context;
	private final String initialEcore;
	private Text livingEcore;
	private Text newVersion;
	private Button repoint;
	private Button generateCode;
	private Button writeEvolution;
	private Button wirePluginXml;
	private Text pluginXmlPath;
	private boolean noEcoreCandidate;

	FreezeAndBumpPage(EModelProjectContext context, String initialEcore) {
		super("freezeAndBump");
		this.context = context;
		this.initialEcore = initialEcore;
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
		new Label(root, SWT.NONE).setText(Messages.freeze_field_livingEcore);
		Composite ecoreRow = new Composite(root, SWT.NONE);
		ecoreRow.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		GridLayout ecoreLayout = new GridLayout(2, false);
		ecoreLayout.marginWidth = 0;
		ecoreLayout.marginHeight = 0;
		ecoreRow.setLayout(ecoreLayout);
		livingEcore = new Text(ecoreRow, SWT.BORDER);
		livingEcore.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		livingEcore.addModifyListener(e -> validate());
		Button ecoreBrowse = new Button(ecoreRow, SWT.PUSH);
		ecoreBrowse.setText(Messages.ecore_browse_button);
		ecoreBrowse.addListener(SWT.Selection, e -> {
			String picked = EcoreProjectFiles.browse(getShell(), context.project());
			if (picked != null) {
				livingEcore.setText(picked);
			}
		});

		new Label(root, SWT.NONE).setText(Messages.field_newVersion);
		newVersion = new Text(root, SWT.BORDER);
		newVersion.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		newVersion.setText(nextVersion());
		newVersion.addModifyListener(e -> validate());

		new Label(root, SWT.NONE).setText(Messages.freeze_field_repoint);
		repoint = new Button(root, SWT.CHECK);
		repoint.setSelection(true);

		// Generate model code after the freeze: the frozen version (the copier casts to the frozen
		// <model><digits> types, so they must exist) AND the bumped living version (so its generated eNS_URI
		// tracks the new nsURI instead of going stale and colliding with the frozen package in the EMF registry).
		// On by default — the IDE / native-PDE equivalent of the codegen a Maven build runs; a dynamic model has
		// no genmodel, so this is a no-op there.
		generateCode = new Button(root, SWT.CHECK);
		generateCode.setText(Messages.freeze_field_generateCode);
		generateCode.setSelection(true);
		generateCode.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));

		// After the freeze bumps the terminal evolution uri, re-emit the <model>.evolution snapshot so the
		// resource the plugin.xml now points at exists (no dangling "referenced resource cannot be found") and
		// the committed snapshot stays current with the wiring. On by default; launches the same Write Evolution
		// run the standalone action does (with its facade preflight), so it degrades gracefully when the runtime
		// facade has not been generated/built yet.
		writeEvolution = new Button(root, SWT.CHECK);
		writeEvolution.setText(Messages.freeze_field_writeEvolution);
		writeEvolution.setSelection(true);
		writeEvolution.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));

		wirePluginXml = new Button(root, SWT.CHECK);
		wirePluginXml.setText(Messages.check_registerMigrator);
		wirePluginXml.setSelection(CambiumPreferences.wirePluginXml());
		wirePluginXml.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
		new Label(root, SWT.NONE).setText(Messages.field_pluginXml);
		pluginXmlPath = new Text(root, SWT.BORDER);
		pluginXmlPath.setText(EcoreProjectFiles.pluginXml(context.project(), CambiumPreferences.pluginXmlPath()));
		pluginXmlPath.setEnabled(wirePluginXml.getSelection());
		pluginXmlPath.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		wirePluginXml.addListener(SWT.Selection, e -> pluginXmlPath.setEnabled(wirePluginXml.getSelection()));

		// Seed the Ecore field — from the popup selection if any, else by scanning the project for a
		// candidate (error if none). After every widget exists, so the modify listener's validate() sees them.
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
				.setHelp(root, "com.humanfactor.emf.emodel.ui.freeze_wizard");
		setControl(root);
		validate();
	}

	private void validate() {
		boolean hasEcore = !livingEcore.getText().trim().isEmpty();
		boolean hasVersion = !newVersion.getText().trim().isEmpty();
		if (!hasEcore && noEcoreCandidate) {
			setErrorMessage(Messages.ecore_error_noneFound);
			setPageComplete(false);
			return;
		}
		boolean ok = hasEcore && hasVersion;
		setErrorMessage(ok ? null : Messages.freeze_validate_required);
		setPageComplete(ok);
	}

	String livingEcore() {
		return livingEcore.getText().trim();
	}

	String newVersion() {
		return newVersion.getText().trim();
	}

	/**
	 * The version to seed the field with: the living model's current tip advanced by one segment — major or
	 * minor per the {@code Freeze and Bump increments the} preference (e.g. tip {@code 2.0.0} &rarr; {@code
	 * 3.0.0} major / {@code 2.1.0} minor). Falls back to {@code 2.0.0} when no tip version is resolvable (a
	 * brand-new project with no versioned tip yet) or the preference/tip is unparseable.
	 */
	private String nextVersion() {
		String tip = context == null ? null : EModelProjects.tipVersion(context.project());
		if (tip != null) {
			try {
				Version current = Version.parse(tip);
				return CambiumPreferences.INCREMENT_MINOR.equals(CambiumPreferences.freezeBumpIncrement())
						? current.nextMinor().toString()
						: current.nextMajor().toString();
			} catch (ScaffoldException malformed) {
				// fall through to the default
			}
		}
		return "2.0.0";
	}

	boolean repoint() {
		return repoint.getSelection();
	}

	boolean generateFrozenCode() {
		return generateCode != null && generateCode.getSelection();
	}

	boolean writeEvolution() {
		return writeEvolution != null && writeEvolution.getSelection();
	}

	boolean wirePluginXml() {
		return wirePluginXml != null && wirePluginXml.getSelection();
	}

	String pluginXmlPath() {
		String p = pluginXmlPath == null ? null : pluginXmlPath.getText().trim();
		return p == null || p.isEmpty() ? "plugin.xml" : p;
	}
}
