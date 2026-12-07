package com.humanfactor.emf.emodel.osgi;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.function.Predicate;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import org.osgi.framework.Bundle;
import org.osgi.framework.BundleException;
import org.osgi.framework.Constants;
import org.osgi.framework.launch.Framework;
import org.osgi.framework.launch.FrameworkFactory;
import org.osgi.framework.wiring.FrameworkWiring;

/** An Equinox framework with the OSGi bundles on the test classpath installed and resolved. */
final class Equinox implements AutoCloseable {

	/** The bundles that come with Eclipse, or need it, rather than with a plain OSGi application. */
	static final Predicate<String> ECLIPSE = name -> name.startsWith("org.eclipse.core.")
			|| name.startsWith("org.eclipse.equinox.") || name.startsWith("org.eclipse.emf.codegen")
			|| name.startsWith("org.eclipse.jdt.") || name.startsWith("org.eclipse.debug.")
			|| name.startsWith("org.eclipse.text") || name.equals("com.humanfactor.emf.util.projectmap.standalone")
			|| name.equals("com.humanfactor.emf.util.projectmap")
			|| name.equals("com.humanfactor.emf.emodel.evolutionbuilder.projectmap");

	final Framework framework;
	/** The installed bundles, by symbolic name. */
	final Map<String, Bundle> bundles = new LinkedHashMap<>();

	/**
	 * Starts Equinox, storing in {@code storage}, with every bundle on the test classpath but those {@code leaveOut}
	 * names, and resolves them.
	 */
	Equinox(Path storage, Predicate<String> leaveOut) throws IOException, BundleException {
		Map<String, String> config = new HashMap<>();
		config.put(Constants.FRAMEWORK_STORAGE, storage.toString());
		config.put(Constants.FRAMEWORK_STORAGE_CLEAN, Constants.FRAMEWORK_STORAGE_CLEAN_ONFIRSTINIT);
		framework = ServiceLoader.load(FrameworkFactory.class).iterator().next().newFramework(config);
		framework.start();
		for (Map.Entry<String, File> entry : classpathBundles().entrySet()) {
			if (!leaveOut.test(entry.getKey())) {
				bundles.put(entry.getKey(),
						framework.getBundleContext().installBundle("reference:" + entry.getValue().toURI()));
			}
		}
		resolve();
	}

	void resolve() {
		framework.adapt(FrameworkWiring.class).resolveBundles(null);
	}

	Bundle install(File jar) throws BundleException {
		return framework.getBundleContext().installBundle(jar.toURI().toString());
	}

	@Override
	public void close() throws Exception {
		framework.stop();
		framework.waitForStop(10_000);
	}

	/** Every OSGi bundle on the test classpath, jar or directory, by symbolic name, but the framework itself. */
	static Map<String, File> classpathBundles() throws IOException {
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
			try (InputStream in = new FileInputStream(manifest)) {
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
