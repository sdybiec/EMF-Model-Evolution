package com.humanfactor.emf.emodel.osgi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleException;
import org.osgi.framework.wiring.BundleWiring;

/**
 * Cambium's runtime bundles in Equinox, as an Eclipse or OSGi application has them: each must resolve against what it
 * imports, start, and load every class it holds through its own class loader. A wrong version range, an import of a
 * package nobody exports, or a class whose imports bnd missed (a reflective load, say) fails here, naming the bundle
 * and the cause, instead of in an application.
 * <p>
 * Two setups: with Eclipse's runtime and EMF's code generator present, so the optional imports are wired and every
 * class can load; and without them, as a plain OSGi application has it, where the optional imports stay unwired and
 * the bundles that need Eclipse's workspace are left out ({@link Equinox#ECLIPSE}: the project map and its
 * evolution builder). Since 2.0 the standalone project map runs there too. Both setups have what slf4j 2 needs in
 * OSGi, as an application must: a Service Loader Mediator (SPI Fly) and a provider.
 */
class OsgiResolutionTest {

	/** Cambium's runtime bundles, which must all resolve and start in the full setup. */
	static final List<String> CAMBIUM = List.of("com.humanfactor.emf.emodel",
			"com.humanfactor.emf.emodel.partitioning", "com.humanfactor.emf.util.projectmap.standalone",
			"com.humanfactor.emf.util.projectmap", "com.humanfactor.emf.emodel.evolutionbuilder",
			"com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	/** What Cambium's optional imports come from: present in the full setup, so they must be wired there. */
	private static final List<String> OPTIONAL_PROVIDERS = List.of("org.eclipse.core.runtime",
			"org.eclipse.emf.codegen.ecore");

	@Test
	void everyBundleResolvesStartsAndLoadsItsClassesWithEclipse(@TempDir Path storage) throws Exception {
		check(storage, name -> false, CAMBIUM, true);
	}

	@Test
	void theBundlesThatDoNotNeedEclipseResolveAndStartWithoutIt(@TempDir Path storage) throws Exception {
		List<String> plain = new ArrayList<>(CAMBIUM);
		plain.removeIf(Equinox.ECLIPSE);
		check(storage, Equinox.ECLIPSE, plain, false);
	}

	/**
	 * emodel exports its implementation package {@code x-internal}: no other Cambium bundle imports it, so it can
	 * change in a minor release.
	 */
	@Test
	void noOtherBundleImportsEmodelsInternalPackage(@TempDir Path storage) throws Exception {
		try (Equinox equinox = new Equinox(storage, name -> false)) {
			List<String> importers = new ArrayList<>();
			for (String name : CAMBIUM) {
				String imports = equinox.bundles.get(name).getHeaders().get("Import-Package");
				if (!name.equals("com.humanfactor.emf.emodel") && imports != null
						&& imports.matches("(?s).*com\\.humanfactor\\.emf\\.emodel\\.impl($|[;,\\s].*)")) {
					importers.add(name);
				}
			}
			assertEquals(List.of(), importers, "import com.humanfactor.emf.emodel.impl");
		}
	}

	/**
	 * Installs the test classpath's bundles but those {@code leaveOut} names in a fresh Equinox, resolves them, and
	 * checks each of {@code expected}: resolved, started, and, with {@code loadClasses}, every class it holds
	 * loadable.
	 */
	private static void check(Path storage, Predicate<String> leaveOut, List<String> expected, boolean loadClasses)
			throws Exception {
		try (Equinox equinox = new Equinox(storage, leaveOut)) {
			assertTrue(equinox.bundles.keySet().containsAll(expected), "on the test classpath: "
					+ equinox.bundles.keySet());
			List<String> problems = new ArrayList<>();
			for (String provider : loadClasses ? OPTIONAL_PROVIDERS : List.<String>of()) {
				Bundle bundle = equinox.bundles.get(provider);
				if (bundle == null || (bundle.getState() & (Bundle.RESOLVED | Bundle.ACTIVE | Bundle.STARTING)) == 0) {
					problems.add("the optional provider " + provider + " does not resolve: " + whyNot(bundle));
				}
			}
			int classes = 0;
			for (String name : expected) {
				Bundle bundle = equinox.bundles.get(name);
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
				assertEquals(Bundle.ACTIVE, equinox.bundles.get(name).getState(), name);
			}
			if (loadClasses) {
				assertTrue(classes > 100, "loaded " + classes + " classes");
			}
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
}
