package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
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

	private static final String CLI_CLASS = "com.humanfactor.emf.upgrade.WriteEvolutionCli";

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
			facadeFqn = basePackage + ".runtime." + modelName + "Upgrade";
		}

		String[] argv = { "--facade", facadeFqn, "--output", output.getAbsolutePath() };
		int exitCode = runCli(argv);
		if (exitCode != 0) {
			throw new MojoFailureException("write-evolution failed (exit " + exitCode + "); see the log above.");
		}
	}

	private int runCli(String[] argv) throws MojoExecutionException {
		ClassLoader child = buildProjectClassLoader();
		Thread current = Thread.currentThread();
		ClassLoader saved = current.getContextClassLoader();
		current.setContextClassLoader(child);
		try {
			Class<?> cli = child.loadClass(CLI_CLASS);
			Method execute = cli.getMethod("execute", String[].class, java.io.PrintStream.class);
			Object result = execute.invoke(null, argv, System.out);
			return ((Integer) result).intValue();
		} catch (ClassNotFoundException e) {
			throw new MojoExecutionException("Could not find " + CLI_CLASS + " on the project's runtime classpath. "
					+ "Add a dependency on the emodel runtime to the project running this goal.", e);
		} catch (NoSuchMethodException e) {
			throw new MojoExecutionException("Incompatible " + CLI_CLASS + " (no execute(String[],PrintStream)); "
					+ "the project's emodel version is older than this plugin expects.", e);
		} catch (InvocationTargetException e) {
			Throwable cause = (e.getCause() != null) ? e.getCause() : e;
			throw new MojoExecutionException("write-evolution failed: " + cause, cause);
		} catch (IllegalAccessException e) {
			throw new MojoExecutionException("Could not invoke " + CLI_CLASS + ".execute", e);
		} finally {
			current.setContextClassLoader(saved);
		}
	}

	private ClassLoader buildProjectClassLoader() throws MojoExecutionException {
		List<String> elements;
		try {
			elements = project.getRuntimeClasspathElements();
		} catch (org.apache.maven.artifact.DependencyResolutionRequiredException e) {
			throw new MojoExecutionException("Could not resolve the project's runtime classpath", e);
		}
		List<URL> urls = new ArrayList<URL>();
		for (String element : elements) {
			try {
				urls.add(new File(element).toURI().toURL());
			} catch (MalformedURLException e) {
				throw new MojoExecutionException("Bad classpath element: " + element, e);
			}
		}
		return new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader().getParent());
	}
}
