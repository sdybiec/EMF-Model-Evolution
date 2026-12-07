package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

/**
 * Batch-upgrades a directory of model instances to a target version, from the build.
 *
 * <p>The upgrade pipeline is application-specific — it is wired to the app's evolution, packages,
 * resource factories, and version content-handlers — so this goal does not reconstruct it. Instead
 * the app supplies a {@code BatchUpgradeConfigurer} (a class with a public no-argument constructor
 * that hands back a configured converter and the target content type), and this goal drives the
 * batch through the framework's {@code BatchUpgradeCli}, exactly as the command line does — this is
 * the same seam, invoked from Maven rather than a shell.
 *
 * <p>Because the configurer, the app's model classes, and the {@code emodel} runtime live on the
 * <b>project's</b> runtime classpath (not the plugin's), the goal loads {@code BatchUpgradeCli} from
 * an isolated child classloader built over {@link MavenProject#getRuntimeClasspathElements()} and
 * invokes it reflectively — so it needs no compile-time dependency on {@code emodel} and cannot
 * clash with the project's EMF version. It requires a project and runtime-scope dependency
 * resolution.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:batch-upgrade \
 *     -Demf.configurer=com.acme.AcmeBatchUpgradeConfigurer \
 *     -Demf.input=./instances-old -Demf.output=./instances-new \
 *     [-Demf.ext=library] [-Demf.strict=true] [-Demf.failOnError=true]
 * }</pre>
 */
@Mojo(name = "batch-upgrade", requiresProject = true, threadSafe = true,
		requiresDependencyResolution = ResolutionScope.RUNTIME, defaultPhase = LifecyclePhase.NONE)
public class BatchUpgradeMojo extends AbstractMojo {

	/** The framework CLI class, loaded from the project's runtime classpath (it lives in emodel). */
	private static final String CLI_CLASS = "com.humanfactor.emf.upgrade.BatchUpgradeCli";

	@Parameter(defaultValue = "${project}", readonly = true, required = true)
	private MavenProject project;

	/** Fully-qualified name of the app's {@code BatchUpgradeConfigurer}. */
	@Parameter(property = "emf.configurer", required = true)
	private String configurer;

	/** Directory of instances to upgrade. */
	@Parameter(property = "emf.input", required = true)
	private File input;

	/** Directory to write upgraded instances into (created if absent). */
	@Parameter(property = "emf.output", required = true)
	private File output;

	/** File extension to match; defaults to the configurer's own default when omitted. */
	@Parameter(property = "emf.ext")
	private String ext;

	/** Validate under STRICT so an invalid migration is isolated as a per-file failure. */
	@Parameter(property = "emf.strict", defaultValue = "false")
	private boolean strict;

	/** Fail the build if any file failed to upgrade (otherwise the failures are only reported). */
	@Parameter(property = "emf.failOnError", defaultValue = "true")
	private boolean failOnError;

	public void execute() throws MojoExecutionException, MojoFailureException {
		List<String> argv = new ArrayList<String>();
		argv.add("--configurer");
		argv.add(configurer);
		argv.add("--input");
		argv.add(input.getAbsolutePath());
		argv.add("--output");
		argv.add(output.getAbsolutePath());
		if (ext != null && !ext.isEmpty()) {
			argv.add("--ext");
			argv.add(ext);
		}
		if (strict) {
			argv.add("--strict");
		}

		int exitCode = runCli(argv.toArray(new String[0]));
		if (exitCode != 0 && failOnError) {
			throw new MojoFailureException("batch-upgrade reported failures (exit " + exitCode
					+ "); see the log above. Set -Demf.failOnError=false to report without failing the build.");
		}
	}

	private int runCli(String[] argv) throws MojoExecutionException {
		return ProjectClasspathCli.run(project, CLI_CLASS, argv,
				"Add a dependency on the emodel runtime to the project running this goal.");
	}
}
