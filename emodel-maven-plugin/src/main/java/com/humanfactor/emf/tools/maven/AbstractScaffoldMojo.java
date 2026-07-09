package com.humanfactor.emf.tools.maven;

import java.io.File;
import java.io.IOException;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Component;
import org.apache.maven.plugins.annotations.Parameter;
import org.codehaus.plexus.components.interactivity.Prompter;
import org.codehaus.plexus.components.interactivity.PrompterException;

import com.humanfactor.emf.tools.EvolutionWiringEngine;
import com.humanfactor.emf.tools.EvolutionWiringSpec;
import com.humanfactor.emf.tools.MigratorSpec;
import com.humanfactor.emf.tools.ScaffoldException;
import com.humanfactor.emf.tools.Version;

/**
 * Base for the scaffolding goals: resolves required inputs, prompting for any that are
 * omitted when the build is interactive, and failing with an actionable message when it
 * is not (e.g. under {@code -B}/{@code --batch-mode}).
 */
public abstract class AbstractScaffoldMojo extends AbstractMojo {

	/** Whether Maven is running interactively (false under {@code -B}/{@code --batch-mode}). */
	@Parameter(defaultValue = "${settings.interactiveMode}", readonly = true)
	protected boolean interactiveMode;

	@Component
	protected Prompter prompter;

	/**
	 * Returns {@code current} if it is set; otherwise prompts for it (interactive builds
	 * only) and returns the entered value; otherwise fails with a message naming the
	 * property to pass.
	 *
	 * @param current  the value supplied on the command line (may be null/blank).
	 * @param property the {@code emf.*} property name, e.g. {@code modelName}.
	 * @param label    the human prompt, e.g. {@code "Model name (e.g. Library)"}.
	 */
	protected String require(String current, String property, String label) throws MojoFailureException {
		if (current != null && !current.trim().isEmpty()) {
			return current.trim();
		}
		if (interactiveMode && prompter != null) {
			try {
				String value = prompter.prompt(label);
				if (value != null && !value.trim().isEmpty()) {
					return value.trim();
				}
			} catch (PrompterException e) {
				throw new MojoFailureException("Failed to read input for '" + property + "'", e);
			}
		}
		throw new MojoFailureException("Missing required parameter '" + property + "'. Pass -Demf." + property
				+ "=<value>, or run interactively (omit -B/--batch-mode) to be prompted.");
	}

	/**
	 * Returns {@code current} if set; otherwise prompts with a default (interactive
	 * builds only); otherwise returns {@code defaultValue} unchanged. For optional
	 * inputs that still benefit from a prompt.
	 */
	protected String promptWithDefault(String current, String label, String defaultValue) throws MojoFailureException {
		if (current != null && !current.trim().isEmpty()) {
			return current.trim();
		}
		if (interactiveMode && prompter != null) {
			try {
				String value = prompter.prompt(label, defaultValue);
				if (value != null && !value.trim().isEmpty()) {
					return value.trim();
				}
			} catch (PrompterException e) {
				throw new MojoFailureException("Failed to read input", e);
			}
		}
		return defaultValue;
	}

	/**
	 * Registers the step's migrator in {@code pluginXml} (adding the {@code <migrator>} element and
	 * bumping the terminal {@code emodel_evolution} uri), deriving the id / class / nsURIs from the
	 * {@link MigratorSpec} by the same conventions the scaffold uses. Idempotent; creates the file if
	 * absent. This is the wiring the goals otherwise leave to the developer — the source of the
	 * plugin.xml-vs-builder drift.
	 */
	protected void wirePluginXml(File pluginXml, MigratorSpec spec) throws MojoFailureException {
		try {
			String suffix = Version.parse(spec.getSourceVersion()).classSuffix();
			String migratorClass = spec.getMigratorPackage() + "." + spec.getMigratorClassPrefix() + suffix;
			String migratorId = spec.getBasePackage() + "." + spec.getModelName().toLowerCase() + "_migrator" + suffix;
			EvolutionWiringSpec wiring = new EvolutionWiringSpec()
					.setMigratorId(migratorId)
					.setMigratorClass(migratorClass)
					.setSourcePackageUri(spec.nsUriFor(spec.getSourceVersion()))
					.setTargetPackageUri(spec.nsUriFor(spec.getTargetVersion()))
					.setEvolutionLocation(spec.getModelName().toLowerCase() + ".evolution");
			EvolutionWiringEngine.Result result = EvolutionWiringEngine.wire(pluginXml.toPath(), wiring);
			getLog().info("plugin.xml (" + pluginXml + "): " + result.render());
		} catch (ScaffoldException e) {
			throw new MojoFailureException(e.getMessage(), e);
		} catch (IOException e) {
			throw new MojoFailureException("Failed to wire plugin.xml " + pluginXml + ": " + e.getMessage(), e);
		}
	}
}
