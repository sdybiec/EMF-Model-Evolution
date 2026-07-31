package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.Path;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationType;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.core.ILaunchManager;
import org.eclipse.jdt.launching.IJavaLaunchConfigurationConstants;

/**
 * Builds and launches an <b>EModel Write Evolution</b> launch configuration for a project — a JDT
 * Java application running {@code WriteEvolutionCli} on the project's runtime classpath (see
 * {@link WriteEvolutionLaunchDelegate}) to re-emit a portable {@code <model>.evolution} snapshot.
 * Mirrors {@link BatchUpgradeLauncher}.
 */
final class WriteEvolutionLauncher {

	static final String LAUNCH_TYPE_ID = "com.humanfactor.emf.emodel.ui.writeEvolution";

	private WriteEvolutionLauncher() {
	}

	static void launch(IProject classpathProject, IProject outputProject, String facadeFqn, File outputFile)
			throws Exception {
		ILaunchManager manager = DebugPlugin.getDefault().getLaunchManager();
		ILaunchConfigurationType type = manager.getLaunchConfigurationType(LAUNCH_TYPE_ID);
		String name = manager.generateLaunchConfigurationName("Write evolution " + classpathProject.getName());
		ILaunchConfigurationWorkingCopy wc = type.newInstance(null, name);
		// Run on the runtime project's classpath (where the facade + its migration/model deps resolve).
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_PROJECT_NAME, classpathProject.getName());
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_MAIN_TYPE_NAME, WriteEvolutionLaunchDelegate.MAIN_TYPE);
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_PROGRAM_ARGUMENTS,
				programArgs(facadeFqn, outputFile));
		// The main class (WriteEvolutionCli) lives in the framework, not the project — put the framework
		// runtime on the classpath so it resolves even when the project doesn't depend on the framework.
		LaunchClasspaths.addFrameworkRuntime(wc);
		ILaunchConfiguration config = wc.doSave();
		// The CLI writes the .evolution straight to disk in another JVM, so the workspace is out of sync until
		// refreshed. Resolve the output as a workspace file — from the OUTPUT project (which owns the .evolution;
		// the CLI runs on the runtime/classpath project, which need not contain it) via the project handle, so the
		// project root resolves reliably even before the file exists. LaunchFeedback then refreshes it (F5) on the
		// UI thread when the launch terminates: that updates the explorer AND reloads a clean open editor on the
		// file — which the debug platform's background launch-refresh scope does not reliably do.
		IContainer container = LaunchRefresh.containerForDirectory(outputProject, outputFile.getParentFile());
		IFile outputResource = container == null ? null : container.getFile(new Path(outputFile.getName()));
		// Surface a non-zero exit as a dialog, so a failure isn't missed on a hidden Console.
		LaunchFeedback.install(config.launch(ILaunchManager.RUN_MODE, null), "Cambium: Write Evolution",
				outputResource);
	}

	private static String programArgs(String facadeFqn, File outputFile) {
		StringBuilder sb = new StringBuilder();
		sb.append("--facade ").append(facadeFqn);
		sb.append(" --output ").append(quote(outputFile.getAbsolutePath()));
		return sb.toString();
	}

	private static String quote(String path) {
		return path.indexOf(' ') >= 0 ? "\"" + path + "\"" : path;
	}
}
