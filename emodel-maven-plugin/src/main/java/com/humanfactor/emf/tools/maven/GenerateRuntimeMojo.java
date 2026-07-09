package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.ModelIntrospector;
import com.humanfactor.emf.tools.ModelIntrospector.ModelFacts;
import com.humanfactor.emf.tools.RuntimeAdapterScaffold;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Generates a model's <b>runtime adapter</b>: a {@code <Model>Upgrade} facade that collapses the
 * upgrade wiring ({@code EModelEvolution} build, {@code UpgradingURIConverter}, version detection,
 * package/factory registration) into a few calls, and a {@code <Model>BatchUpgradeConfigurer} that
 * reuses it for {@code batch-upgrade}. It is the runtime companion to {@code adopt}: where
 * {@code adopt} establishes the baseline and the authoring artifacts, {@code generate-runtime} emits
 * the load-time seam so an application upgrades old instances transparently on {@code getResource}.
 *
 * <p>The facade is thin and regenerable — it <em>defaults</em> the raw seam the runtime tutorials
 * teach, it does not hide it. Its wiring mirrors the tested corpus {@code LibraryBatchUpgradeConfigurer}.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:generate-runtime \
 *     -Demf.livingEcore=src/main/resources/model/foo.ecore \
 *     -Demf.livingGenmodel=src/main/resources/model/foo.genmodel
 * }</pre>
 */
@Mojo(name = "generate-runtime", requiresProject = false, threadSafe = true)
public class GenerateRuntimeMojo extends AbstractScaffoldMojo {

	/** The model's {@code .ecore}, used to detect the nsURI, file extension, model name and base package. */
	@Parameter(property = "emf.livingEcore")
	private File livingEcore;

	/** The model's {@code .genmodel} (recommended; supplies the base Java package and model name). */
	@Parameter(property = "emf.livingGenmodel")
	private File livingGenmodel;

	/** Override the detected model name (e.g. {@code Foo}). */
	@Parameter(property = "emf.modelName")
	private String modelName;

	/** Override the detected base Java package (required if the model has no genmodel). */
	@Parameter(property = "emf.basePackage")
	private String basePackage;

	/** Override the detected nsURI written as the facade's {@code NS_URI} constant. */
	@Parameter(property = "emf.nsURI")
	private String nsURI;

	/** Override the detected instance file extension (defaults to the ecore file's base name). */
	@Parameter(property = "emf.fileExtension")
	private String fileExtension;

	/**
	 * Brown-field Strategy B legacy bridge: pre-reversion nsURIs mapped to the version they now resolve
	 * to, as comma-separated {@code legacyNsUri=version} pairs (e.g.
	 * {@code http://acme.com/foo=1.0.0}). The facade then keeps instances written with the old nsURI
	 * loadable. {@code emodel:adopt -Demf.nsUriStrategy=reversion} prints the exact value to pass.
	 */
	@Parameter(property = "emf.legacyNsUri")
	private String legacyNsUri;

	/**
	 * The fully-qualified name of the model's generated evolution builder. Defaults to
	 * {@code <basePackage>.builder.<Model>EvolutionBuilder} (the archetype convention).
	 */
	@Parameter(property = "emf.evolutionBuilder")
	private String evolutionBuilder;

	@Parameter(property = "emf.outputDirectory", defaultValue = "src/main/java")
	private File outputDirectory;

	@Parameter(property = "emf.overwrite", defaultValue = "false")
	private boolean overwrite;

	public void execute() throws MojoFailureException {
		String ecorePath = require(livingEcore == null ? null : livingEcore.getPath(), "livingEcore",
				"Path to the model's .ecore (e.g. src/main/resources/model/foo.ecore)");
		livingEcore = new File(ecorePath);

		ModelFacts facts;
		try {
			facts = ModelIntrospector.introspect(livingEcore.toPath(),
					livingGenmodel == null ? null : livingGenmodel.toPath());
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("generate-runtime failed reading the model: " + e.getMessage(), e);
		}

		String resolvedModel = (modelName != null && !modelName.isEmpty()) ? modelName : facts.getModelName();
		String resolvedBase = (basePackage != null && !basePackage.isEmpty()) ? basePackage : facts.getBasePackage();
		resolvedBase = require(resolvedBase.isEmpty() ? null : resolvedBase, "basePackage",
				"Base Java package of the generated model (e.g. com.acme.model)");
		String resolvedNsUri = (nsURI != null && !nsURI.isEmpty()) ? nsURI : facts.getNsURI();
		String resolvedExt = (fileExtension != null && !fileExtension.isEmpty()) ? fileExtension
				: facts.getModelFileBaseName();
		String resolvedBuilder = (evolutionBuilder != null && !evolutionBuilder.isEmpty()) ? evolutionBuilder
				: resolvedBase + ".builder." + resolvedModel + "EvolutionBuilder";

		Map<String, String> legacyAliases = parseLegacyAliases(legacyNsUri);

		getLog().info("generate-runtime: model '" + resolvedModel + "'");
		getLog().info("  base package      " + resolvedBase);
		getLog().info("  nsURI (NS_URI)    " + resolvedNsUri);
		getLog().info("  file extension    " + resolvedExt);
		getLog().info("  evolution builder " + resolvedBuilder);
		if (!legacyAliases.isEmpty()) {
			getLog().info("  legacy bridge     " + legacyAliases + "  (Strategy B)");
		}

		try {
			List<Path> written = RuntimeAdapterScaffold.generate(resolvedModel, resolvedBase, resolvedNsUri,
					resolvedExt, resolvedBuilder, outputDirectory.toPath(), overwrite, legacyAliases);
			if (written.isEmpty()) {
				getLog().info("  nothing written (both files already exist; -Demf.overwrite=true to replace)");
			} else {
				for (Path file : written) {
					getLog().info("  created " + file);
				}
			}
		} catch (IOException e) {
			throw new MojoFailureException("generate-runtime failed writing the adapter: " + e.getMessage(), e);
		}

		reportNextSteps(resolvedModel, resolvedBuilder);
	}

	/** Parses {@code legacyNsUri=version[,legacyNsUri=version...]} into an ordered map (empty if blank). */
	private Map<String, String> parseLegacyAliases(String spec) throws MojoFailureException {
		Map<String, String> aliases = new LinkedHashMap<String, String>();
		if (spec == null || spec.trim().isEmpty()) {
			return aliases;
		}
		for (String pair : spec.split(",")) {
			String trimmed = pair.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			int eq = trimmed.lastIndexOf('=');
			if (eq <= 0 || eq == trimmed.length() - 1) {
				throw new MojoFailureException("Malformed -Demf.legacyNsUri entry '" + trimmed
						+ "'; expected legacyNsUri=version (e.g. http://acme.com/foo=1.0.0).");
			}
			aliases.put(trimmed.substring(0, eq).trim(), trimmed.substring(eq + 1).trim());
		}
		return aliases;
	}

	private void reportNextSteps(String model, String builderFqn) {
		String facade = RuntimeAdapterScaffold.facadeClassName(model);
		getLog().info("");
		getLog().info("Load old instances transparently:");
		getLog().info("  ResourceSet rs = " + facade + ".upgradingResourceSet();");
		getLog().info("  EObject root = rs.getResource(oldUri, true).getContents().get(0);  // current-version");
		getLog().info("");
		getLog().info("Requires on the runtime classpath: the framework runtime deps (emodel, evolutionbuilder,");
		getLog().info("projectmap) and the model's generated evolution builder " + builderFqn + ".");
		getLog().info("See the runtime integration tutorial (docs/EModel-Runtime-Integration-SE-Tutorial.md).");
	}
}
