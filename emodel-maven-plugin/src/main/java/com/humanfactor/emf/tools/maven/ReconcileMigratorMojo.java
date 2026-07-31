package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.scaffold.MigratorScaffold;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.detect.RenameDetector;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.detect.SchemaDelta;
import com.humanfactor.emf.tools.engine.SchemaDiffEngine;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Re-syncs a step's copier to the <b>current</b> schema delta — the iterative-development companion
 * to {@code new-migrator}. Where {@code new-migrator} scaffolds once (create-if-absent) and is blind
 * to a delta that doesn't exist yet at freeze time, {@code reconcile-migrator} reads the frozen↔living
 * delta each time you run it and keeps the copier in step:
 *
 * <ul>
 *   <li>Copier <b>absent</b> → generate it <i>delta-shaped</i>: a hook stubbed for every migration
 *       scenario the delta implies (not one), plus the detected renames declared.</li>
 *   <li>Copier <b>present</b> → a <i>safe additive merge</i>: refresh the machine-managed rename
 *       block to the current detection and append a stub for any newly-implied hook, never touching
 *       your hand-written bodies.</li>
 * </ul>
 *
 * <p>So the loop becomes: edit the living Ecore → {@code reconcile-migrator} → fill in the (now
 * delta-shaped) hooks → {@code check-coverage}. Same inputs as {@code new-migrator} plus the
 * Ecore-resolution params of {@code diff-versions}/{@code check-coverage}.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:reconcile-migrator \
 *     -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
 *     -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
 *     -Demf.modelDirectory=test.model/src/main/resources/model \
 *     -Demf.generatedSource=true -Demf.generatedTarget=true \
 *     -Demf.generatedBasePackage=com.humanfactor.emf.emodel.manager.test.model \
 *     -Demf.matcher=all -Demf.outputDirectory=test/src/test/java
 * }</pre>
 */
@Mojo(name = "reconcile-migrator", requiresProject = false, threadSafe = true)
public class ReconcileMigratorMojo extends AbstractScaffoldMojo {

	@Parameter(property = "emf.modelName")
	private String modelName;
	@Parameter(property = "emf.sourceVersion")
	private String sourceVersion;
	@Parameter(property = "emf.targetVersion")
	private String targetVersion;
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** Java source root the copier/migrator live under. */
	@Parameter(property = "emf.outputDirectory", defaultValue = "src/main/java")
	private File outputDirectory;

	/** Where the versioned Ecores live (corpus layout {@code <host>/<Model>/<version>/}). */
	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;
	/**
	 * The nsURI path segment (packageId) between the base and the version; defaults to {@code modelName}.
	 * Set it for a brown-field model whose adopted nsURI keeps a segment that is not the model name (e.g.
	 * {@code extlibrary.ecore} vs {@code EXTLibrary}).
	 */
	@Parameter(property = "emf.nsUriSegment")
	private String nsUriSegment;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	// Type-safe (generated-model) options, for the fresh-generation path.
	@Parameter(property = "emf.generatedSource", defaultValue = "false")
	private boolean generatedSource;
	@Parameter(property = "emf.generatedTarget", defaultValue = "false")
	private boolean generatedTarget;
	@Parameter(property = "emf.generatedBasePackage")
	private String generatedBasePackage;
	@Parameter(property = "emf.generatedClassName")
	private String generatedClassName;
	@Parameter(property = "emf.sourceGeneratedPackage")
	private String sourceGeneratedPackage;
	@Parameter(property = "emf.targetGeneratedPackage")
	private String targetGeneratedPackage;

	/** Rename detector: {@code heuristic} / {@code compare} / {@code all}. */
	@Parameter(property = "emf.matcher", defaultValue = "heuristic")
	private String matcher;
	/** Pair remove/add sets into renames/moves when diffing. */
	@Parameter(property = "emf.detectRenames", defaultValue = "true")
	private boolean detectRenames;
	/** Regenerate an existing copier from scratch (clobbers hand edits) instead of merging. */
	@Parameter(property = "emf.overwrite", defaultValue = "false")
	private boolean overwrite;

