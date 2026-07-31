package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;

import com.humanfactor.emf.tools.model.LineagePlan;
import com.humanfactor.emf.tools.model.LineagePlan.BundlePlan;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Reconciles a project's {@code plugin.xml}(s) with the canonical model imported from them — the v2
 * <b>plan/apply</b> flow for the framework-managed registrations. It reconstructs the {@link
 * com.humanfactor.emf.tools.model.Lineage} from the existing declarations, re-projects the canonical form of each
 * bundle, and reports the drift: a mis-routed extension, a version declared as both dynamic and generated, a
 * duplicate, or merely non-canonical formatting.
 *
 * <p>By default it is a <b>dry-run</b>: it prints the plan and writes nothing. Pass {@code -Demf.dryRun=false}
 * to apply — each drifted bundle is rewritten to its canonical, reconciled content (foreign extensions
 * preserved). Applying is idempotent; a clean project is a no-op.
 *
 * <pre>{@code
 * # single project
 * mvn com.humanfactor.emf:emodel-maven-plugin:reconcile-plugin-xml -Demf.pluginXml=src/main/resources/plugin.xml
 * # split reactor, apply
 * mvn com.humanfactor.emf:emodel-maven-plugin:reconcile-plugin-xml -Demf.dryRun=false \
 *     -Demf.livingPluginXml=model/src/main/resources/plugin.xml \
 *     -Demf.legacyPluginXml=legacy/src/main/resources/plugin.xml \
 *     -Demf.migrationPluginXml=migration/src/main/resources/plugin.xml
 * }</pre>
 */
@Mojo(name = "reconcile-plugin-xml", requiresProject = false, threadSafe = true)
public class ReconcilePluginXmlMojo extends AbstractMojo {

	/** The single-project bundle's {@code plugin.xml} (mutually exclusive with the split trio). */
	@Parameter(property = "emf.pluginXml")
	private File pluginXml;

	@Parameter(property = "emf.livingPluginXml")
	private File livingPluginXml;
	@Parameter(property = "emf.legacyPluginXml")
	private File legacyPluginXml;
	@Parameter(property = "emf.migrationPluginXml")
	private File migrationPluginXml;

	/** When true (the default), print the plan and write nothing; set false to apply the reconcile. */
	@Parameter(property = "emf.dryRun", defaultValue = "true")
	private boolean dryRun;

	@Override
	public void execute() throws MojoFailureException {
		try {
			LineagePlan plan = plan();
			if (plan.isClean()) {
				getLog().info("plugin.xml reconcile: clean — every bundle is canonical and consistent with the model");
				return;
			}
			getLog().info("plugin.xml reconcile plan:\n" + plan.render());
			for (BundlePlan b : plan.changed()) {
				String how = b.diff().isEmpty() ? "re-canonicalize" : "fix declaration drift in";
				getLog().info("  would " + how + " " + b.path());
			}
			if (dryRun) {
				getLog().info("dry-run: no files written. Pass -Demf.dryRun=false to apply.");
				return;
			}
			List<Path> written = plan.apply();
			for (Path p : written) {
				getLog().info("reconciled " + p);
			}
			getLog().info("plugin.xml reconcile: applied to " + written.size() + " bundle(s)");
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("plugin.xml reconcile failed: " + e.getMessage(), e);
		}
	}

	private LineagePlan plan() throws ScaffoldException, IOException, MojoFailureException {
		boolean split = livingPluginXml != null || legacyPluginXml != null || migrationPluginXml != null;
		if (split) {
			if (pluginXml != null) {
				throw new MojoFailureException("Configure either -Demf.pluginXml (single project) OR the split trio "
						+ "(-Demf.livingPluginXml/-Demf.legacyPluginXml/-Demf.migrationPluginXml), not both.");
			}
			return LineagePlan.forSplit(path(livingPluginXml), path(legacyPluginXml), path(migrationPluginXml));
		}
		if (pluginXml != null) {
			return LineagePlan.forSingleProject(pluginXml.toPath());
		}
		throw new MojoFailureException("Nothing to reconcile: pass -Demf.pluginXml (single project) or the split trio "
				+ "(-Demf.livingPluginXml/-Demf.legacyPluginXml/-Demf.migrationPluginXml).");
	}

	private static Path path(File file) {
		return file == null ? null : file.toPath();
	}
}
