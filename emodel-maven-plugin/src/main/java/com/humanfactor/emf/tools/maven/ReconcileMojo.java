package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.spec.EModelProjectSpec.PackagingStyle;
import com.humanfactor.emf.tools.render.ProjectReconcile;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Reconciles a project's full framework-managed surface — its {@code plugin.xml}, {@code META-INF/MANIFEST.MF},
 * and {@code build.properties} — with the canonical projection from the model, in one plan/apply pass. This is
 * the whole-project front-end over {@link ProjectReconcile}, superseding the per-artifact {@code
 * reconcile-plugin-xml} goal: rather than three separate reconciles it runs the three sub-plans from a single
 * <b>spec-plus-lineage</b> pair and reports / applies them together.
 *
 * <p>Each artifact keeps its own reconcile semantics: the {@code plugin.xml} (framework-owned) is re-emitted
 * wholesale from the lineage reconstructed out of it, while the manifest and {@code build.properties}
 * (developer-owned) are reconciled <em>additively</em> — the framework's {@code Require-Bundle} / {@code
 * Export-Package} / {@code bin.includes} unioned in, every foreign line preserved, an absent {@code
 * build.properties} skipped. The manifest and {@code build.properties} content is spec-level knowledge a {@code
 * plugin.xml} does not carry, so this goal takes the model coordinates ({@code modelName} / {@code basePackage} /
 * {@code artifactId} / {@code packaging} / {@code generated}) that key {@link
 * com.humanfactor.emf.tools.render.BundleDependencies} and {@link com.humanfactor.emf.tools.render.BundleLayout}.
 *
 * <p>By default it is a <b>dry-run</b>: it prints the combined plan and writes nothing. Pass {@code
 * -Demf.dryRun=false} to apply. Applying is idempotent; a clean project is a no-op.
 *
 * <pre>{@code
 * # single project (dry-run)
 * mvn com.humanfactor.emf:emodel-maven-plugin:reconcile \
 *     -Demf.modelName=Widget -Demf.basePackage=com.acme.model -Demf.moduleRoot=.
 * # split reactor, apply
 * mvn com.humanfactor.emf:emodel-maven-plugin:reconcile -Demf.dryRun=false \
 *     -Demf.modelName=Widget -Demf.basePackage=com.acme.model -Demf.artifactId=widget \
 *     -Demf.packaging=PDE \
 *     -Demf.livingRoot=widget -Demf.legacyRoot=widget.legacy -Demf.migrationRoot=widget.migration
 * }</pre>
 */
@Mojo(name = "reconcile", requiresProject = false, threadSafe = true)
public class ReconcileMojo extends AbstractMojo {

	/** Model name, e.g. {@code Widget} (keys the manifest's exported tip package). */
	@Parameter(property = "emf.modelName", required = true)
	private String modelName;

	/** Java base package shared by the model types, e.g. {@code com.acme.model}. */
	@Parameter(property = "emf.basePackage", required = true)
	private String basePackage;

	/**
	 * The project artifactId — the base for the split bundles' symbolic names ({@code <id>-model} / {@code
	 * -legacy} / {@code -migration}, or the dotted native-PDE convention). Required for a split reconcile;
	 * unused for a single project.
	 */
	@Parameter(property = "emf.artifactId")
	private String artifactId;

	/** The bundle packaging ({@code PDE} | {@code MAVEN} | {@code TYCHO}); decides file locations and {@code model/} shipping. Default {@code MAVEN}. */
	@Parameter(property = "emf.packaging", defaultValue = "MAVEN")
	private String packaging;

	/** Whether the living tip is generated (exports its package); a dynamic (.ecore-only) tip has none. Default {@code true}. */
	@Parameter(property = "emf.generated", defaultValue = "true")
	private boolean generated;

	/** The single-project bundle's module root (mutually exclusive with the split trio). */
	@Parameter(property = "emf.moduleRoot")
	private File moduleRoot;

	@Parameter(property = "emf.livingRoot")
	private File livingRoot;
	@Parameter(property = "emf.legacyRoot")
	private File legacyRoot;
	@Parameter(property = "emf.migrationRoot")
	private File migrationRoot;

	/** When true (the default), print the combined plan and write nothing; set false to apply the reconcile. */
	@Parameter(property = "emf.dryRun", defaultValue = "true")
	private boolean dryRun;

	@Override
	public void execute() throws MojoFailureException {
		try {
			ProjectReconcile plan = plan();
			if (plan.isClean()) {
				getLog().info("reconcile: clean — every managed artifact is canonical and consistent with the model");
				return;
			}
			getLog().info("reconcile plan:\n" + plan.render());
			for (Path p : plan.changed()) {
				getLog().info("  would reconcile " + p);
			}
			if (dryRun) {
				getLog().info("dry-run: no files written. Pass -Demf.dryRun=false to apply.");
				return;
			}
			List<Path> written = plan.apply();
			for (Path p : written) {
				getLog().info("reconciled " + p);
			}
			getLog().info("reconcile: applied to " + written.size() + " file(s)");
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("reconcile failed: " + e.getMessage(), e);
		}
	}

	private ProjectReconcile plan() throws ScaffoldException, IOException, MojoFailureException {
		boolean split = livingRoot != null || legacyRoot != null || migrationRoot != null;
		if (split) {
			if (moduleRoot != null) {
				throw new MojoFailureException("Configure either -Demf.moduleRoot (single project) OR the split trio "
						+ "(-Demf.livingRoot/-Demf.legacyRoot/-Demf.migrationRoot), not both.");
			}
			if (livingRoot == null || legacyRoot == null || migrationRoot == null) {
				throw new MojoFailureException("A split reconcile needs all three module roots: "
						+ "-Demf.livingRoot, -Demf.legacyRoot, and -Demf.migrationRoot.");
			}
			if (artifactId == null || artifactId.trim().isEmpty()) {
				throw new MojoFailureException("A split reconcile needs -Demf.artifactId (the base for the "
						+ "living/legacy/migration bundle symbolic names).");
			}
			return ProjectReconcile.forSplit(spec(true), livingRoot.toPath(), legacyRoot.toPath(),
					migrationRoot.toPath());
		}
		if (moduleRoot != null) {
			return ProjectReconcile.forSingleProject(spec(false), moduleRoot.toPath());
		}
		throw new MojoFailureException("Nothing to reconcile: pass -Demf.moduleRoot (single project) or the split trio "
				+ "(-Demf.livingRoot/-Demf.legacyRoot/-Demf.migrationRoot).");
	}

	private EModelProjectSpec spec(boolean split) throws MojoFailureException {
		return new EModelProjectSpec()
				.setModelName(modelName)
				.setBasePackage(basePackage)
				.setArtifactId(artifactId)
				.setGenerated(generated)
				.setSplit(split)
				.setPackaging(parsePackaging());
	}

	private PackagingStyle parsePackaging() throws MojoFailureException {
		if (packaging == null || packaging.trim().isEmpty()) {
			return PackagingStyle.MAVEN;
		}
		try {
			return PackagingStyle.valueOf(packaging.trim().toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new MojoFailureException("Unknown -Demf.packaging '" + packaging + "'. Use PDE, MAVEN, or TYCHO.");
		}
	}
}
