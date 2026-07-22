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

	static void launch(IProject project, String facadeFqn, String outputRel) throws Exception {
		ILaunchManager manager = DebugPlugin.getDefault().getLaunchManager();
		ILaunchConfigurationType type = manager.getLaunchConfigurationType(LAUNCH_TYPE_ID);
		String name = manager.generateLaunchConfigurationName("Write evolution " + project.getName());
		ILaunchConfigurationWorkingCopy wc = type.newInstance(null, name);
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_PROJECT_NAME, project.getName());
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_MAIN_TYPE_NAME, WriteEvolutionLaunchDelegate.MAIN_TYPE);
		wc.setAttribute(IJavaLaunchConfigurationConstants.ATTR_PROGRAM_ARGUMENTS,
				programArgs(project, facadeFqn, outputRel));
		// The main class (WriteEvolutionCli) lives in the framework, not the project — put the framework
		// runtime on the classpath so it resolves even when the project doesn't depend on the framework.
		LaunchClasspaths.addFrameworkRuntime(wc);
		ILaunchConfiguration config = wc.doSave();
		// Surface a non-zero exit as a dialog, so a failure isn't missed on a hidden Console.
		LaunchFeedback.install(config.launch(ILaunchManager.RUN_MODE, null), "Cambium: Write Evolution");
	}

	private static String programArgs(IProject project, String facadeFqn, String outputRel) {
		File base = new File(project.getLocation().toOSString());
		StringBuilder sb = new StringBuilder();
		sb.append("--facade ").append(facadeFqn);
		sb.append(" --output ").append(quote(new File(base, outputRel).getAbsolutePath()));
		return sb.toString();
	}

	private static String quote(String path) {
		return path.indexOf(' ') >= 0 ? "\"" + path + "\"" : path;
	}
}
