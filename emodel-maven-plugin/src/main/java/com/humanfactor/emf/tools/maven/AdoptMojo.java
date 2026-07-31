package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.scaffold.AdoptionScaffold;
import com.humanfactor.emf.tools.engine.FreezeAndBumpEngine;
import com.humanfactor.emf.tools.spec.FreezeAndBumpSpec;
import com.humanfactor.emf.tools.identity.LegacyAliases;
import com.humanfactor.emf.tools.project.GenmodelDiscovery;
import com.humanfactor.emf.tools.project.ModelIntrospector;
import com.humanfactor.emf.tools.project.ModelIntrospector.ModelFacts;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;

/**
 * Onboards an <b>existing generated EMF model</b> (a living model only) to the evolution framework —
 * the brown-field on-ramp. It detects the model from its {@code .ecore} (+ optional {@code .genmodel})
 * with {@link ModelIntrospector}, establishes a <b>baseline</b> version under Strategy A (the existing
 * nsURI is kept), and additively generates the authoring artifact the model is missing — the
 * {@code Base<Model>VersionCopier} — so the standard flow ({@code freeze-and-bump}, {@code new-migrator})
 * then works against it. Non-destructive and idempotent; it never rewrites the existing model.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:adopt \
 *     -Demf.livingEcore=src/main/resources/model/foo.ecore \
 *     -Demf.livingGenmodel=src/main/resources/model/foo.genmodel \
 *     -Demf.baselineVersion=1.0.0 [-Demf.freezeBaseline=true]
 * }</pre>
 */
@Mojo(name = "adopt", requiresProject = false, threadSafe = true)
public class AdoptMojo extends AbstractScaffoldMojo {

	/** The existing model's {@code .ecore} (required). */
	@Parameter(property = "emf.livingEcore")
	private File livingEcore;

	/** The existing model's {@code .genmodel} (recommended; a generated model has one). */
	@Parameter(property = "emf.livingGenmodel")
	private File livingGenmodel;

	/** The version to declare the current schema as. Default {@code 1.0.0}. */
	@Parameter(property = "emf.baselineVersion", defaultValue = "1.0.0")
	private String baselineVersion;

	/** nsURI strategy: {@code keep} (Strategy A, default) keeps the existing nsURI; {@code reversion} is not yet supported. */
	@Parameter(property = "emf.nsUriStrategy", defaultValue = "keep")
	private String nsUriStrategy;

	/** Override the detected model name. */
	@Parameter(property = "emf.modelName")
	private String modelName;

	/** Override the detected base Java package (required if the model is not generated). */
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	@Parameter(property = "emf.outputDirectory", defaultValue = "src/main/java")
	private File outputDirectory;

	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;

	/**
	 * The runtime artifact/bundle that ships the model resources — scanned by the generated evolution
	 * builder in standalone mode. Defaults to the current project's artifactId.
	 */
	@Parameter(property = "emf.projectName", defaultValue = "${project.artifactId}")
	private String projectName;

	/** Also freeze the baseline now (snapshot + optional codegen), instead of at the first freeze-and-bump. */
	@Parameter(property = "emf.freezeBaseline", defaultValue = "false")
	private boolean freezeBaseline;

	@Parameter(property = "emf.overwrite", defaultValue = "false")
	private boolean overwrite;

