package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IProject;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationType;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.core.ILaunchManager;
import org.eclipse.jdt.launching.IJavaLaunchConfigurationConstants;

/**
 * Builds and launches an <b>EModel Batch Upgrade</b> launch configuration for a project — a JDT Java
 * application running {@code BatchUpgradeCli} on the project's runtime classpath (see
 * {@link BatchUpgradeLaunchDelegate}).
 */
public final class BatchUpgradeLauncher {

	static final String LAUNCH_TYPE_ID = "com.humanfactor.emf.emodel.ui.batchUpgrade";

	private BatchUpgradeLauncher() {
	}

	public static void launch(IProject project, String configurer, String inputRel, String outputRel, String ext,
			boolean strict) throws Exception {
		ILaunchManager manager = DebugPlugin.getDefault().getLaunchManager();
		ILaunchConfigurationType type = manager.getLaunchConfigurationType(LAUNCH_TYPE_ID);
		String name = manager.generateLaunchConfigurationName("Batch upgrade " + project.getName());
		ILaunchConfigurationWorkingCopy wc = type.newInstance(null, name);
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_PROJECT_NAME, project.getName());
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_MAIN_TYPE_NAME, BatchUpgradeLaunchDelegate.MAIN_TYPE);
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_PROGRAM_ARGUMENTS,
				programArgs(project, configurer, inputRel, outputRel, ext, strict));
		// BatchUpgradeCli is a framework class, not a project class — put the framework runtime on the
		// classpath so it resolves even when the project doesn't depend on the framework.
		LaunchClasspaths.addFrameworkRuntime(wc);
		// The CLI writes the upgraded instances straight to disk. When the output folder is in the workspace,
		// refresh it (recursively — it is a tree of files) on launch termination so they appear without a manual
		// F5. No-op for an output directory outside the workspace.
		File outputDir = new File(new File(project.getLocation().toOSString()), outputRel);
		IContainer output = LaunchRefresh.containerForDirectory(project, outputDir);
		LaunchRefresh.onTerminate(wc, output, true);
		ILaunchConfiguration config = wc.doSave();
		// Surface a non-zero exit as a dialog, so a failure isn't missed on a hidden Console.
		// The refresh scope above is best-effort; LaunchFeedback also refreshes the output on termination, on the UI
		// thread, as a manual F5 would, so the upgraded files show in the explorer.
		LaunchFeedback.install(config.launch(ILaunchManager.RUN_MODE, null), "Cambium: Batch Upgrade", output);
	}

	private static String programArgs(IProject project, String configurer, String inputRel, String outputRel,
			String ext, boolean strict) {
		File base = new File(project.getLocation().toOSString());
		StringBuilder sb = new StringBuilder();
		sb.append("--configurer ").append(configurer);
		sb.append(" --input ").append(quote(new File(base, inputRel).getAbsolutePath()));
		sb.append(" --output ").append(quote(new File(base, outputRel).getAbsolutePath()));
		if (ext != null && !ext.isEmpty()) {
			sb.append(" --ext ").append(ext);
		}
		if (strict) {
			sb.append(" --strict");
		}
		return sb.toString();
	}

	private static String quote(String path) {
		return path.indexOf(' ') >= 0 ? "\"" + path + "\"" : path;
	}
}
