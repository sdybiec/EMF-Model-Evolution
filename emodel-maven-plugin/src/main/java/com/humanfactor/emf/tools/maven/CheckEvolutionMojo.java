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

import com.humanfactor.emf.tools.EvolutionResourceCheckEngine;
import com.humanfactor.emf.tools.EvolutionResourceCheckEngine.Report;
import com.humanfactor.emf.tools.ModelDiscovery;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.VersionSpec;

/**
 * Checks that a committed {@code <model>.evolution} snapshot is <b>current</b> with the authored
 * lineage — read-mode upgrades against whatever the snapshot declares, so a stale one silently
 * upgrades against an old lineage. File-based (no runtime): it reads the versioned Ecores' nsURIs and
 * confirms each appears in the snapshot ({@link EvolutionResourceCheckEngine}). Advisory by default;
 * {@code emf.failOnStale} fails the build on a stale snapshot, {@code emf.requireEvolution} also
 * fails when the snapshot is absent.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:check-evolution \
 *     -Demf.modelName=Library -Demf.evolution=src/main/resources/library.evolution \
 *     -Demf.modelDirectory=src/main/resources/model -Demf.failOnStale=true
 * }</pre>
 */
@Mojo(name = "check-evolution", requiresProject = false, threadSafe = true)
public class CheckEvolutionMojo extends AbstractScaffoldMojo {

	/** The {@code .evolution} snapshot to check. */
	@Parameter(property = "emf.evolution", required = true)
	private File evolution;

	@Parameter(property = "emf.modelName")
	private String modelName;
	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;
	@Parameter(property = "emf.host")
	private String host;

	/** Fail the build when the snapshot is stale (missing an authored version). */
	@Parameter(property = "emf.failOnStale", defaultValue = "false")
	private boolean failOnStale;
	/** Also fail when the snapshot is absent (read-mode is required for this project). */
	@Parameter(property = "emf.requireEvolution", defaultValue = "false")
	private boolean requireEvolution;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		try {
			Report report = EvolutionResourceCheckEngine.check(evolution.toPath(), authoredVersionNsUris());
			for (String line : report.render().split("\n", -1)) {
				if (line.trim().startsWith("STALE:")) {
					getLog().warn(line.trim());
				} else if (!line.isEmpty()) {
					getLog().info(line);
				}
			}
			if (report.isStale() && failOnStale) {
				throw new MojoFailureException("Evolution snapshot is stale: missing "
						+ report.getMissingVersions().size() + " authored version(s) (see above).");
			}
			if (!report.isPresent() && requireEvolution) {
				throw new MojoFailureException("Evolution snapshot not found: " + evolution
						+ " (emf.requireEvolution=true).");
			}
		} catch (IOException e) {
			throw new MojoFailureException("check-evolution failed: " + e.getMessage(), e);
		}
	}

	/** The authored version → package nsURI map, read from the versioned Ecores. */
	private Map<String, String> authoredVersionNsUris() throws MojoFailureException, IOException {
		VersionSpec spec = new VersionSpec().setModelName(modelName).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		String resolvedHost = (host != null && !host.isEmpty()) ? host : spec.getHost();
		String base = spec.getModelFileBaseName();
		Path modelDir = modelDirectory.toPath();
		Map<String, String> versionToNsUri = new LinkedHashMap<String, String>();
		List<String> versions = ModelDiscovery.findVersions(modelDir, resolvedHost, modelName);
		for (String version : versions) {
			Path ecore = ModelDiscovery.findVersionEcore(modelDir, resolvedHost, modelName, version, base);
			if (ecore != null) {
				try {
					versionToNsUri.put(version, EvolutionResourceCheckEngine.readNsUri(ecore));
				} catch (ScaffoldException e) {
					getLog().warn("Could not read nsURI for " + modelName + " " + version + ": " + e.getMessage());
				}
			}
		}
		return versionToNsUri;
	}
}
