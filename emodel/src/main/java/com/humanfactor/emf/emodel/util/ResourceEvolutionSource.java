package com.humanfactor.emf.emodel.util;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.registry.IMigrator;

/**
 * Builds an {@link EModelEvolution} by <b>reading a serialized {@code .evolution} resource</b>
 * instead of scanning the classpath.
 * <p>
 * The default runtime path ({@code StandaloneProjectMap}) walks every entry on {@code
 * java.class.path}, opening each jar to look for {@code plugin.xml} — O(number of bundles), which
 * hurts on large classpaths. This is the opt-in alternative: it deserializes the lineage graph from
 * one resource (O(1)), and makes its dynamic packages resolvable <em>without</em> the scan by
 * registering, in the global {@link EcorePlugin#getPlatformResourceMap() platform resource map},
 * only the projects the evolution actually references — each located via the {@link ClassLoader} in
 * O(referenced-projects) lookups, not a jar walk. Generated packages already resolve by class name.
 * <p>
 * <b>Migrators.</b> {@link #load load} also wires each step's migrator into
 * {@code IMigrator.Registry.INSTANCE} by {@code Class.forName} on the {@code migratorClassName}
 * recorded in the resource — no scan. A pre-migrator-class-name resource carries no such names;
 * {@link #needsMigratorScan(EModelEvolution)} reports this so a caller can fall back to a narrow
 * {@code ClasspathMigratorScanner.scan(migratorPackage)} (one package, not the whole classpath). A
 * <em>declared</em> class name that cannot be resolved fails hard with {@link MigratorWiringException}
 * (see {@link #wireMigratorsByClassName(EModelEvolution, ClassLoader)}) — the read path must not
 * silently drop an upgrade step.
 */
public final class ResourceEvolutionSource {

	private static final Logger logger = LoggerFactory.getLogger(ResourceEvolutionSource.class);

	private ResourceEvolutionSource() {
	}

	/**
	 * Loads the evolution from a classpath resource (e.g. {@code "model/library.evolution"}), locating
	 * it and its dynamic packages via {@code classLoader}. No classpath scan.
	 */
	public static EModelEvolution loadFromClasspath(String classpathResource, ClassLoader classLoader)
			throws IOException {
		ClassLoader loader = classLoader != null ? classLoader : ResourceEvolutionSource.class.getClassLoader();
		URL url = loader.getResource(classpathResource);
		if (url == null) {
			throw new FileNotFoundException("Evolution resource not found on the classpath: " + classpathResource);
		}
		return load(url.toString(), loader);
	}

	/**
	 * Loads the evolution from an explicit resource URI (a {@code file:}/{@code archive:}/{@code
	 * platform:} URI), using {@code classLoader} to resolve the dynamic packages' {@code
	 * platform:/plugin} URIs. No classpath scan.
	 */
	public static EModelEvolution load(String evolutionResourceURI, ClassLoader classLoader) throws IOException {
		ClassLoader loader = classLoader != null ? classLoader : ResourceEvolutionSource.class.getClassLoader();
		EModelEvolution evolution = EModelEvolutionUtil.loadEModelEvolution(evolutionResourceURI);
		resolvePackageUris(evolution, loader);
		wireMigratorsByClassName(evolution, loader);
		return evolution;
	}

	/**
	 * Wires each step's migrator into the global {@link IMigrator.Registry} by {@code Class.forName} on
	 * the class name recorded in the resource (stage 2) — no classpath scan. Steps without a recorded
	 * class name are skipped (a pre-stage-2 resource; {@link #needsMigratorScan(EModelEvolution)} reports
	 * whether any remain so a caller can fall back to a narrow package scan).
	 *
	 * <p><b>Fail-hard:</b> a step that <em>declares</em> a {@code migratorClassName} which cannot be
	 * resolved and instantiated throws {@link MigratorWiringException} — as the read path becomes the
	 * default source, a declared-but-missing migrator must not silently drop an upgrade step. Use
	 * {@link #wireMigratorsByClassName(EModelEvolution, ClassLoader, boolean)} with {@code false} for the
	 * lenient (log-and-continue) behavior in diagnostics or genuinely-optional-migrator scenarios.
	 */
	public static void wireMigratorsByClassName(EModelEvolution evolution, ClassLoader classLoader) {
		wireMigratorsByClassName(evolution, classLoader, true);
	}