	public void execute() throws MojoFailureException {
		String ecorePath = require(livingEcore == null ? null : livingEcore.getPath(), "livingEcore",
				"Path to the existing model's .ecore (e.g. src/main/resources/model/foo.ecore)");
		livingEcore = new File(ecorePath);
		boolean reversion = "reversion".equalsIgnoreCase(nsUriStrategy);
		if (!reversion && !"keep".equalsIgnoreCase(nsUriStrategy)) {
			throw new MojoFailureException("nsUriStrategy '" + nsUriStrategy + "' is not recognized; use 'keep' "
					+ "(Strategy A — keep the existing nsURI) or 'reversion' (Strategy B — re-version the nsURI to "
					+ "a conventional identity). See the brown-field adoption spec.");
		}

		ModelFacts facts;
		Version baseline;
		try {
			facts = ModelIntrospector.introspect(livingEcore.toPath(),
					livingGenmodel == null ? null : livingGenmodel.toPath());
			baseline = Version.parse(baselineVersion);
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("adopt failed reading the model: " + e.getMessage(), e);
		}

		// Strategy B: re-version the living nsURI to the conventional <nsUri>/<version> form. This is a
		// destructive, opt-in identity change (the developer must regenerate afterward); the old nsURI
		// becomes a legacy alias the runtime bridge maps back to the baseline version.
		String legacyNsUri = null;
		if (reversion) {
			String oldNsUri = facts.getNsURI();
			String newNsUri = AdoptionScaffold.conventionalNsUri(oldNsUri, baseline.toString());
			try {
				if (AdoptionScaffold.rewriteEcoreNsUri(livingEcore.toPath(), oldNsUri, newNsUri)) {
					legacyNsUri = oldNsUri;
					// Re-read so detection/freeze/reporting reflect the new, versioned identity.
					facts = ModelIntrospector.introspect(livingEcore.toPath(),
							livingGenmodel == null ? null : livingGenmodel.toPath());
					getLog().warn("adopt: RE-VERSIONED the nsURI: " + oldNsUri + "  ->  " + newNsUri);
					getLog().warn("  This is a breaking identity change. You MUST regenerate the model (its");
					getLog().warn("  <Model>Package.eNS_URI embeds the nsURI), and existing instances still carry");
					getLog().warn("  the old nsURI '" + oldNsUri + "' - the generated runtime facade bridges them");
					getLog().warn("  (see the -Demf.legacyNsUri step below), or bulk-convert with batch-upgrade.");
				} else {
					getLog().info("adopt: nsURI is already conventional (" + oldNsUri + "); nothing to re-version.");
				}
			} catch (ScaffoldException e) {
				throw new MojoFailureException(e.getMessage(), e);
			} catch (IOException e) {
				throw new MojoFailureException("adopt failed re-versioning the nsURI: " + e.getMessage(), e);
			}
		}

		String resolvedModel = (modelName != null && !modelName.isEmpty()) ? modelName : facts.getModelName();
		String resolvedBase = (basePackage != null && !basePackage.isEmpty()) ? basePackage : facts.getBasePackage();
		resolvedBase = require(resolvedBase.isEmpty() ? null : resolvedBase, "basePackage",
				"Base Java package of the generated model (e.g. com.acme.model)");

		getLog().info("adopt: detected model '" + resolvedModel + "'");
		getLog().info("  nsURI            " + facts.getNsURI() + (AdoptionScaffold.isVersionFree(facts.getNsURI()) ? "  (version-free)" : ""));
		getLog().info("  base package     " + resolvedBase);
		getLog().info("  model file base  " + facts.getModelFileBaseName() + "   generated: " + facts.isGenerated());
		if (!facts.getReferencedEcoreFiles().isEmpty()) {
			getLog().info("  references       " + facts.getReferencedEcoreFiles() + "  (multi-package)");
		}
		getLog().info("  baseline version " + baseline + "   nsURI strategy: "
				+ (reversion ? "reversion (Strategy B)" : "keep (Strategy A)"));

		// Generate the missing authoring artifacts: the base copier and the evolution builder.
		// A version-free tip (Strategy A keeps the original nsURI) is declared at the baseline version so
		// it is still a versioned EModel in the evolution; a versioned nsURI is scanned as usual.
		boolean versionFreeBaseline = AdoptionScaffold.isVersionFree(facts.getNsURI());
		String versionPrefix = AdoptionScaffold.versionPrefix(facts.getNsURI(), facts.getNsUriBase());
		String resolvedProject = (projectName != null && !projectName.trim().isEmpty()) ? projectName.trim()
				: AdoptionScaffold.lastSegment(versionPrefix);
		try {
			Path baseCopier = AdoptionScaffold.generateBaseCopier(resolvedModel, resolvedBase, versionPrefix,
					outputDirectory.toPath(), overwrite);
			if (baseCopier != null) {
				getLog().info("  created base copier: " + baseCopier);
			} else {
				getLog().info("  base copier already exists (skipped; -Demf.overwrite=true to replace)");
			}
			// If the genmodel generates a <Model>ResourceImpl, the overlay defers the save options that Resource
			// owns (encoding) to it rather than overriding them during migration (see AdoptionScaffold).
			boolean generatesResource = livingGenmodel != null
					&& GenmodelDiscovery.generatesResourceClasses(livingGenmodel.toPath());
			Path overlay = AdoptionScaffold.generateEvolutionOverlay(resolvedModel, resolvedBase,
					outputDirectory.toPath(), overwrite, generatesResource);
			if (overlay != null) {
				getLog().info("  created evolution overlay: " + overlay);
			} else {
				getLog().info("  evolution overlay already exists (skipped; -Demf.overwrite=true to replace)");
			}
			Path builder = AdoptionScaffold.generateEvolutionBuilder(resolvedModel, resolvedBase, versionPrefix,
					facts.getModelFileBaseName(), baseline.toString(), resolvedProject, outputDirectory.toPath(),
					overwrite, versionFreeBaseline);
			if (builder != null) {
				getLog().info("  created evolution builder: " + builder);
			} else {
				getLog().info("  evolution builder already exists (skipped; -Demf.overwrite=true to replace)");
			}
		} catch (IOException e) {
			throw new MojoFailureException("adopt failed writing the authoring artifacts: " + e.getMessage(), e);
		}

		if (freezeBaseline) {
			freezeBaseline(resolvedModel, resolvedBase, facts);
		}

		reportConfigAndNextSteps(resolvedModel, resolvedBase, facts, baseline, legacyNsUri);
	}

