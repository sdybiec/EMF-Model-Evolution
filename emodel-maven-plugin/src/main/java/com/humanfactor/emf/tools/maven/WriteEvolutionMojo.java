package com.humanfactor.emf.tools.maven;

import java.io.File;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

/**
 * Re-emits a portable {@code <model>.evolution} snapshot from the build, so read-mode
 * ({@code ResourceEvolutionSource}) has a current lineage to read. It drives the framework's
 * {@code WriteEvolutionCli}, which invokes the app's generated {@code <Model>Upgrade} facade's
 * {@code writeEvolutionResource(...)} — the same seam as running it by hand, from Maven.
 *
 * <p>Because the facade and the app's model classes live on the <b>project's</b> runtime classpath,
 * the goal loads {@code WriteEvolutionCli} from a child classloader over
 * {@link MavenProject#getRuntimeClasspathElements()} and invokes it reflectively (like
 * {@code batch-upgrade}), so it needs no compile-time dependency on the runtime. Run it after
 * {@code add-version} / {@code freeze-and-bump}.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:write-evolution \
 *     -Demf.modelName=Library -Demf.basePackage=com.acme.model \
 *     -Demf.output=src/main/resources/library.evolution
 * }</pre>
 */
@Mojo(name = "write-evolution", requiresProject = true, threadSafe = true,
		requiresDependencyResolution = ResolutionScope.RUNTIME, defaultPhase = LifecyclePhase.NONE)
public class WriteEvolutionMojo extends AbstractMojo {

	@Parameter(defaultValue = "${project}", readonly = true, required = true)
	private MavenProject project;

	/** The generated {@code <Model>Upgrade} facade FQN; derived from modelName+basePackage if omitted. */
	@Parameter(property = "emf.facade")
	private String facade;

	@Parameter(property = "emf.modelName")
	private String modelName;
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** Where to write the snapshot (e.g. {@code src/main/resources/library.evolution}). */
	@Parameter(property = "emf.output", required = true)
	private File output;

	public void execute() throws MojoExecutionException, MojoFailureException {
		String facadeFqn = facade;
		if (facadeFqn == null || facadeFqn.isEmpty()) {
			if (modelName == null || modelName.isEmpty() || basePackage == null || basePackage.isEmpty()) {
				throw new MojoFailureException("Provide -Demf.facade=<Model>Upgrade-FQN, or both "
						+ "-Demf.modelName and -Demf.basePackage to derive it.");
			}
			facadeFqn = WriteEvolutionRunner.deriveFacade(basePackage, modelName);
		}

		try {
			int exitCode = WriteEvolutionRunner.run(project, facadeFqn, output);
			if (exitCode != 0) {
				throw new MojoFailureException("write-evolution failed (exit " + exitCode + "); see the log above.");
			}
		} catch (WriteEvolutionRunner.NotRunnableException e) {
			// The standalone goal treats "not runnable" as a hard failure — the user asked to write it now.
			throw new MojoExecutionException("write-evolution could not run: " + e.getMessage()
					+ ". Add a dependency on the emodel runtime and build the project first.", e);
		}
	}
}
