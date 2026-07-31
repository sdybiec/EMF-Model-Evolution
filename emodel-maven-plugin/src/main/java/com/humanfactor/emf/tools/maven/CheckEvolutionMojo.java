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

import com.humanfactor.emf.tools.engine.EvolutionResourceCheckEngine;
import com.humanfactor.emf.tools.engine.EvolutionResourceCheckEngine.Report;
import com.humanfactor.emf.tools.project.ModelDiscovery;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Checks that a committed {@code <model>.evolution} snapshot agrees with the model's authored reality,
 * in <b>both</b> directions — read-mode upgrades against whatever the snapshot declares, so any
 * disagreement silently upgrades against the wrong lineage. File-based (no runtime): it reads the
 * versioned Ecores' nsURIs, the migrator sources, and the snapshot XMI
 * ({@link EvolutionResourceCheckEngine}) and reports <em>structural drift</em> (a version or migrator
 * on disk missing from the snapshot, or an orphan the snapshot declares whose Ecore/migrator source is
 * gone) and <em>overlay drift</em> (an authored content handler matching no declared nsURI). Advisory
 * by default; {@code emf.failOnStale} fails on structural drift, {@code emf.failOnOverlayDrift} on
 * overlay drift, {@code emf.requireEvolution} when the snapshot is absent.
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
	/** Java source root the migrators live under; used to detect migrator-graph drift (structural). */
	@Parameter(property = "emf.migratorSourceRoot", defaultValue = "src/main/java")
	private File migratorSourceRoot;
	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;
	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;
	@Parameter(property = "emf.host")
	private String host;

	/** Fail the build on structural drift — a missing authored version or an orphan the snapshot declares. */
	@Parameter(property = "emf.failOnStale", defaultValue = "false")
	private boolean failOnStale;
	/** Fail the build on overlay drift — an authored content handler that matches no declared nsURI. */
	@Parameter(property = "emf.failOnOverlayDrift", defaultValue = "false")
	private boolean failOnOverlayDrift;
	/** Also fail when the snapshot is absent (read-mode is required for this project). */
	@Parameter(property = "emf.requireEvolution", defaultValue = "false")
	private boolean requireEvolution;

	public void execute() throws MojoFailureException {
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		try {
			Path migratorRoot = (migratorSourceRoot != null) ? migratorSourceRoot.toPath() : null;
			Report report = EvolutionResourceCheckEngine.check(evolution.toPath(), authoredVersionNsUris(), migratorRoot);
			for (String line : report.render().split("\n", -1)) {
				String trimmed = line.trim();
				if (trimmed.startsWith("STALE:") || trimmed.startsWith("ORPHAN:") || trimmed.startsWith("DANGLING:")) {
					getLog().warn(trimmed);
				} else if (!line.isEmpty()) {
					getLog().info(line);
				}
			}
			if (report.hasStructuralDrift() && failOnStale) {
				throw new MojoFailureException("Evolution snapshot has structural drift: "
						+ report.getMissingVersions().size() + " missing / " + report.getOrphanVersions().size()
						+ " orphan version(s), " + report.getMissingMigrators().size() + " missing / "
						+ report.getOrphanMigrators().size() + " orphan migrator(s) (see above); regenerate with "
						+ "emodel:write-evolution.");
			}
			if (report.hasOverlayDrift() && failOnOverlayDrift) {
				throw new MojoFailureException("Evolution snapshot has overlay drift: "
						+ report.getDanglingHandlers().size()
						+ " content handler(s) match no declared nsURI (see above).");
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
