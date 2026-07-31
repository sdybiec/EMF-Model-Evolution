package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.engine.MigrationCoverageEngine;
import com.humanfactor.emf.tools.engine.MigrationCoverageEngine.CoverageReport;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.engine.SchemaDiffEngine;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Checks that a step's copier addresses the schema changes of that step. It diffs the two
 * versions' Ecores ({@link SchemaDiffEngine}) and cross-references the delta against the
 * copier's source ({@link MigrationCoverageEngine}), flagging changes that need hand-written
 * migration but that the copier does not mention — "you added {@code isbn} but the copier
 * never sets it". Heuristic (textual), so unaddressed = a real gap, addressed = probably-fine.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:check-coverage \
 *     -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
 *     -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
 *     -Demf.modelDirectory=test.model/src/main/resources/model \
 *     -Demf.outputDirectory=test/src/test/java -Demf.failOnGap=true
 * }</pre>
 */
@Mojo(name = "check-coverage", requiresProject = false, threadSafe = true)
public class CheckCoverageMojo extends AbstractScaffoldMojo {

	@Parameter(property = "emf.sourceEcore")
	private File sourceEcore;
	@Parameter(property = "emf.targetEcore")
	private File targetEcore;

	@Parameter(property = "emf.modelName")
	private String modelName;
	@Parameter(property = "emf.sourceVersion")
	private String sourceVersion;
	@Parameter(property = "emf.targetVersion")
	private String targetVersion;

	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Base Java package (for locating the copier by convention). Prompted if needed and omitted. */
	@Parameter(property = "emf.basePackage")
	private String basePackage;
	/** Java source root the copier lives under (for convention-based location). */
	@Parameter(property = "emf.outputDirectory", defaultValue = "src/main/java")
	private File outputDirectory;
	/** The copier source file directly; overrides convention-based location. */
	@Parameter(property = "emf.copierSource")
	private File copierSource;

	/** Pair remove/add sets into renames and moves before checking coverage. */
	@Parameter(property = "emf.detectRenames", defaultValue = "true")
	private boolean detectRenames;
	/** Fail the build when the copier leaves a change unaddressed. */
	@Parameter(property = "emf.failOnGap", defaultValue = "false")
	private boolean failOnGap;

	public void execute() throws MojoFailureException {
		Path source;
		Path target;
		if (sourceEcore != null && targetEcore != null) {
			source = sourceEcore.toPath();
			target = targetEcore.toPath();
		} else {
			modelName = require(modelName, "modelName", "Model name (e.g. Library)");
			sourceVersion = require(sourceVersion, "sourceVersion", "Source version (e.g. 2.3.0)");
			targetVersion = require(targetVersion, "targetVersion", "Target version (e.g. 2.4.0)");
			source = resolveEcore(sourceVersion);
			target = resolveEcore(targetVersion);
		}

		Path copier = locateCopier();
		try {
			SchemaDelta delta = SchemaDiffEngine.diff(source, target, detectRenames);
			String copierText = new String(Files.readAllBytes(copier), StandardCharsets.UTF_8);
			CoverageReport report = MigrationCoverageEngine.check(delta, copierText);
			getLog().info("Copier: " + copier);
			for (String line : report.render().split("\n", -1)) {
				getLog().info(line);
			}
			if (report.hasGaps() && failOnGap) {
				throw new MojoFailureException("Migration coverage gaps: the copier leaves "
						+ report.getUnaddressed().size() + " change(s) unaddressed (see above).");
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("check-coverage failed reading " + copier + ": " + e.getMessage(), e);
		}
	}

	private Path locateCopier() throws MojoFailureException {
		if (copierSource != null) {
			return copierSource.toPath();
		}
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		sourceVersion = require(sourceVersion, "sourceVersion", "Source version (e.g. 2.3.0)");
		basePackage = require(basePackage, "basePackage",
				"Base Java package the copier lives under (e.g. com.humanfactor.emf.emodel.manager.test)");
		MigratorSpec spec = new MigratorSpec().setModelName(modelName).setSourceVersion(sourceVersion)
				.setTargetVersion(sourceVersion).setBasePackage(basePackage);
		String suffix;
		try {
			suffix = Version.parse(sourceVersion).classSuffix();
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		}
		String className = spec.getCopierClassPrefix() + suffix;
		return outputDirectory.toPath().resolve(spec.getCopierPackage().replace('.', '/')).resolve(className + ".java");
	}

	private Path resolveEcore(String version) {
		VersionSpec spec = new VersionSpec().setModelName(modelName).setVersion(version).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		return modelDirectory.toPath().resolve(spec.getHost()).resolve(modelName).resolve(version)
				.resolve(spec.getModelFileBaseName() + ".ecore");
	}
}
