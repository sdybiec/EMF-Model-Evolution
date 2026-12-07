package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Component;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.sonatype.plexus.build.incremental.BuildContext;

import com.humanfactor.emf.tools.spec.CopierStyle;
import com.humanfactor.emf.tools.detect.DetectedRenames;
import com.humanfactor.emf.tools.spec.MigrationScenario;
import com.humanfactor.emf.tools.scaffold.MigratorScaffold;
import com.humanfactor.emf.tools.scaffold.MigratorTestScaffold;
import com.humanfactor.emf.tools.spec.MigratorSpec;
import com.humanfactor.emf.tools.detect.RenameDetector;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Scaffolds a migrator + copier pair for one EModel version step — the
 * "build a migrator" on-ramp. The generated classes follow the corpus conventions
 * (see docs/Library-Evolution-Test-Cases.md §4) so a scanning evolution builder
 * discovers them without further wiring.
 *
 * <p>Runs standalone (no project required):
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:new-migrator \
 *     -Demf.modelName=Library -Demf.sourceVersion=2.3.0 -Demf.targetVersion=2.4.0 \
 *     -Demf.basePackage=com.humanfactor.emf.emodel.manager.test \
 *     -Demf.outputDirectory=test/src/test/java
 * }</pre>
 *
 * <p>Any of the four required inputs may be omitted; on an interactive build the goal
 * prompts for them (under {@code -B}/{@code --batch-mode} it fails naming what to pass).
 *
 * <p>For a <b>type-safe</b> copier against generated models, add
 * {@code -Demf.generatedSource=true} and/or {@code -Demf.generatedTarget=true} with
 * {@code -Demf.generatedBasePackage=<pkg>}; the copier then casts the source/target to
 * their compiled classes (e.g. {@code library110.Library} → {@code library200.Library})
 * instead of using reflective {@code eGet}/{@code eSet}.
 */
@Mojo(name = "new-migrator", requiresProject = false, threadSafe = true)
public class NewMigratorMojo extends AbstractScaffoldMojo {

	/** Model name, e.g. {@code Library}. Prompted if omitted. */
	@Parameter(property = "emf.modelName")
	private String modelName;

	/** Source version of the step, e.g. {@code 2.3.0}. Prompted if omitted. */
	@Parameter(property = "emf.sourceVersion")
	private String sourceVersion;

	/** Target version of the step, e.g. {@code 2.4.0}. Prompted if omitted. */
	@Parameter(property = "emf.targetVersion")
	private String targetVersion;

	/**
	 * Base Java package; the copier/migrator packages default to {@code .upgrade}/{@code .migrator}.
	 * Prompted if omitted.
	 */
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** Java source root the classes are written under. */
	@Parameter(property = "emf.outputDirectory", defaultValue = "src/main/java")
	private File outputDirectory;

	/** nsURI base; default {@code http://www.humanfactor.com}. */
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;

	/**
	 * The nsURI path segment (the framework's {@code packageId}) between the base and the version; defaults
	 * to {@code modelName}. Set it for a brown-field model whose adopted nsURI keeps a segment that is not
	 * the model name — e.g. {@code extlibrary.ecore} in
	 * {@code http:///org/eclipse/emf/examples/library/extlibrary.ecore/<version>}, whose model is
	 * {@code EXTLibrary}. adopt reports it as {@code <nsUriSegment>} in the recommended configuration.
	 */
	@Parameter(property = "emf.nsUriSegment")
	private String nsUriSegment;

	// --- optional convention overrides ---
	@Parameter(property = "emf.copierPackage")
	private String copierPackage;
	@Parameter(property = "emf.migratorPackage")
	private String migratorPackage;
	@Parameter(property = "emf.copierClassPrefix")
	private String copierClassPrefix;
	@Parameter(property = "emf.migratorClassPrefix")
	private String migratorClassPrefix;
	@Parameter(property = "emf.copierBaseClass")
	private String copierBaseClass;
	@Parameter(property = "emf.migratorBaseClass")
	private String migratorBaseClass;

