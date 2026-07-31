package com.humanfactor.emf.emodel.ui.nature;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IMarkerResolution2;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;

import com.humanfactor.emf.emodel.ui.EModelCommands;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.Messages;
import com.humanfactor.emf.emodel.ui.commands.MigrationTestGeneratorUI;
import com.humanfactor.emf.emodel.ui.commands.RuntimeAdapterGenerator;
import com.humanfactor.emf.emodel.ui.wizards.AdoptWizard;
import com.humanfactor.emf.emodel.ui.wizards.EModelWizardBase;
import com.humanfactor.emf.emodel.ui.wizards.NewMigratorWizard;

/** Opens an EModel wizard (New Migrator / Adopt) with the marker's project selected. */
class OpenWizardResolution implements IMarkerResolution2 {

	enum Kind {
		MIGRATOR, ADOPT
	}

	private final String label;
	private final Kind kind;
	private final boolean recommendReversion;

	OpenWizardResolution(String label, Kind kind) {
		this(label, kind, false);
	}

	OpenWizardResolution(String label, Kind kind, boolean recommendReversion) {
		this.label = label;
		this.kind = kind;
		this.recommendReversion = recommendReversion;
	}

	public String getLabel() {
		return label;
	}

	public String getDescription() {
		return label;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		IWorkbench workbench = PlatformUI.getWorkbench();
		Shell shell = workbench.getActiveWorkbenchWindow().getShell();
		EModelWizardBase wizard;
		if (kind == Kind.MIGRATOR) {
			wizard = new NewMigratorWizard();
		} else {
			AdoptWizard adopt = new AdoptWizard();
			adopt.setRecommendReversion(recommendReversion); // the baseline quick-fix defaults to Strategy B
			wizard = adopt;
		}
		wizard.init(workbench, new StructuredSelection(project));
		new WizardDialog(shell, wizard).open();
	}
}

/** Opens the step's copier (from the marker's copier-path attribute) in an editor. */
class OpenCopierResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_openCopier_label;
	}

	public String getDescription() {
		return Messages.resolution_openCopier_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		String relative = marker.getAttribute(EModelBuilder.ATTR_COPIER_PATH, null);
		if (relative == null) {
			return;
		}
		IFile file = marker.getResource().getProject().getFile(relative);
		if (!file.exists()) {
			MessageDialog.openInformation(shell(), Messages.dialogTitle,
					NLS.bind(Messages.resolution_openCopier_notFound, relative));
			return;
		}
		try {
			IWorkbenchPage page = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage();
			IDE.openEditor(page, file);
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_openCopier_openError, e.getMessage()), e);
		}
	}

	private static Shell shell() {
		return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
	}
}

/**
 * Generates the missing migration test for the marker's step. The step's {@code from -> to} versions
 * are recovered from the marker message ({@code "Step <from> -> <to>: ..."}); generation runs through
 * {@link MigrationTestGeneratorUI}, the same core the Maven goal uses.
 */
class GenerateTestResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_generateTest_label;
	}

	public String getDescription() {
		return Messages.resolution_generateTest_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		String message = marker.getAttribute(IMarker.MESSAGE, "");
		com.humanfactor.emf.tools.identity.Version[] step = parseStep(message);
		if (step == null) {
			MessageDialog.openInformation(shell(), Messages.dialogTitle, Messages.resolution_generateTest_noStep);
			return;
		}
		try {
			MigrationTestGeneratorUI.generateStep(project, step[0], step[1], false, false);
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_generateTest_error, e.getMessage()), e);
		}
	}

	/** Parses {@code "Step <from> -> <to>: ..."} into its two versions, or {@code null}. */
	private static com.humanfactor.emf.tools.identity.Version[] parseStep(String message) {
		int start = message.indexOf("Step ");
		int arrow = message.indexOf(" -> ");
		if (start < 0 || arrow < 0) {
			return null;
		}
		String from = message.substring(start + 5, arrow).trim();
		String rest = message.substring(arrow + 4);
		int colon = rest.indexOf(':');
		String to = (colon < 0 ? rest : rest.substring(0, colon)).trim();
		try {
			return new com.humanfactor.emf.tools.identity.Version[] { com.humanfactor.emf.tools.identity.Version.parse(from),
					com.humanfactor.emf.tools.identity.Version.parse(to) };
		} catch (Exception e) {
			return null;
		}
	}

	private static Shell shell() {
		return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
	}
}