	/**
	 * When set, also register the migrator in this {@code plugin.xml} (add the {@code <migrator>}
	 * element and bump the terminal {@code emodel_evolution} uri) so the runtime evolution stays in
	 * sync. Created if absent; idempotent.
	 */
	@Parameter(property = "emf.pluginXml")
	private File pluginXml;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		sourceVersion = require(sourceVersion, "sourceVersion", "Source (frozen) version (e.g. 2.3.0)");
		targetVersion = require(targetVersion, "targetVersion", "Target (living) version (e.g. 2.4.0)");
		basePackage = require(basePackage, "basePackage", "Base Java package (e.g. com.humanfactor.emf.emodel.manager.test)");
		if (generatedSource || generatedTarget) {
			generatedBasePackage = require(generatedBasePackage, "generatedBasePackage",
					"Base package of the generated model classes");
		}

		Path source = resolveEcore(sourceVersion);
		Path target = resolveEcore(targetVersion);

		try {
			SchemaDelta delta = SchemaDiffEngine.diff(source, target, detectRenames);

			MigratorSpec spec = new MigratorSpec()
					.setModelName(modelName).setSourceVersion(sourceVersion).setTargetVersion(targetVersion)
					.setBasePackage(basePackage).setNsUriBase(nsUriBase).setNsUriSegment(nsUriSegment)
					.setGeneratedSource(generatedSource).setGeneratedTarget(generatedTarget)
					.setGeneratedBasePackage(generatedBasePackage).setGeneratedClassName(generatedClassName)
					.setSourceGeneratedPackage(sourceGeneratedPackage).setTargetGeneratedPackage(targetGeneratedPackage);

			// Every scenario the delta implies (not one): first is primary, the rest are added.
			boolean first = true;
			for (MigrationScenario scenario : delta.getSuggestedScenarios()) {
				if (first) {
					spec.setScenario(scenario);
					first = false;
				} else {
					spec.addScenario(scenario);
				}
			}
			if (!spec.getScenarios().isEmpty()) {
				getLog().info("Delta implies scenario(s): "
						+ String.join(", ", namesOf(spec.getScenarios())));
			} else {
				getLog().info("Delta implies no scenario hook — name-matching + renames may suffice.");
			}

			// Detected renames declared on the spec (reviewed by the developer in the diff / copier).
			DetectedRenames detected = RenameDetector.forName(matcher).detect(source, target);
			if (!detected.isEmpty()) {
				getLog().info("Detected " + detected.size() + " rename(s) with the '" + matcher + "' matcher:");
				for (String line : detected.render().split("\n", -1)) {
					if (!line.isEmpty()) {
						getLog().info(line);
					}
				}
				detected.applyTo(spec);
			}

			MigratorScaffold.ReconcileResult result = MigratorScaffold.reconcile(spec, outputDirectory.toPath(),
					overwrite);
			getLog().info(result.render());
			for (Path p : result.getWritten()) {
				getLog().info("  created " + p);
			}
			if (pluginXml != null) {
				wirePluginXml(pluginXml, spec);
			}
			getLog().info("Next: fill in the stubbed hook(s), then run check-coverage.");
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("reconcile-migrator failed: " + e.getMessage(), e);
		}
	}

	private java.util.List<String> namesOf(java.util.Set<MigrationScenario> scenarios) {
		java.util.List<String> names = new java.util.ArrayList<String>();
		for (MigrationScenario s : scenarios) {
			names.add(s.name().toLowerCase().replace('_', '-'));
		}
		return names;
	}

	private Path resolveEcore(String version) {
		VersionSpec spec = new VersionSpec().setModelName(modelName).setVersion(version).setNsUriBase(nsUriBase)
				.setNsUriSegment(nsUriSegment).setModelFileBaseName(modelFileBaseName);
		return modelDirectory.toPath().resolve(spec.getHost()).resolve(spec.getNsUriSegment()).resolve(version)
				.resolve(spec.getModelFileBaseName() + ".ecore");
	}
}
