package com.humanfactor.emf.emodel.registry;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Discovers {@link IMigrator} implementations on the classpath by scanning a package for concrete
 * classes and instantiating them via their public no-argument constructor — so a migrator becomes
 * part of the evolution simply by <em>existing</em> in the scanned package, with no hand-written
 * {@code registry.put(...)} or evolution-builder edit.
 *
 * <p>Each migrator self-describes its step through {@link IMigrator#getSourceEModelPackageURI()} /
 * {@link IMigrator#getTargetEModelPackageURI()}, so the chain can be reassembled from the scan by
 * nsURI (the same way the registry-driven wiring already links it). This is the auto-discovery the
 * hand-listed evolution builders replace.
 *
 * <p>JDK-only classpath walking (directory and jar entries); no external scanning library.
 */
public final class ClasspathMigratorScanner {

	private static final Logger logger = LoggerFactory.getLogger(ClasspathMigratorScanner.class);

	private ClasspathMigratorScanner() {
	}

	/** Scans {@code packageName} with the current thread's context classloader. */
	public static List<IMigrator> scan(String packageName) {
		ClassLoader loader = Thread.currentThread().getContextClassLoader();
		if (loader == null) {
			loader = ClasspathMigratorScanner.class.getClassLoader();
		}
		return scan(packageName, loader);
	}

	/**
	 * Finds every concrete {@link IMigrator} with a public no-argument constructor in
	 * {@code packageName} (and its sub-packages), instantiated. Classes that cannot be loaded or
	 * instantiated are logged and skipped, never fatal.
	 */
	public static List<IMigrator> scan(String packageName, ClassLoader loader) {
		List<IMigrator> migrators = new ArrayList<IMigrator>();
		for (String className : classNamesIn(packageName, loader)) {
			IMigrator migrator = tryInstantiate(className, loader);
			if (migrator != null) {
				migrators.add(migrator);
			}
		}
		return migrators;
	}

	/**
	 * Scans {@code packageName} and registers every discovered migrator into {@code registry}, keyed
	 * by its source nsURI (the registry's key). Returns the number registered.
	 */
	public static int registerInto(IMigrator.Registry registry, String packageName, ClassLoader loader) {
		List<IMigrator> migrators = scan(packageName, loader);
		for (IMigrator migrator : migrators) {
			registry.put(migrator.getSourceEModelPackageURI(), migrator);
			logger.debug("Registered scanned migrator " + migrator.getClass().getName() + " ("
					+ migrator.getSourceEModelPackageURI() + " -> " + migrator.getTargetEModelPackageURI() + ")");
		}
		return migrators.size();
	}

	private static IMigrator tryInstantiate(String className, ClassLoader loader) {
		Class<?> type;
		try {
			type = Class.forName(className, false, loader);
		} catch (Throwable t) {
			return null; // unloadable (e.g. missing optional dependency) — skip
		}
		if (!IMigrator.class.isAssignableFrom(type) || type.isInterface()
				|| Modifier.isAbstract(type.getModifiers())) {
			return null;
		}
		try {
			return (IMigrator) type.getDeclaredConstructor().newInstance();
		} catch (NoSuchMethodException e) {
			logger.warn("Skipping migrator " + className + ": no public no-argument constructor");
			return null;
		} catch (Throwable t) {
			logger.warn("Skipping migrator " + className + ": " + t);
			return null;
		}
	}

	/** The fully-qualified names of classes under {@code packageName}, from every classpath root. */
	private static List<String> classNamesIn(String packageName, ClassLoader loader) {
		List<String> names = new ArrayList<String>();
		String path = packageName.replace('.', '/');
		Enumeration<URL> roots;
		try {
			roots = loader.getResources(path);
		} catch (IOException e) {
			logger.warn("Could not enumerate package '" + packageName + "': " + e);
			return names;
		}
		while (roots.hasMoreElements()) {
			URL root = roots.nextElement();
			if ("file".equals(root.getProtocol())) {
				collectFromDirectory(new File(decode(root.getPath())), packageName, names);
			} else if ("jar".equals(root.getProtocol())) {
				collectFromJar(root, path, names);
			}
		}
		return names;
	}

	private static void collectFromDirectory(File dir, String packageName, List<String> names) {
		File[] entries = dir.listFiles();
		if (entries == null) {
			return;
		}
		for (File entry : entries) {
			if (entry.isDirectory()) {
				collectFromDirectory(entry, packageName + "." + entry.getName(), names);
			} else if (entry.getName().endsWith(".class") && !entry.getName().contains("$")) {
				names.add(packageName + "." + entry.getName().substring(0, entry.getName().length() - ".class".length()));
			}
		}
	}

	private static void collectFromJar(URL root, String path, List<String> names) {
		try {
			JarURLConnection connection = (JarURLConnection) root.openConnection();
			JarFile jar = connection.getJarFile();
			Enumeration<JarEntry> entries = jar.entries();
			while (entries.hasMoreElements()) {
				String name = entries.nextElement().getName();
				if (name.startsWith(path + "/") && name.endsWith(".class") && !name.contains("$")) {
					String className = name.substring(0, name.length() - ".class".length()).replace('/', '.');
					names.add(className);
				}
			}
		} catch (IOException e) {
			logger.warn("Could not read jar for '" + path + "': " + e);
		}
	}

	private static String decode(String path) {
		try {
			return URLDecoder.decode(path, StandardCharsets.UTF_8.name());
		} catch (Exception e) {
			return path;
		}
	}
}