/**
 * "Fix all" for missing tests: generates a functional test for <em>every</em> untested lineage step in
 * the marker's project in one action, not just the marker's own step. Delegates to
 * {@link MigrationTestGeneratorUI#generateMissing(IProject)} — the same bulk core the command handler
 * uses — so the result is byte-identical to the {@code new-migration-test} Maven goal.
 */
class GenerateAllTestsResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_generateAllTests_label;
	}

	public String getDescription() {
		return Messages.resolution_generateAllTests_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		try {
			MigrationTestGeneratorUI.generateMissing(project);
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_generateAllTests_error, e.getMessage()), e);
		}
	}
}

/**
 * Generates the runtime adapter ({@code <Model>Upgrade} + {@code <Model>BatchUpgradeConfigurer}) for the
 * marker's project — the fix for the {@code runtime-adapter} finding. Delegates to the same
 * {@link RuntimeAdapterGenerator} the command handler uses; the builder re-runs its check on the resulting
 * change and clears the marker.
 */
class GenerateRuntimeAdapterResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_generateRuntimeAdapter_label;
	}

	public String getDescription() {
		return Messages.resolution_generateRuntimeAdapter_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		try {
			RuntimeAdapterGenerator.generate(project);
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_generateRuntimeAdapter_error, e.getMessage()), e);
		}
	}
}

/**
 * Writes the {@code <model>.evolution} snapshot — the fix for the {@code evolution-resource} finding (a
 * stale or missing snapshot) — by running the <b>Write Evolution Resource</b> command against the marker's
 * project through {@link EModelCommands}, so it is identical to invoking the command from the menu (same
 * runtime-facade preflight and launch). The builder re-runs its check on the result and clears the marker.
 */
class WriteEvolutionResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_writeEvolution_label;
	}

	public String getDescription() {
		return Messages.resolution_writeEvolution_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		try {
			EModelCommands.runOnProject(project, "com.humanfactor.emf.emodel.ui.writeEvolutionResource");
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_writeEvolution_error, e.getMessage()), e);
		}
	}
}

/**
 * Reconciles the project's framework-managed artifacts (plugin.xml / MANIFEST.MF / build.properties) back to
 * canonical form — the fix for the {@code artifact-drift} finding — by running the <b>Reconcile Project</b>
 * command against the marker's project through {@link EModelCommands}, identical to invoking it from the menu
 * (same dry-run preview, then apply on confirm, as one undoable change). The builder re-runs its check on the
 * result and clears the marker.
 */
class ReconcileResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_reconcile_label;
	}

	public String getDescription() {
		return Messages.resolution_reconcile_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		try {
			EModelCommands.runOnProject(project, "com.humanfactor.emf.emodel.ui.reconcileProject");
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_reconcile_error, e.getMessage()), e);
		}
	}
}

/**
 * Generates the project's model code — the fix for the {@code generated-code} finding (a generated tip whose
 * {@code generated_package} class has no {@code .java} on disk) — by running the <b>Generate Model Code</b>
 * command against the marker's project through {@link EModelCommands}, identical to invoking it from the menu.
 * The builder re-runs its check on the result and clears the marker once the generated class resolves.
 */
class GenerateModelCodeResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_generateModelCode_label;
	}

	public String getDescription() {
		return Messages.resolution_generateModelCode_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject project = marker.getResource().getProject();
		try {
			EModelCommands.runOnProject(project, "com.humanfactor.emf.emodel.ui.generateModelCode");
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_generateModelCode_error, e.getMessage()), e);
		}
	}
}