	// --- type-safe (generated-model) options ---
	/**
	 * Copier style shorthand: {@code reflective} forces a reflective copier (both generated flags
	 * off); {@code typesafe} forces a type-safe one (both on — you still supply the generated package
	 * params). When set it overrides {@code generatedSource}/{@code generatedTarget}; leave it unset
	 * to drive the style with those two flags directly (their default is a reflective copier).
	 */
	@Parameter(property = "emf.copierStyle")
	private String copierStyle;
	/** The source version's model is generated: cast the source to its typed class. */
	@Parameter(property = "emf.generatedSource", defaultValue = "false")
	private boolean generatedSource;
	/** The target version's model is generated: cast the target to its typed class. */
	@Parameter(property = "emf.generatedTarget", defaultValue = "false")
	private boolean generatedTarget;
	/** Base package the generated model classes live under (required for a type-safe copier). */
	@Parameter(property = "emf.generatedBasePackage")
	private String generatedBasePackage;
	/** Root generated class simple name; default {@code <modelName>}. */
	@Parameter(property = "emf.generatedClassName")
	private String generatedClassName;
	@Parameter(property = "emf.sourceGeneratedPackage")
	private String sourceGeneratedPackage;
	@Parameter(property = "emf.targetGeneratedPackage")
	private String targetGeneratedPackage;

	/**
	 * The migration scenario, which pre-stubs the copier hook that change actually needs:
	 * {@code attribute-transform} / {@code enum-literal-remap} / {@code multiplicity-change}
	 * (copyAttribute), {@code containment-restructure} / {@code split-one-to-many} (copyContainment),
	 * {@code cross-model-reference-rewrite} (copyReference), {@code type-relocation}
	 * (getTargetEPackage), {@code post-copy-fixup} / {@code superclass-extraction} /
	 * {@code feature-move} / {@code feature-deletion} (finalize). Omit for the generic
	 * {@code unspecified} skeleton.
	 */
	@Parameter(property = "emf.scenario")
	private String scenario;

	/**
	 * The step's locality for out-of-core migration, written on the migrator as {@code @MigrationLocality}:
	 * {@code L0} (reads and writes only the partition it is given), {@code L1} (also reads others), {@code L2} or
	 * {@code L3}. Omit it and the scaffold declares {@code L0} when the scenario's copier is local as generated
	 * (the plain skeleton, attribute and enum changes, type relocation, deletions), and nothing otherwise, leaving
	 * the declaration to you.
	 */
	@Parameter(property = "emf.locality")
	private String locality;

	/**
	 * Class renames, comma-separated {@code Old:New} pairs (e.g. {@code Patron:Member,Book:Publication}).
	 * Each is baked into the copier as a {@code declareClassRename} call, so a renamed class maps to
	 * its new name instead of being dropped — no hand-written override.
	 */
	@Parameter(property = "emf.classRenames")
	private String classRenames;

	/**
	 * Feature renames, comma-separated {@code Class/old:new} entries (e.g.
	 * {@code Book/isbn:isbnNumber,Writer/name:fullName}). {@code Class} is the source (old) class
	 * name. Each is baked into the copier as a {@code declareFeatureRename} call.
	 */
	@Parameter(property = "emf.featureRenames")
	private String featureRenames;

	/**
	 * Auto-detect renames between the source and target Ecores and bake the detected
	 * {@code declareClassRename}/{@code declareFeatureRename} calls into the copier (they are still
	 * shown for review). Needs the Ecores under {@code modelDirectory}.
	 */
	@Parameter(property = "emf.autoRenames", defaultValue = "false")
	private boolean autoRenames;

	/**
	 * The rename detector for {@code autoRenames}: {@code heuristic} (built-in, exact-signature) or
	 * {@code compare} (EMF Compare proximity, catches renamed-and-retyped members — requires the
	 * {@code emodel-tools-compare} module on the plugin's classpath).
	 */
	@Parameter(property = "emf.matcher", defaultValue = "heuristic")
	private String matcher;

