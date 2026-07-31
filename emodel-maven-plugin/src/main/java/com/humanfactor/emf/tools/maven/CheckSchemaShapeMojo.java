package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.engine.SchemaShapeLintEngine;
import com.humanfactor.emf.tools.engine.SchemaShapeLintEngine.LintReport;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Lints a version's Ecore for <b>performance-risky schema shapes</b> — feature maps (mixed content,
 * XSD {@code group}/wildcard), which make large-instance migration O(n²) (see
 * {@code docs/EModel-Migration-Performance.md}). Give a source version too and it flags only the
 * shapes the target <em>adds</em>, so it fits a "check what this version introduces" gate alongside
 * {@code check-coverage} / {@code check-lineage}. Advisory by default; set {@code emf.failOnFinding}
 * to fail the build.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:check-schema-shape \
 *     -Demf.modelName=Library -Demf.targetVersion=2.4.0 [-Demf.sourceVersion=2.3.0] \
 *     -Demf.modelDirectory=test.model/src/main/resources/model -Demf.failOnFinding=true
 * }</pre>
 */
@Mojo(name = "check-schema-shape", requiresProject = false, threadSafe = true)
public class CheckSchemaShapeMojo extends AbstractScaffoldMojo {

	/** The Ecore to lint directly; overrides version-based location. */
	@Parameter(property = "emf.targetEcore")
	private File targetEcore;
	/** An optional baseline Ecore; when set, only shapes the target adds are reported. */
	@Parameter(property = "emf.sourceEcore")
	private File sourceEcore;

	@Parameter(property = "emf.modelName")
	private String modelName;
	@Parameter(property = "emf.targetVersion")
	private String targetVersion;
	/** Optional: when set (with version-based location), report only shapes the target adds. */
	@Parameter(property = "emf.sourceVersion")
	private String sourceVersion;

	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Fail the build when a risky shape is found (default: advisory only). */
	@Parameter(property = "emf.failOnFinding", defaultValue = "false")
	private boolean failOnFinding;

	public void execute() throws MojoFailureException {
		Path target;
		Path baseline;
		if (targetEcore != null) {
			target = targetEcore.toPath();
			baseline = sourceEcore != null ? sourceEcore.toPath() : null;
		} else {
			modelName = require(modelName, "modelName", "Model name (e.g. Library)");
			targetVersion = require(targetVersion, "targetVersion", "Version to lint (e.g. 2.4.0)");
			target = resolveEcore(targetVersion);
			baseline = (sourceVersion != null && !sourceVersion.isEmpty()) ? resolveEcore(sourceVersion) : null;
		}

		try {
			LintReport report = baseline != null ? SchemaShapeLintEngine.lintNew(baseline, target)
					: SchemaShapeLintEngine.lint(target);
			for (String line : report.render().split("\n", -1)) {
				if (line.trim().startsWith("WARN ")) {
					getLog().warn(line.trim().substring("WARN ".length()));
				} else if (!line.isEmpty()) {
					getLog().info(line);
				}
			}
			if (!report.isEmpty() && failOnFinding) {
				throw new MojoFailureException("Schema-shape lint: " + report.getFindings().size()
						+ " performance-risky shape(s) found (see above).");
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("check-schema-shape failed reading " + target + ": " + e.getMessage(), e);
		}
	}

	private Path resolveEcore(String version) {
		VersionSpec spec = new VersionSpec().setModelName(modelName).setVersion(version).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		return modelDirectory.toPath().resolve(spec.getHost()).resolve(modelName).resolve(version)
				.resolve(spec.getModelFileBaseName() + ".ecore");
	}
}