/**
 * "Fix all for this version": copies the living {@code @generated NOT} customizations a freeze-and-bump's
 * frozen code did not carry into the matching frozen classes — the fix for the {@code frozen-customization}
 * finding. It re-runs {@link com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine#detectInProject}
 * (fresh state, not the stale marker) and migrates the frozen root this marker names (parsed from the
 * message), best-effort: each member is spliced in kept {@code @generated NOT}, its living-root reference
 * rewritten to the frozen root. Members whose frozen class is absent are reported as unplaced. The builder
 * re-runs its check on the result and the marker self-clears once the customization is present.
 */
class MigrateCustomizationsResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_migrateCustomizations_label;
	}

	public String getDescription() {
		return Messages.resolution_migrateCustomizations_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject frozenProject = marker.getResource().getProject();
		try {
			// The frozen code lives in the marker's project. In a split that is the legacy sibling and the living
			// customizations live in its living owner; off-split the marker's project is itself the living project.
			IProject livingProject = com.humanfactor.emf.emodel.ui.EModelProjects.livingOwnerOf(frozenProject);
			boolean crossProject = livingProject != null;
			if (livingProject == null) {
				livingProject = frozenProject;
			}
			com.humanfactor.emf.emodel.ui.EModelProjectContext livingCtx =
					com.humanfactor.emf.emodel.ui.EModelProjectContext.of(livingProject);
			com.humanfactor.emf.emodel.ui.EModelProjectContext frozenCtx =
					com.humanfactor.emf.emodel.ui.EModelProjectContext.of(frozenProject);
			String basePackage =
					livingCtx.settings().get(com.humanfactor.emf.tools.project.EModelSettings.BASE_PACKAGE);
			String outputDirectory =
					livingCtx.settings().get(com.humanfactor.emf.tools.project.EModelSettings.OUTPUT_DIRECTORY);
			java.util.List<com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap> gaps = crossProject
					? com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.detectAcrossProjects(
							livingCtx.root(), frozenCtx.root(), basePackage, outputDirectory)
					: com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.detectInProject(livingCtx.root(),
							basePackage, outputDirectory);
			String targetRoot = frozenRootOf(marker.getAttribute(IMarker.MESSAGE, ""));
			int migrated = 0;
			int unplaced = 0;
			boolean matched = false;
			for (com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap gap : gaps) {
				if (targetRoot != null && !targetRoot.equals(gap.getFrozenRoot())) {
					continue;
				}
				matched = true;
				int before = gap.getMissing().size();
				int couldNot = com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.migrate(gap).size();
				migrated += before - couldNot;
				unplaced += couldNot;
			}
			frozenCtx.refresh(); // the rewritten frozen classes live in the marker's project
			if (!matched) {
				MessageDialog.openInformation(shell(), Messages.dialogTitle, Messages.resolution_migrateCustomizations_none);
				return;
			}
			MessageDialog.openInformation(shell(), Messages.dialogTitle,
					NLS.bind(Messages.resolution_migrateCustomizations_done,
							new Object[] { Integer.valueOf(migrated), targetRoot == null ? "" : targetRoot,
									Integer.valueOf(unplaced) }));
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_migrateCustomizations_error, e.getMessage()), e);
		}
	}

	/** Recovers the frozen root the marker names from {@code "...frozen generated code <root> (..."}, or {@code null}. */
	static String frozenRootOf(String message) {
		String key = "frozen generated code ";
		int i = message.indexOf(key);
		if (i < 0) {
			return null;
		}
		int start = i + key.length();
		int end = message.indexOf(" (", start);
		return end < 0 ? null : message.substring(start, end).trim();
	}

	private static Shell shell() {
		return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
	}
}

/**
 * The <b>durable</b> fix for the {@code frozen-customization} finding when the missing members are EOperations:
 * moves each living {@code @generated NOT} operation body into that operation's genmodel {@code body} annotation
 * in the living {@code .ecore} (so every future freeze/regeneration re-emits it) and re-marks the living method
 * {@code @generated}. It re-detects the gap to reach the living root (split-aware, via
 * {@link com.humanfactor.emf.emodel.ui.EModelProjects#livingOwnerOf}) and edits the <em>living</em> project.
 * <b>Forward-looking</b>: the already-frozen versions still need a re-freeze (or the copy quick-fix) to carry it,
 * so this is offered alongside — not instead of — the copy fix.
 */
class MoveOperationBodiesResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_moveOperationBodies_label;
	}

	public String getDescription() {
		return Messages.resolution_moveOperationBodies_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		IProject frozenProject = marker.getResource().getProject();
		try {
			IProject livingProject = com.humanfactor.emf.emodel.ui.EModelProjects.livingOwnerOf(frozenProject);
			boolean crossProject = livingProject != null;
			if (livingProject == null) {
				livingProject = frozenProject;
			}
			com.humanfactor.emf.emodel.ui.EModelProjectContext livingCtx =
					com.humanfactor.emf.emodel.ui.EModelProjectContext.of(livingProject);
			com.humanfactor.emf.emodel.ui.EModelProjectContext frozenCtx =
					com.humanfactor.emf.emodel.ui.EModelProjectContext.of(frozenProject);
			String basePackage =
					livingCtx.settings().get(com.humanfactor.emf.tools.project.EModelSettings.BASE_PACKAGE);
			String outputDirectory =
					livingCtx.settings().get(com.humanfactor.emf.tools.project.EModelSettings.OUTPUT_DIRECTORY);
			java.util.List<com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap> gaps = crossProject
					? com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.detectAcrossProjects(
							livingCtx.root(), frozenCtx.root(), basePackage, outputDirectory)
					: com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.detectInProject(livingCtx.root(),
							basePackage, outputDirectory);
			String targetRoot = MigrateCustomizationsResolution.frozenRootOf(marker.getAttribute(IMarker.MESSAGE, ""));
			com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap gap = pickGap(gaps, targetRoot);
			if (gap == null) {
				MessageDialog.openInformation(shell(), Messages.dialogTitle,
						Messages.resolution_moveOperationBodies_none);
				return;
			}
			java.io.File livingEcore = new java.io.File(livingCtx.modelDir().toFile(),
					livingCtx.modelFileBaseName() + ".ecore");
			com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.MoveResult result =
					com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.moveOperationBodiesToModel(
							livingEcore.toPath(), gap.getLivingRootDir());
			livingCtx.refresh(); // the .ecore + living Impl(s) changed in the living project
			if (result.getMoved().isEmpty() && result.getSkipped().isEmpty()) {
				MessageDialog.openInformation(shell(), Messages.dialogTitle,
						Messages.resolution_moveOperationBodies_none);
				return;
			}
			String skipped = result.getSkipped().isEmpty() ? "" : "\n\nSkipped: " + String.join("; ", result.getSkipped());
			MessageDialog.openInformation(shell(), Messages.dialogTitle,
					NLS.bind(Messages.resolution_moveOperationBodies_done,
							new Object[] { Integer.valueOf(result.getMoved().size()),
									Integer.valueOf(result.getSkipped().size()), skipped }));
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.resolution_moveOperationBodies_error, e.getMessage()), e);
		}
	}

	/** The gap the marker names, else the first (all gaps of one model share a living root). */
	private static com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap pickGap(
			java.util.List<com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap> gaps,
			String targetRoot) {
		for (com.humanfactor.emf.tools.engine.FrozenCodeCustomizationEngine.FrozenGap g : gaps) {
			if (targetRoot != null && targetRoot.equals(g.getFrozenRoot())) {
				return g;
			}
		}
		return gaps.isEmpty() ? null : gaps.get(0);
	}

	private static Shell shell() {
		return PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
	}
}

/** Explains a lineage-integrity violation in a dialog. */
class ExplainResolution implements IMarkerResolution2 {

	public String getLabel() {
		return Messages.resolution_explain_label;
	}

	public String getDescription() {
		return Messages.resolution_explain_description;
	}

	public org.eclipse.swt.graphics.Image getImage() {
		return null;
	}

	public void run(IMarker marker) {
		String message = marker.getAttribute(IMarker.MESSAGE, "(no detail)");
		Shell shell = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell();
		MessageDialog.openInformation(shell, Messages.resolution_explain_dialogTitle, message);
	}
}
