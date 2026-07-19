package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.jdt.launching.AbstractJavaLaunchConfigurationDelegate;
import org.eclipse.jdt.launching.ExecutionArguments;
import org.eclipse.jdt.launching.IVMRunner;
import org.eclipse.jdt.launching.VMRunnerConfiguration;

/**
 * Launch delegate for the <b>EModel Write Evolution</b> launch type. It runs the framework's
 * {@code WriteEvolutionCli} main class as a Java application <em>on the target project's runtime
 * classpath</em> (so the app's generated {@code <Model>Upgrade} facade and model contributions are
 * visible), reusing JDT's classpath/JVM machinery via {@link AbstractJavaLaunchConfigurationDelegate}.
 * The program arguments ({@code --facade/--output}) are set by the caller on the launch configuration.
 * Mirrors {@link BatchUpgradeLaunchDelegate}.
 */
public class WriteEvolutionLaunchDelegate extends AbstractJavaLaunchConfigurationDelegate {

	/** The framework CLI main class. */
	public static final String MAIN_TYPE = "com.humanfactor.emf.upgrade.WriteEvolutionCli";

	public void launch(ILaunchConfiguration configuration, String mode, ILaunch launch, IProgressMonitor monitor)
			throws CoreException {
		IVMRunner runner = getVMRunner(configuration, mode);
		String[] classpath = getClasspath(configuration);
		VMRunnerConfiguration runConfig = new VMRunnerConfiguration(MAIN_TYPE, classpath);

		ExecutionArguments args = new ExecutionArguments(getVMArguments(configuration),
				getProgramArguments(configuration));
		runConfig.setProgramArguments(args.getProgramArgumentsArray());
		runConfig.setVMArguments(args.getVMArgumentsArray());
		runConfig.setEnvironment(getEnvironment(configuration));
		runConfig.setWorkingDirectory(workingDir(configuration));
		runConfig.setVMSpecificAttributesMap(getVMSpecificAttributesMap(configuration));

		runner.run(runConfig, launch, monitor);
	}

	private String workingDir(ILaunchConfiguration configuration) throws CoreException {
		File dir = verifyWorkingDirectory(configuration);
		return dir == null ? null : dir.getAbsolutePath();
	}
}