	/**
	 * As {@link #wireMigratorsByClassName(EModelEvolution, ClassLoader)}, but {@code failOnUnresolvable}
	 * chooses the policy: {@code true} (the default) throws {@link MigratorWiringException} listing every
	 * declared migrator class that could not be wired; {@code false} logs each and continues.
	 */
	public static void wireMigratorsByClassName(EModelEvolution evolution, ClassLoader classLoader,
			boolean failOnUnresolvable) {
		List<String> unresolvable = new ArrayList<String>();
		for (EModel model : evolution.getModels()) {
			Migrator migrator = model.getMigrator();
			if (migrator == null) {
				continue;
			}
			String className = migrator.getMigratorClassName();
			if (className == null || className.trim().isEmpty()) {
				continue;
			}
			try {
				IMigrator wired = (IMigrator) Class.forName(className, true, classLoader).getDeclaredConstructor()
						.newInstance();
				IMigrator.Registry.INSTANCE.put(wired.getSourceEModelPackageURI(), wired);
				logger.debug("Wired migrator " + className + " by name (" + wired.getSourceEModelPackageURI() + ")");
			} catch (Throwable t) {
				if (failOnUnresolvable) {
					logger.error("Declared migrator '" + className + "' could not be wired: " + t);
					unresolvable.add(className + " (" + t.getClass().getSimpleName()
							+ (t.getMessage() != null ? ": " + t.getMessage() : "") + ")");
				} else {
					logger.warn("Could not wire migrator '" + className + "' by name (lenient): " + t);
				}
			}
		}
		if (failOnUnresolvable && !unresolvable.isEmpty()) {
			throw new MigratorWiringException("The evolution declares " + unresolvable.size()
					+ " migrator(s) that could not be resolved on the classpath — read mode would silently drop "
					+ "that many upgrade step(s). Ensure the migrator jar(s) are present (or wire leniently). "
					+ "Unresolvable: " + unresolvable, unresolvable);
		}
	}

	/**
	 * Whether the evolution still has a migrator step with no recorded class name — i.e. a pre-stage-2
	 * resource whose migrators a reader must still discover by a (narrow) classpath scan.
	 */
	public static boolean needsMigratorScan(EModelEvolution evolution) {
		for (EModel model : evolution.getModels()) {
			Migrator migrator = model.getMigrator();
			if (migrator != null
					&& (migrator.getMigratorClassName() == null || migrator.getMigratorClassName().trim().isEmpty())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Rewrites each descriptor's {@code platform:/plugin/<project>/<tail>} URI to a directly-loadable
	 * absolute URI resolved through the {@link ClassLoader} — {@code archive:file:…jar!/<tail>} for a
	 * jar, or the exploded classes dir. That is what lets a dynamic package's ecore load without the
	 * classpath scan: the scan records absolute {@code archive:} URIs, and this reproduces that at load
	 * time from the portable form, one class-loader lookup per descriptor. (Rewriting the URI is more
	 * robust than populating {@code EcorePlugin.getPlatformResourceMap()}, whose platform URI map is
	 * computed and cached before a fresh {@code ResourceSetImpl} would consult it.) Operates on the
	 * in-memory evolution; unresolvable or non-portable URIs are left as-is.
	 */
	public static void resolvePackageUris(EModelEvolution evolution, ClassLoader classLoader) {
		for (EPackageEvolution packageEvolution : evolution.getPackageEvolutions()) {
			for (DynamicEPackageDescriptor descriptor : packageEvolution.getDynamicEPackageDescriptors()) {
				URI resolved = resolveViaClassLoader(descriptor.getEcoreFileURI(), descriptor.getProjectName(),
						classLoader);
				if (resolved != null) {
					descriptor.setEcoreFileURI(resolved);
				}
			}
			for (GeneratedEPackageDescriptor descriptor : packageEvolution.getGeneratedEPackageDescriptors()) {
				URI resolved = resolveViaClassLoader(descriptor.getGenModelURI(), descriptor.getProjectName(),
						classLoader);
				if (resolved != null) {
					descriptor.setGenModelURI(resolved);
				}
			}
		}
	}

	private static URI resolveViaClassLoader(URI uri, String project, ClassLoader classLoader) {
		if (uri == null) {
			return null;
		}
		// A nested package's URI carries a fragment (e.g. library.ecore#//person105); resolve the file
		// part and re-attach the fragment.
		String fragment = uri.fragment();
		URI fileURI = fragment != null ? uri.trimFragment() : uri;
		String tail = projectRelativeTail(fileURI, project);
		if (tail == null) {
			return null;
		}
		URL resource = classLoader.getResource(tail);
		if (resource == null) {
			logger.debug("Cannot locate '" + tail + "' on the class loader; leaving " + uri + " unresolved");
			return null;
		}
		String text = resource.toString();
		if (text.startsWith("jar:")) {
			// jar:file:/x.jar!/<tail>  ->  archive:file:/x.jar!/<tail>  (EMF's archive scheme)
			text = "archive:" + text.substring("jar:".length());
		}
		URI resolved = URI.createURI(text);
		return fragment != null ? resolved.appendFragment(fragment) : resolved;
	}

	/** The path inside the project for a {@code platform:/plugin/<project>/<tail>} (or absolute) URI. */
	private static String projectRelativeTail(URI uri, String project) {
		String text = uri.toString();
		if (project != null) {
			String prefix = "platform:/plugin/" + project + "/";
			if (text.startsWith(prefix)) {
				return text.substring(prefix.length());
			}
		}
		int bang = text.indexOf("!/");
		if (bang >= 0) {
			return text.substring(bang + 2);
		}
		int model = text.indexOf("/model/");
		return model >= 0 ? text.substring(model + 1) : null;
	}
}