	/** Where the versioned Ecores live (for {@code autoRenames}); corpus layout {@code <host>/<Model>/<version>/}. */
	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Overwrite existing files instead of skipping them. */
	@Parameter(property = "emf.overwrite", defaultValue = "false")
	private boolean overwrite;

	/**
	 * Also scaffold a runnable, isolated unit test for the migrator (on by default) — an
	 * {@code <MigratorClass>Test} that asserts the step declares the exact source/target nsURIs, so
	 * every generated migrator ships a test rather than only a TODO copier.
	 */
	@Parameter(property = "emf.generateTest", defaultValue = "true")
	private boolean generateTest;

	/** Java <b>test</b> source root the generated migrator test is written under. */
	@Parameter(property = "emf.testOutputDirectory", defaultValue = "src/test/java")
	private File testOutputDirectory;

	/**
	 * When set, also register the migrator in this {@code plugin.xml} — add the {@code <migrator>}
	 * element and bump the terminal {@code emodel_evolution} uri — so the runtime evolution stays in
	 * sync without a manual edit. Created if absent; idempotent.
	 */
	@Parameter(property = "emf.pluginXml")
	private File pluginXml;

	@Component
	private BuildContext buildContext;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		sourceVersion = require(sourceVersion, "sourceVersion", "Source version (e.g. 2.3.0)");
		targetVersion = require(targetVersion, "targetVersion", "Target version (e.g. 2.4.0)");
		basePackage = require(basePackage, "basePackage", "Base Java package (e.g. com.humanfactor.emf.emodel.manager.test)");

		// An explicit -Demf.copierStyle overrides the granular generated flags: reflective forces a
		// reflective copier; typesafe forces a type-safe one (both generated sides on).
		if (copierStyle != null && !copierStyle.trim().isEmpty()) {
			CopierStyle style;
			try {
				style = CopierStyle.parse(copierStyle, CopierStyle.TYPESAFE);
			} catch (ScaffoldException e) {
				throw new MojoFailureException(e.getMessage(), e);
			}
			generatedSource = !style.isReflective();
			generatedTarget = !style.isReflective();
		}

		// A type-safe copier needs the generated model's base package; prompt for it only
		// when the developer opted into a generated source or target.
		if (generatedSource || generatedTarget) {
			generatedBasePackage = require(generatedBasePackage, "generatedBasePackage",
					"Base package of the generated model classes (e.g. com.humanfactor.emf.emodel.manager.test.model)");
		}

		MigrationScenario migrationScenario;
		try {
			migrationScenario = MigrationScenario.parse(scenario);
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		}

		MigratorSpec spec = new MigratorSpec()
				.setModelName(modelName)
				.setSourceVersion(sourceVersion)
				.setTargetVersion(targetVersion)
				.setBasePackage(basePackage)
				.setNsUriBase(nsUriBase)
				.setNsUriSegment(nsUriSegment)
				.setCopierPackage(copierPackage)
				.setMigratorPackage(migratorPackage)
				.setCopierClassPrefix(copierClassPrefix)
				.setMigratorClassPrefix(migratorClassPrefix)
				.setCopierBaseClass(copierBaseClass)
				.setMigratorBaseClass(migratorBaseClass)
				.setGeneratedSource(generatedSource)
				.setGeneratedTarget(generatedTarget)
				.setGeneratedBasePackage(generatedBasePackage)
				.setGeneratedClassName(generatedClassName)
				.setSourceGeneratedPackage(sourceGeneratedPackage)
				.setTargetGeneratedPackage(targetGeneratedPackage)
				.setScenario(migrationScenario);
		try {
			spec.setLocality(locality);
		} catch (IllegalArgumentException e) {
			throw new MojoFailureException(e.getMessage(), e);
		}

		applyRenames(spec);
		if (autoRenames) {
			applyDetectedRenames(spec);
		}

