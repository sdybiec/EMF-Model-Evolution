package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.engine.LineageDocEngine;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.identity.Version;
import com.humanfactor.emf.tools.spec.VersionSpec;

/**
 * Generates lineage documentation for a model from its version Ecores — a Mermaid version graph
 * plus a per-step table of what each step changed and the migration scenario(s) it implies
 * ({@link LineageDocEngine}). It discovers the versions under the corpus layout
 * {@code <host>/<Model>/<version>/<base>.ecore}, orders them, and diffs consecutive pairs.
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:lineage-doc \
 *     -Demf.modelName=Library \
 *     -Demf.modelDirectory=test.model/src/main/resources/model \
 *     -Demf.outputFile=docs/Library-Lineage.generated.md
 * }</pre>
 * Omit {@code outputFile} to print the document to the build log.
 */
@Mojo(name = "lineage-doc", requiresProject = false, threadSafe = true)
public class LineageDocMojo extends AbstractScaffoldMojo {

	@Parameter(property = "emf.modelName")
	private String modelName;

	@Parameter(property = "emf.modelDirectory", defaultValue = "src/main/resources/model")
	private File modelDirectory;

	@Parameter(property = "emf.nsUriBase")
	private String nsUriBase;

	@Parameter(property = "emf.modelFileBaseName")
	private String modelFileBaseName;

	/** Where to write the generated Markdown; if omitted, it is printed to the build log. */
	@Parameter(property = "emf.outputFile")
	private File outputFile;

	/** Skip execution entirely. */
	@Parameter(property = "emf.skip", defaultValue = "false")
	private boolean skip;

	public void execute() throws MojoFailureException {
		if (skip) {
			getLog().info("Skipping lineage-doc (emf.skip=true).");
			return;
		}
		modelName = require(modelName, "modelName", "Model name (e.g. Library)");
		VersionSpec conventions = new VersionSpec().setModelName(modelName).setNsUriBase(nsUriBase)
				.setModelFileBaseName(modelFileBaseName);
		Path modelRoot = modelDirectory.toPath().resolve(conventions.getHost()).resolve(modelName);

		// Bound to a build phase, this goal must not break a build that simply has nothing to
		// document yet — a project with no model dir or a single version is a no-op, not a failure.
		if (!Files.isDirectory(modelRoot)) {
			getLog().info("No versions under " + modelRoot + "; skipping lineage-doc.");
			return;
		}
		List<Path> orderedEcores = discover(modelRoot, conventions.getModelFileBaseName() + ".ecore");
		if (orderedEcores.size() < 2) {
			getLog().info("Only " + orderedEcores.size() + " version(s) under " + modelRoot
					+ "; nothing to document yet.");
			return;
		}

		try {
			String doc = LineageDocEngine.generate(modelName, orderedEcores);
			if (outputFile != null) {
				writeIfChanged(outputFile.toPath(), doc, orderedEcores.size() - 1);
			} else {
				for (String line : doc.split("\n", -1)) {
					getLog().info(line);
				}
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("lineage-doc failed: " + e.getMessage(), e);
		}
	}

	/** Writes only when the content differs, so a phase-bound run doesn't touch an up-to-date doc. */
	private void writeIfChanged(Path file, String doc, int steps) throws IOException {
		byte[] bytes = doc.getBytes(StandardCharsets.UTF_8);
		if (Files.isRegularFile(file) && java.util.Arrays.equals(Files.readAllBytes(file), bytes)) {
			getLog().info("Lineage doc up to date (" + steps + " step(s)): " + file);
			return;
		}
		Files.createDirectories(file.toAbsolutePath().getParent());
		Files.write(file, bytes);
		getLog().info("Wrote lineage doc (" + steps + " step(s)) to " + file);
	}

	/** Version subdirectories of {@code modelRoot} that contain the Ecore, ordered oldest-first. */
	private List<Path> discover(Path modelRoot, String ecoreFileName) throws MojoFailureException {
		List<Version> versions = new ArrayList<Version>();
		try (java.util.stream.Stream<Path> entries = Files.list(modelRoot)) {
			for (Path entry : (Iterable<Path>) entries::iterator) {
				if (!Files.isDirectory(entry) || !Files.isRegularFile(entry.resolve(ecoreFileName))) {
					continue;
				}
				try {
					versions.add(Version.parse(entry.getFileName().toString()));
				} catch (ScaffoldException ignored) {
					// not a version directory — skip
				}
			}
		} catch (IOException e) {
			throw new MojoFailureException("could not list versions under " + modelRoot + ": " + e.getMessage(), e);
		}
		Collections.sort(versions, Comparator.naturalOrder());
		List<Path> ecores = new ArrayList<Path>();
		for (Version version : versions) {
			ecores.add(modelRoot.resolve(version.toString()).resolve(ecoreFileName));
		}
		return ecores;
	}
}