	/** Best-effort baseline freeze; works when the living nsURI already carries its version. */
	private void freezeBaseline(String model, String base, ModelFacts facts) {
		if (AdoptionScaffold.isVersionFree(facts.getNsURI())) {
			getLog().info("  baseline freeze skipped: the living nsURI is version-free, so its snapshot version "
					+ "cannot be derived. Declare a versioned identity first (runtime-adoption increment), or run "
					+ "freeze-and-bump to cut the first real version.");
			return;
		}
		try {
			FreezeAndBumpSpec spec = new FreezeAndBumpSpec().setModelName(model).setBasePackage(base)
					.setLivingEcore(livingEcore.toPath())
					.setLivingGenmodel(livingGenmodel == null ? null : livingGenmodel.toPath())
					.setModelDirectory(modelDirectory.toPath()).setOutputDirectory(outputDirectory.toPath())
					.setFreezeOnly(true).setOverwrite(overwrite);
			FreezeAndBumpEngine.Result result = FreezeAndBumpEngine.run(spec);
			getLog().info("  froze baseline " + result.getOutgoingVersion() + " into "
					+ result.getFrozenFiles() + " (run generate-all next for its generated types)");
		} catch (ScaffoldException | IOException e) {
			getLog().info("  baseline freeze skipped: " + e.getMessage());
		}
	}


	private void reportConfigAndNextSteps(String model, String base, ModelFacts facts, Version baseline,
			String legacyNsUri) {
		getLog().info("");
		getLog().info("Add this to your pom.xml so the goals need only the version numbers:");
		getLog().info("  <plugin>");
		getLog().info("    <groupId>com.humanfactor.emf</groupId><artifactId>emodel-maven-plugin</artifactId>");
		getLog().info("    <configuration>");
		getLog().info("      <modelName>" + model + "</modelName>");
		getLog().info("      <basePackage>" + base + "</basePackage>");
		getLog().info("      <nsUriBase>" + facts.getNsUriBase() + "</nsUriBase>");
		// Brown-field: when the nsURI segment (packageId) is not the model name, record it so new-migrator /
		// freeze-and-bump reconstruct <base>/<segment>/<version> rather than assuming the model name.
		String versionPrefix = AdoptionScaffold.versionPrefix(facts.getNsURI(), facts.getNsUriBase());
		String nsUriSegment = AdoptionScaffold.lastSegment(versionPrefix);
		if (!nsUriSegment.equals(model)) {
			getLog().info("      <nsUriSegment>" + nsUriSegment + "</nsUriSegment>");
		}
		getLog().info("      <modelFileBaseName>" + facts.getModelFileBaseName() + "</modelFileBaseName>");
		getLog().info("    </configuration>");
		getLog().info("  </plugin>");
		getLog().info("");
		String runtimeStep = "mvn emodel:generate-runtime -Demf.livingEcore=" + facts.getEcoreFileName();
		if (legacyNsUri != null) {
			runtimeStep += " -Demf.legacyNsUri=" + LegacyAliases.format(legacyNsUri, String.valueOf(baseline));
		}
		getLog().info("Next:");
		if (legacyNsUri != null) {
			getLog().info("  0. regenerate the model (the re-versioned nsURI changed <Model>Package.eNS_URI);");
		}
		getLog().info("  1. add the framework runtime deps (emodel, evolutionbuilder, projectmap) to your build;");
		getLog().info("  2. cut your first evolution step: mvn emodel:freeze-and-bump -Demf.newVersion=<next> "
				+ "-Demf.livingEcore=" + facts.getEcoreFileName() + " ...;");
		getLog().info("  3. generate the runtime upgrade seam: " + runtimeStep
				+ " ... (see docs/EModel-Runtime-Integration-SE-Tutorial.md)"
				+ (legacyNsUri != null ? "." : ";"));
		if (legacyNsUri != null) {
			getLog().info("     the -Demf.legacyNsUri bridge keeps instances written with '" + legacyNsUri
					+ "' loadable.");
		}
	}
}
