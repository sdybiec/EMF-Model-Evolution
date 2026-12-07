package com.humanfactor.emf.emodel.osgi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.osgi.framework.Bundle;

/**
 * The directory-scanning evolution builders, inside OSGi, on a model folder that is reachable only through its
 * bundle: a URL that {@code Bundle.getEntry} or the bundle's class loader gives, in a jar, with no Eclipse running.
 * The scan finds the model files through the bundle, as URLs that read.
 */
class BundleDirectoryScanTest {

	private static final String[] VERSIONS = { "1.0.0", "1.1.0", "2.0.0" };

	@TempDir
	Path temp;

	@Test
	void aFolderInABundleIsScannedThroughItsEntryUrlWithoutEclipse() throws Exception {
		try (Equinox equinox = new Equinox(temp.resolve("storage"), Equinox.ECLIPSE)) {
			Bundle models = equinox.install(modelsBundle());
			models.start();
			Bundle emodel = equinox.bundles.get("com.humanfactor.emf.emodel");
			emodel.start();

			URL entry = models.getEntry("models/");
			assertEquals("bundleentry", entry.getProtocol());
			assertFound(scan(emodel, entry.toString()));
		}
	}

	@Test
	void aFolderInABundleIsScannedThroughItsResourceUrl() throws Exception {
		try (Equinox equinox = new Equinox(temp.resolve("storage"), Equinox.ECLIPSE)) {
			Bundle models = equinox.install(modelsBundle());
			models.start();
			Bundle emodel = equinox.bundles.get("com.humanfactor.emf.emodel");
			emodel.start();

			URL resource = models.getResource("models/");
			assertEquals("bundleresource", resource.getProtocol());
			assertFound(scan(emodel, resource.toString()));
		}
	}

	@Test
	void aUrlIntoABundleThatIsNotInstalledGivesNoFiles() throws Exception {
		try (Equinox equinox = new Equinox(temp.resolve("storage"), Equinox.ECLIPSE)) {
			Bundle emodel = equinox.bundles.get("com.humanfactor.emf.emodel");
			emodel.start();
			assertEquals(Collections.emptyList(), scan(emodel, "bundleentry://9999.fwk1/models/"));
		}
	}

	/** Each version's model file, found once, as a URL into the bundle that reads. */
	private static void assertFound(List<String> found) throws IOException {
		assertEquals(VERSIONS.length, found.size(), found.toString());
		for (String version : VERSIONS) {
			assertTrue(found.stream().anyMatch(uri -> uri.endsWith("/models/http/www.example.com/Library/" + version
					+ "/library.ecore")), version + " in " + found);
		}
		for (String uri : found) {
			try (InputStream in = new URL(uri).openStream()) {
				assertTrue(new String(in.readAllBytes(), StandardCharsets.UTF_8).contains("Library"), uri);
			}
		}
	}

	/**
	 * Scans the folder {@code directory} names with emodel's {@code DynamicEPackageEvolutionBuilder}, through the
	 * emodel bundle's own classes, and returns what it found.
	 */
	private static List<String> scan(Bundle emodel, String directory) throws Exception {
		Class<?> uriClass = emodel.loadClass("org.eclipse.emf.common.util.URI");
		Object uri = uriClass.getMethod("createURI", String.class).invoke(null, directory);
		Class<?> builderClass = emodel
				.loadClass("com.humanfactor.emf.emodel.packageevolution.factory.directory.DynamicEPackageEvolutionBuilder");
		Object builder = builderClass.getConstructor(uriClass, String[].class).newInstance(uri,
				new String[] { "library.ecore" });
		List<String> found = new ArrayList<>();
		for (Object each : (List<?>) builderClass.getMethod("scanForEcoreFiles").invoke(builder)) {
			found.add(each.toString());
		}
		Collections.sort(found);
		return found;
	}

	/** A bundle jar holding a model folder: a lineage of library.ecore files, and a file that is not one. */
	private File modelsBundle() throws IOException {
		Manifest manifest = new Manifest();
		Attributes main = manifest.getMainAttributes();
		main.put(Attributes.Name.MANIFEST_VERSION, "1.0");
		main.putValue("Bundle-ManifestVersion", "2");
		main.putValue("Bundle-SymbolicName", "test.library.models");
		main.putValue("Bundle-Version", "1.0.0");
		File jar = temp.resolve("models.jar").toFile();
		try (JarOutputStream out = new JarOutputStream(new FileOutputStream(jar), manifest)) {
			directory(out, "models/");
			for (String version : VERSIONS) {
				String dir = "models/http/www.example.com/Library/" + version + "/";
				out.putNextEntry(new JarEntry(dir + "library.ecore"));
				out.write(("<ecore:EPackage name=\"Library\" nsURI=\"http://www.example.com/Library/" + version
						+ "\"/>").getBytes(StandardCharsets.UTF_8));
				out.closeEntry();
				out.putNextEntry(new JarEntry(dir + "notes.txt"));
				out.closeEntry();
			}
		}
		return jar;
	}

	private static void directory(JarOutputStream out, String name) throws IOException {
		out.putNextEntry(new JarEntry(name));
		out.closeEntry();
	}
}
