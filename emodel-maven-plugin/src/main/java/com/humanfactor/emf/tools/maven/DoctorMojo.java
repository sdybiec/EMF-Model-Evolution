package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.model.Lineage;
import com.humanfactor.emf.tools.model.LineageDoctor;
import com.humanfactor.emf.tools.model.LineageImporter;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Diagnoses a project's evolution model for internal-consistency defects — the {@code emodel doctor} of the v2
 * design (§7). It reconstructs the {@link Lineage} from the project's {@code plugin.xml}(s) and runs {@link
 * LineageDoctor}'s invariants: exactly one living tip, no duplicate version, every migrator advancing the
 * version and naming declared endpoints, and every version reaching the tip by some migrator chain.
 *
 * <p>Where {@code reconcile-plugin-xml} checks a bundle's declarations against the canonical projection, the
 * doctor checks the reconstructed model against itself — surfacing at build time the kind of defect that
 * otherwise appears late as an opaque runtime-scan symptom. Fails the build on any {@code ERROR} (pass {@code
 * -Demf.failOnError=false} to report without failing).
 *
 * <pre>{@code
 * mvn com.humanfactor.emf:emodel-maven-plugin:doctor -Demf.pluginXml=src/main/resources/plugin.xml
 * mvn com.humanfactor.emf:emodel-maven-plugin:doctor \
 *     -Demf.livingPluginXml=model/src/main/resources/plugin.xml \
 *     -Demf.legacyPluginXml=legacy/src/main/resources/plugin.xml \
 *     -Demf.migrationPluginXml=migration/src/main/resources/plugin.xml
 * }</pre>
 */
@Mojo(name = "doctor", requiresProject = false, threadSafe = true)
public class DoctorMojo extends AbstractMojo {

	/** The single-project bundle's {@code plugin.xml} (mutually exclusive with the split trio). */
	@Parameter(property = "emf.pluginXml")
	private File pluginXml;

	@Parameter(property = "emf.livingPluginXml")
	private File livingPluginXml;
	@Parameter(property = "emf.legacyPluginXml")
	private File legacyPluginXml;
	@Parameter(property = "emf.migrationPluginXml")
	private File migrationPluginXml;

	/** When true (the default), an {@code ERROR} finding fails the build; set false to report only. */
	@Parameter(property = "emf.failOnError", defaultValue = "true")
	private boolean failOnError;

	@Override
	public void execute() throws MojoFailureException {
		try {
			LineageDoctor.Report report = LineageDoctor.diagnose(lineage());
			if (report.isEmpty()) {
				getLog().info("doctor: healthy — the lineage satisfies every invariant");
				return;
			}
			for (LineageDoctor.Finding f : report.findings()) {
				String line = "[" + f.code() + "] " + f.message();
				if (f.severity() == LineageDoctor.Severity.ERROR) {
					getLog().error(line);
				} else {
					getLog().warn(line);
				}
			}
			if (!report.isHealthy() && failOnError) {
				throw new MojoFailureException("doctor found lineage invariant violations (see the log). "
						+ "Fix them, or pass -Demf.failOnError=false to report without failing.");
			}
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("doctor failed: " + e.getMessage(), e);
		}
	}

	private Lineage lineage() throws ScaffoldException, IOException, MojoFailureException {
		boolean split = livingPluginXml != null || legacyPluginXml != null || migrationPluginXml != null;
		if (split) {
			if (pluginXml != null) {
				throw new MojoFailureException("Configure either -Demf.pluginXml (single project) OR the split trio "
						+ "(-Demf.livingPluginXml/-Demf.legacyPluginXml/-Demf.migrationPluginXml), not both.");
			}
			return LineageImporter.fromSplit(read(livingPluginXml), read(legacyPluginXml), read(migrationPluginXml));
		}
		if (pluginXml != null) {
			return LineageImporter.fromSingleProject(read(pluginXml));
		}
		throw new MojoFailureException("Nothing to diagnose: pass -Demf.pluginXml (single project) or the split trio "
				+ "(-Demf.livingPluginXml/-Demf.legacyPluginXml/-Demf.migrationPluginXml).");
	}

	private static String read(File file) throws IOException {
		if (file == null) {
			return "";
		}
		Path p = file.toPath();
		return Files.isRegularFile(p) ? new String(Files.readAllBytes(p), StandardCharsets.UTF_8) : "";
	}
}
