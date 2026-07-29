package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.resources.IProject;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;

import com.humanfactor.emf.emodel.ui.EModelProjectContext;
import com.humanfactor.emf.emodel.ui.EModelStatus;
import com.humanfactor.emf.emodel.ui.EngineProgress;
import com.humanfactor.emf.emodel.ui.Messages;

/**
 * The <b>Batch Upgrade</b> action, shared by the Lineage view's toolbar and the {@code batchUpgrade}
 * command handler so there is one implementation. Prompts for the run's input/output/configurer, preflights
 * the generated configurer on the runtime classpath (offering to generate the adapter if it is missing),
 * then launches {@code BatchUpgradeCli} on the project's runtime classpath.
 */
public final class BatchUpgradeUI {

	private BatchUpgradeUI() {
	}

	/** Prompt for and launch a batch upgrade against {@code project} (no-op if {@code project} is null). */
	public static void run(Shell shell, IProject project) {
		if (project == null) {
			return;
		}
		try {
			EModelProjectContext ctx = EModelProjectContext.of(project);
			// The configurer lives in the split's dedicated runtime project (under its own package for native
			// PDE) — resolve where + how it's named, so the preflight + launch address the right project.
			RuntimeAdapterGenerator.RuntimeCoordinates coords = RuntimeAdapterGenerator.coordinates(project);
			String defaultConfigurer = coords.configurerFqn();
			IProject classpathProject = coords.classpathProject;
			String defaultExt = ctx.modelFileBaseName();
			BatchUpgradeDialog dialog = new BatchUpgradeDialog(shell, defaultConfigurer, defaultExt);
			if (dialog.open() == Window.OK) {
				String configurer = dialog.configurer();
				// Preflight the configurer the launched CLI will load, so a "not generated yet" case is caught
				// with a fixable dialog instead of a console-only failure (mirrors Write Evolution).
				if (JdtTypeCheck.missing(classpathProject, configurer)) {
					offerToGenerateConfigurer(shell, project, configurer, defaultConfigurer);
					return;
				}
				BatchUpgradeLauncher.launch(classpathProject, configurer, dialog.input(), dialog.output(),
						dialog.ext(), dialog.strict());
			}
		} catch (Exception e) {
			EModelStatus.error(NLS.bind(Messages.lineage_error_batchUpgrade, e.getMessage()), e);
		}
	}

	/**
	 * The configurer the Batch Upgrade would load is not on the classpath. If it is the default (generatable)
	 * {@code <Model>BatchUpgradeConfigurer}, offer to generate the runtime adapter; otherwise (a custom class)
	 * explain that it was not found. Either way the launch is not run — the developer fixes the cause first.
	 */
	private static void offerToGenerateConfigurer(Shell shell, IProject project, String configurer,
			String defaultConfigurer) {
		if (!configurer.isEmpty() && configurer.equals(defaultConfigurer)) {
			if (MessageDialog.openQuestion(shell, "Cambium: Batch Upgrade",
					"The batch-upgrade configurer\n    " + configurer + "\nhas not been generated, so Batch Upgrade "
							+ "cannot run yet.\n\nGenerate the runtime adapter now? (You will then need to build the "
							+ "project before running Batch Upgrade.)")) {
				try {
					IProject undoTarget = RuntimeAdapterGenerator.prepareTargetProject(project);
					Throwable t = EngineProgress.runUndoable(PlatformUI.getWorkbench().getProgressService(), undoTarget,
							Messages.progress_generateRuntimeAdapter, Messages.progress_generateRuntimeAdapter,
							monitor -> RuntimeAdapterGenerator.generate(project));
					if (t != null && !(t instanceof InterruptedException)) {
						EModelStatus.error("Could not generate the runtime adapter: " + EModelStatus.describe(t), t);
						return;
					}
					MessageDialog.openInformation(shell, "Cambium: Batch Upgrade",
							"Generated the runtime adapter (" + configurer + ").\n\nBuild the project, then run Batch "
									+ "Upgrade again.");
				} catch (Exception e) {
					EModelStatus.error("Could not generate the runtime adapter: " + EModelStatus.describe(e), e);
				}
			}
		} else {
			MessageDialog.openError(shell, "Cambium: Batch Upgrade",
					"The configurer\n    " + configurer + "\nwas not found on the project's classpath. Generate the "
							+ "runtime adapter (its default is " + defaultConfigurer + "), or correct the class name, "
							+ "then run Batch Upgrade again.");
		}
	}
}
