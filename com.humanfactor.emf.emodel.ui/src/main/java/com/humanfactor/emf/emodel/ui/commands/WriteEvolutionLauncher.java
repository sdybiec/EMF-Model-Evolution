package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;

import org.eclipse.core.resources.IProject;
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
		// The CLI writes the .evolution straight to disk, so the workspace is out of sync until refreshed. Let
		// the debug platform refresh the output's container when the launch terminates (the built-in launch
		// refresh scope), so the file appears without the developer running Refresh (F5) by hand. Resolve the
		// container from the OUTPUT project (which owns the .evolution — the model project, not the classpath/
		// runtime project it runs on) via the project handle, so the project root resolves reliably (a plain
		// findContainersForLocationURI on the root can come back empty, silently dropping the refresh), and
		// refresh recursively so a file written a level down is caught too — mirroring the Batch Upgrade launch.
		LaunchRefresh.onTerminate(wc,
				LaunchRefresh.containerForDirectory(outputProject, outputFile.getParentFile()), true);
		ILaunchConfiguration config = wc.doSave();
		// Surface a non-zero exit as a dialog, so a failure isn't missed on a hidden Console.
		LaunchFeedback.install(config.launch(ILaunchManager.RUN_MODE, null), "Cambium: Write Evolution");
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
