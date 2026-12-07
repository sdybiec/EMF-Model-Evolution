package com.humanfactor.emf.emodel.osgi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleException;
import org.osgi.framework.Constants;
import org.osgi.framework.launch.Framework;
import org.osgi.framework.launch.FrameworkFactory;
import org.osgi.framework.wiring.BundleWiring;
import org.osgi.framework.wiring.FrameworkWiring;

/**
 * Cambium's runtime bundles in Equinox, as an Eclipse or OSGi application has them: each must resolve against what it
 * imports, start, and load every class it holds through its own class loader. A wrong version range, an import of a
 * package nobody exports, or a class whose imports bnd missed (a reflective load, say) fails here, naming the bundle
 * and the cause, instead of in an application.
 * <p>
 * Two setups: with Eclipse's runtime and EMF's code generator present, so the optional imports are wired and every
 * class can load; and without them, as a plain OSGi application has it, where the optional imports stay unwired and
 * the bundles that need Eclipse are left out. Both have what slf4j 2 needs in OSGi, as an application must: a
 * Service Loader Mediator (SPI Fly) and a provider.
 */
class OsgiResolutionTest {

	/** Cambium's runtime bundles, which must all resolve and start in the full setup. */
	private static final List<String> CAMBIUM = List.of("com.humanfactor.emf.emodel",
			"com.humanfactor.emf.emodel.partitioning", "com.humanfactor.emf.util.projectmap.standalone",
			"com.humanfactor.emf.util.projectmap", "com.humanfactor.emf.emodel.evolutionbuilder",
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	/** What Cambium's optional imports come from: present in the full setup, so they must be wired there. */
	private static final List<String> OPTIONAL_PROVIDERS = List.of("org.eclipse.core.runtime",
			"org.eclipse.emf.codegen.ecore");

	/**
	 * The bundles that need Eclipse, so are not in the plain setup: the project map and its evolution builder use
	 * Eclipse's workspace ({@code org.eclipse.core.resources}), and the standalone project map's activator is an EMF
	 * plugin's, an Eclipse {@code Plugin}. The standalone map is for Java SE, where it scans the classpath for what
	 * Eclipse's registry provides in OSGi.
	 */
	private static final List<String> NEEDS_ECLIPSE = List.of("com.humanfactor.emf.util.projectmap.standalone",
			"com.humanfactor.emf.util.projectmap", "com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	@Test
	void everyBundleResolvesStartsAndLoadsItsClassesWithEclipse(@TempDir Path storage) throws Exception {
		Map<String, File> bundles = classpathBundles();
		check(bundles, storage, CAMBIUM, true);
	}

	@Test
	void theBundlesThatDoNotNeedEclipseResolveAndStartWithoutIt(@TempDir Path storage) throws Exception {
		Map<String, File> bundles = classpathBundles();
		Predicate<String> eclipse = name -> name.startsWith("org.eclipse.core.") || name.startsWith("org.eclipse.equinox.")
				|| name.startsWith("org.eclipse.emf.codegen") || name.startsWith("org.eclipse.jdt.")
				|| name.startsWith("org.eclipse.debug.") || name.startsWith("org.eclipse.text")
				|| NEEDS_ECLIPSE.contains(name);
		bundles.keySet().removeIf(eclipse);
		List<String> plain = new ArrayList<>(CAMBIUM);
		plain.removeAll(NEEDS_ECLIPSE);
		check(bundles, storage, plain, false);
	}

	/**
	 * Installs {@code bundles} in a fresh Equinox, resolves them, and checks each of {@code expected}: resolved,
	 * started, and, with {@code loadClasses}, every class it holds loadable.
	 */
	private static void check(Map<String, File> bundles, Path storage, List<String> expected, boolean loadClasses)
			throws Exception {
		assertTrue(bundles.keySet().containsAll(expected), "on the test classpath: " + bundles.keySet());
		Map<String, String> config = new HashMap<>();
		config.put(Constants.FRAMEWORK_STORAGE, storage.toString());
		config.put(Constants.FRAMEWORK_STORAGE_CLEAN, Constants.FRAMEWORK_STORAGE_CLEAN_ONFIRSTINIT);
		config.put("osgi.console", null);
		Framework framework = ServiceLoader.load(FrameworkFactory.class).iterator().next().newFramework(config);
		framework.start();
		try {
			Map<String, Bundle> installed = new LinkedHashMap<>();
			for (Map.Entry<String, File> entry : bundles.entrySet()) {
				installed.put(entry.getKey(), framework.getBundleContext()
						.installBundle("reference:" + entry.getValue().toURI()));
			}
			framework.adapt(FrameworkWiring.class).resolveBundles(null);
			List<String> problems = new ArrayList<>();
			for (String provider : loadClasses ? OPTIONAL_PROVIDERS : List.<String>of()) {
				Bundle bundle = installed.get(provider);
				if (bundle == null || (bundle.getState() & (Bundle.RESOLVED | Bundle.ACTIVE | Bundle.STARTING)) == 0) {
					problems.add("the optional provider " + provider + " does not resolve: " + whyNot(bundle));
				}
			}
			int classes = 0;
			for (String name : expected) {
				Bundle bundle = installed.get(name);
				try {
					bundle.start(); // reports why it does not resolve, or an activator that fails
				} catch (BundleException e) {
					problems.add(name + ": " + e.getMessage());
					continue;
				}
				if (loadClasses) {
					classes += loadEveryClass(bundle, problems);
				}
			}
			if (!problems.isEmpty()) {
				fail(problems.size() + " problems:\n  " + String.join("\n  ", problems));
			}
			for (String name : expected) {
				assertEquals(Bundle.ACTIVE, installed.get(name).getState(), name);
			}
			if (loadClasses) {
				assertTrue(classes > 100, "loaded " + classes + " classes");
			}
		} finally {
			framework.stop();
			framework.waitForStop(10_000);
		}
	}

	private static String whyNot(Bundle bundle) {
		if (bundle == null) {
			return "not on the test classpath";
		}
		try {
			bundle.start();
			return "?";
		} catch (BundleException e) {
			return e.getMessage();
		}
	}

	/**
	 * Loads every class in {@code bundle} through its own class loader, and their members' types with them, so a
	 * class that refers to a package the bundle does not import fails here. Returns how many it loaded.
	 */
	private static int loadEveryClass(Bundle bundle, List<String> problems) {
		BundleWiring wiring = bundle.adapt(BundleWiring.class);
		int loaded = 0;
		for (String resource : new TreeSet<>(wiring.listResources("/", "*.class", BundleWiring.LISTRESOURCES_RECURSE
				| BundleWiring.LISTRESOURCES_LOCAL))) {
			if (resource.endsWith("module-info.class") || resource.endsWith("package-info.class")) {
				continue;
			}
			String className = resource.substring(0, resource.length() - ".class".length()).replace('/', '.');
			try {
				Class<?> type = wiring.getClassLoader().loadClass(className);
				type.getDeclaredMethods();
				type.getDeclaredFields();
				type.getDeclaredConstructors();
				loaded++;
			} catch (ClassNotFoundException | LinkageError e) {
				problems.add(bundle.getSymbolicName() + ": " + className + " does not load: " + e);
			}
		}
		return loaded;
	}

	/** Every OSGi bundle on the test classpath, jar or directory, by symbolic name, but the framework itself. */
	private static Map<String, File> classpathBundles() throws IOException {
		String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
		Map<String, File> bundles = new LinkedHashMap<>();
		for (String entry : classpath.split(File.pathSeparator)) {
			File file = new File(entry);
			Manifest manifest = manifest(file);
			String name = manifest == null ? null : manifest.getMainAttributes().getValue(Constants.BUNDLE_SYMBOLICNAME);
			if (name == null) {
				continue;
			}
			name = name.split(";")[0].trim();
			if (!name.equals("org.eclipse.osgi") && !bundles.containsKey(name)) {
				bundles.put(name, file);
			}
		}
		return bundles;
	}

	private static Manifest manifest(File file) throws IOException {
		if (file.isDirectory()) {
			File manifest = new File(file, "META-INF/MANIFEST.MF");
			if (!manifest.isFile()) {
				return null;
			}
			try (java.io.InputStream in = new java.io.FileInputStream(manifest)) {
				return new Manifest(in);
			}
		}
		if (!file.isFile() || !file.getName().endsWith(".jar")) {
			return null;
		}
		try (JarFile jar = new JarFile(file)) {
			return jar.getManifest();
		}
	}
}
