package com.humanfactor.emf.tools.render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.humanfactor.emf.tools.spec.EModelProjectSpec;
import com.humanfactor.emf.tools.scaffold.ProjectScaffold;

/**
 * The one place that maps a split bundle's <b>role</b> to its managed manifest <b>content</b> — the {@code
 * Require-Bundle} the generated code needs and the {@code Export-Package} the bundle provides (the
 * "bundle-dependency content half" of the v2 design, §8 / §14). Where {@link BundleLayout} owns <em>where</em>
 * a bundle's files live, this owns <em>what a bundle depends on and exposes</em>:
 *
 * <ul>
 * <li>the <b>model</b> (living) bundle requires the framework + EMF and, when generated, exports its tip
 *     package so the migration bundle's cross-version copier can reach the tip types;</li>
 * <li>the <b>legacy</b> bundle requires the core framework + EMF (it ships frozen Ecores + generated code);</li>
 * <li>the <b>migration</b> bundle requires the framework + EMF + the living and legacy bundles (its terminal
 *     type-safe copier's cross-version edge), and exports its {@code .builder} package;</li>
 * <li>the <b>runtime</b> bundle requires the framework + EMF + the migration bundle, and exports its {@code
 *     .runtime} facade package.</li>
 * </ul>
 *
 * <p>The framework-bundle sets that were embedded in the manifest scaffold now live here as the single source;
 * {@link TychoScaffold}'s per-role manifests render from these {@link Requirements}. Immutable; JDK-only.
 */
public final class BundleDependencies {

	/** The framework bundles the generated copier / evolution builder import (as {@code Require-Bundle}). */
	public static final List<String> FRAMEWORK_BUNDLES = List.of(
			"com.humanfactor.emf.emodel",
			"com.humanfactor.emf.emodel.evolutionbuilder",
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	/** The EMF bundles the frozen Ecores / generated code need. */
	public static final List<String> EMF_BUNDLES = List.of(
			"org.eclipse.emf.ecore",
			"org.eclipse.emf.ecore.xmi");

	private BundleDependencies() {
	}

	/** A bundle's managed manifest content: the {@code Require-Bundle} it needs and the {@code Export-Package} it provides. */
	public record Requirements(List<String> requireBundle, List<String> exportPackage) {
		public Requirements {
			requireBundle = copy(requireBundle);
			exportPackage = copy(exportPackage);
		}

		private static List<String> copy(List<String> list) {
			return list == null ? List.of() : Collections.unmodifiableList(new ArrayList<String>(list));
		}
	}

	/** The MODEL (living) bundle: framework + EMF; exports its tip package when generated (a dynamic tip has none). */
	public static Requirements model(EModelProjectSpec spec) {
		List<String> export = spec.isGenerated()
				? List.of(spec.getBasePackage() + "." + spec.getModelName().toLowerCase())
				: List.of();
		return new Requirements(frameworkAndEmf(), export);
	}

	/** The LEGACY bundle: the core framework bundle + EMF; exports nothing initially (a split adds its frozen packages). */
	public static Requirements legacy() {
		List<String> require = new ArrayList<String>();
		require.add(FRAMEWORK_BUNDLES.get(0)); // com.humanfactor.emf.emodel
		require.addAll(EMF_BUNDLES);
		return new Requirements(require, List.of());
	}

	/**
	 * The MIGRATION bundle: framework + EMF + the living and legacy bundles (so the terminal type-safe copier's
	 * cross-version edge resolves); exports {@code <builderPackageBase>.builder}.
	 */
	public static Requirements migration(EModelProjectSpec spec, String livingBundle, String builderPackageBase) {
		List<String> require = frameworkAndEmf();
		require.add(livingBundle);
		require.add(ProjectScaffold.legacyArtifactId(spec));
		return new Requirements(require, List.of(builderPackageBase + ".builder"));
	}

	/** The RUNTIME bundle: framework + EMF + the migration bundle; exports {@code <facadeBasePackage>.runtime}. */
	public static Requirements runtime(String migrationBundle, String facadeBasePackage) {
		List<String> require = frameworkAndEmf();
		require.add(migrationBundle);
		return new Requirements(require, List.of(facadeBasePackage + ".runtime"));
	}

	private static List<String> frameworkAndEmf() {
		List<String> require = new ArrayList<String>(FRAMEWORK_BUNDLES);
		require.addAll(EMF_BUNDLES);
		return require;
	}
}