		Path sourceRoot = outputDirectory.toPath();
		getLog().info("Scaffolding " + modelName + " migrator for v" + sourceVersion + " -> v" + targetVersion
				+ " into " + sourceRoot);
		try {
			List<Path> written = MigratorScaffold.generate(spec, sourceRoot, overwrite);
			if (written.isEmpty()) {
				getLog().info("Nothing written — the classes already exist (pass -Demf.overwrite=true to replace).");
			} else {
				for (Path p : written) {
					getLog().info("  created " + p);
					if (buildContext != null) {
						buildContext.refresh(p.toFile());
					}
				}
				getLog().info("Generated " + written.size() + " file(s). Next: implement the copier's migration "
						+ "hooks, then let your scanning evolution builder pick up the new migrator.");
			}
			if (generateTest) {
				List<Path> testFiles = MigratorTestScaffold.generate(spec, testOutputDirectory.toPath(), overwrite);
				if (testFiles.isEmpty()) {
					getLog().info("Migrator test already exists (pass -Demf.overwrite=true to replace, or "
							+ "-Demf.generateTest=false to skip).");
				} else {
					for (Path p : testFiles) {
						getLog().info("  created " + p);
						if (buildContext != null) {
							buildContext.refresh(p.toFile());
						}
					}
				}
			}
			if (pluginXml != null) {
				wirePluginXml(pluginXml, spec);
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("Failed to write scaffolding: " + e.getMessage(), e);
		}
	}

	/** Runs the selected rename detector over the two Ecores and declares what it finds on the spec. */
	private void applyDetectedRenames(MigratorSpec spec) throws MojoFailureException {
		Path source = resolveEcore(sourceVersion);
		Path target = resolveEcore(targetVersion);
		try {
			RenameDetector detector = RenameDetector.forName(matcher);
			DetectedRenames detected = detector.detect(source, target);
			if (detected.isEmpty()) {
				getLog().info("No renames detected by the '" + detector.name() + "' matcher.");
				return;
			}
			getLog().info("Detected " + detected.size() + " rename(s) with the '" + detector.name()
					+ "' matcher — baked in as declarations (review them):");
			for (String line : detected.render().split("\n", -1)) {
				if (!line.isEmpty()) {
					getLog().info(line);
				}
			}
			detected.applyTo(spec);
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("auto-rename detection failed reading Ecores: " + e.getMessage(), e);
		}
	}

	private Path resolveEcore(String version) {
		VersionSpec spec = new VersionSpec().setModelName(modelName).setVersion(version).setNsUriBase(nsUriBase)
				.setNsUriSegment(nsUriSegment).setModelFileBaseName(modelFileBaseName);
		return modelDirectory.toPath().resolve(spec.getHost()).resolve(spec.getNsUriSegment()).resolve(version)
				.resolve(spec.getModelFileBaseName() + ".ecore");
	}

	/** Parses the {@code classRenames}/{@code featureRenames} CLI strings into the spec. */
	private void applyRenames(MigratorSpec spec) throws MojoFailureException {
		if (classRenames != null && !classRenames.trim().isEmpty()) {
			for (String entry : classRenames.split(",")) {
				entry = entry.trim();
				if (entry.isEmpty()) {
					continue;
				}
				String[] pair = entry.split(":");
				if (pair.length != 2) {
					throw new MojoFailureException("Malformed -Demf.classRenames entry '" + entry
							+ "'; expected Old:New (e.g. Patron:Member).");
				}
				spec.addClassRename(pair[0].trim(), pair[1].trim());
			}
		}
		if (featureRenames != null && !featureRenames.trim().isEmpty()) {
			for (String entry : featureRenames.split(",")) {
				entry = entry.trim();
				if (entry.isEmpty()) {
					continue;
				}
				int slash = entry.indexOf('/');
				int colon = entry.indexOf(':');
				if (slash < 0 || colon < slash + 2) {
					throw new MojoFailureException("Malformed -Demf.featureRenames entry '" + entry
							+ "'; expected Class/old:new (e.g. Book/isbn:isbnNumber).");
				}
				String className = entry.substring(0, slash).trim();
				String oldName = entry.substring(slash + 1, colon).trim();
				String newName = entry.substring(colon + 1).trim();
				spec.addFeatureRename(className, oldName, newName);
			}
		}
	}
}
