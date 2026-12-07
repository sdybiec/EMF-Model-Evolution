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
 * Migrates a model partitioned by Tessera one partition at a time (out-of-core), from the build: the same run as
 * {@code PartitionedUpgradeCli}, from the {@code emodel-partitioning} module, invoked from Maven instead of a shell.
 * Like {@code batch-upgrade}, it takes the application's evolution from its {@code BatchUpgradeConfigurer}, and runs
 * the command from the project's runtime classpath, so the project must depend on {@code emodel-partitioning}.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:partitioned-upgrade \
 *     -Demf.configurer=com.acme.AcmeBatchUpgradeConfigurer -Demf.model=/data/library \
 *     [-Demf.work=/data/library.work] [-Demf.target=<nsURI>] [-Demf.resume=true] [-Demf.dryRun=true] \
 *     [-Demf.verify=false] [-Demf.lruReader=true] [-Demf.neighbourBudget=4] [-Demf.undeclaredSteps=L0|L1] \
 *     [-Demf.maxBytes=50m] [-Demf.onOversize=refuse|warn] \
 *     [-Demf.partition=library.xmi] [-Demf.fragmentOn=Library.writers] [-Demf.partitionOnly=true]
 * }</pre>
 *
 * @since 1.1.0
 */
@Mojo(name = "partitioned-upgrade", requiresProject = true, threadSafe = true,
		requiresDependencyResolution = ResolutionScope.RUNTIME, defaultPhase = LifecyclePhase.NONE)
public class PartitionedUpgradeMojo extends AbstractMojo {

	/** The command, loaded from the project's runtime classpath (it lives in emodel-partitioning). */
	private static final String CLI_CLASS = "com.humanfactor.emf.emodel.partitioning.PartitionedUpgradeCli";

	@Parameter(defaultValue = "${project}", readonly = true, required = true)
	private MavenProject project;

	/** Fully-qualified name of the application's {@code BatchUpgradeConfigurer}. */
	@Parameter(property = "emf.configurer", required = true)
	private String configurer;

	/** The model's base directory, which holds {@code partitions/}. */
	@Parameter(property = "emf.model", required = true)
	private File model;

	/** The staging directory; by default {@code <model>.work}, beside the model. */
	@Parameter(property = "emf.work")
	private File work;

	/** The namespace of the version to migrate to; by default the configurer's target. */
	@Parameter(property = "emf.target")
	private String target;

	/** Keep the partitions a failed run staged. */
	@Parameter(property = "emf.resume", defaultValue = "false")
	private boolean resume;

	/** Migrate, stage and verify, but publish nothing. */
	@Parameter(property = "emf.dryRun", defaultValue = "false")
	private boolean dryRun;

	/** Check the staged model before publishing it. */
	@Parameter(property = "emf.verify", defaultValue = "true")
	private boolean verify;

	/** Read other partitions through a plain LRU reader rather than Tessera's. */
	@Parameter(property = "emf.lruReader", defaultValue = "false")
	private boolean lruReader;

	/** How many other partitions an L1 step may hold resident. */
	@Parameter(property = "emf.neighbourBudget")
	private Integer neighbourBudget;

	/**
	 * {@code L0} or {@code L1}: run migration steps that declare no {@code @MigrationLocality} at that locality.
	 * Unset, such steps are refused.
	 */
	@Parameter(property = "emf.undeclaredSteps")
	private String undeclaredSteps;

	/** A size guard on each partition's file, e.g. {@code 50m}. */
	@Parameter(property = "emf.maxBytes")
	private String maxBytes;

	/** What an oversized partition does: {@code refuse} (the default with a size) or {@code warn}. */
	@Parameter(property = "emf.onOversize")
	private String onOversize;

	/** A model that is one XMI file, to partition into {@link #model} first. */
	@Parameter(property = "emf.partition")
	private File partition;

	/** The containments to partition on, {@code Class.feature}, comma-separated; by default the metamodel's marks. */
	@Parameter(property = "emf.fragmentOn")
	private String fragmentOn;

	/** Partition, and do not migrate. */
	@Parameter(property = "emf.partitionOnly", defaultValue = "false")
	private boolean partitionOnly;

	/** Fail the build if the migration failed. */
	@Parameter(property = "emf.failOnError", defaultValue = "true")
	private boolean failOnError;

	@Override
	public void execute() throws MojoExecutionException, MojoFailureException {
		int exitCode = ProjectClasspathCli.run(project, CLI_CLASS, arguments(),
				"Add a dependency on com.humanfactor.emf:emodel-partitioning to the project running this goal.");
		if (exitCode != 0 && failOnError) {
			throw new MojoFailureException("partitioned-upgrade failed (exit " + exitCode + "); see the log above."
					+ " The model is unchanged; run again with -Demf.resume=true to continue.");
		}
	}

	/** The command line this goal's parameters stand for. */
	String[] arguments() {
		List<String> argv = new ArrayList<String>();
		add(argv, "--configurer", configurer);
		add(argv, "--model", model.getAbsolutePath());
		add(argv, "--work", work == null ? null : work.getAbsolutePath());
		add(argv, "--target", target);
		flag(argv, "--resume", resume);
		flag(argv, "--dry-run", dryRun);
		flag(argv, "--no-verify", !verify);
		flag(argv, "--lru-reader", lruReader);
		add(argv, "--neighbour-budget", neighbourBudget == null ? null : neighbourBudget.toString());
		add(argv, "--undeclared-steps", undeclaredSteps);
		add(argv, "--max-bytes", maxBytes);
		add(argv, "--on-oversize", onOversize);
		add(argv, "--partition", partition == null ? null : partition.getAbsolutePath());
		add(argv, "--fragment-on", fragmentOn);
		flag(argv, "--partition-only", partitionOnly);
		return argv.toArray(new String[0]);
	}

	private static void add(List<String> argv, String option, String value) {
		if (value != null && !value.isEmpty()) {
			argv.add(option);
			argv.add(value);
		}
	}

	private static void flag(List<String> argv, String option, boolean set) {
		if (set) {
			argv.add(option);
		}
	}
}
