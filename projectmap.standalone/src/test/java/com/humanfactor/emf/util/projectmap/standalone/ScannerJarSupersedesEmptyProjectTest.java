package com.humanfactor.emf.util.projectmap.standalone;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The classpath scan registers a project by its {@code .project} {@code <name>} — but from a {@code .project}
 * folder it reads no {@code plugin.xml}, so that descriptor is an empty placeholder. For a native-PDE bundle
 * the {@code .project} {@code <name>} <b>is</b> the {@code Bundle-SymbolicName}, so if the source project
 * folder sits beside the built bundle jar on the classpath, the empty placeholder would otherwise shadow the
 * jar's real {@code dynamic_package} contributions. These tests pin the hardening: the jar's parsed
 * contributions supersede an empty same-name placeholder, in either scan order.
 */
class ScannerJarSupersedesEmptyProjectTest {

	private static final String BSN = "com.example.widget";
	private static final String NS_URI = "http://example.com/Widget/1.0.0";

	@TempDir
	Path root;

	@Test
	void jarSupersedesEmptyProject_projectFolderScannedFirst() throws Exception {
		Path projectFolder = writeSourceProjectFolder("widget-src");
		Path jar = writeBundleJar("com.example.widget.jar");
		// Project folder first → registers the empty placeholder; jar second → must supersede it.
		assertResolvesPackage(projectFolder + File.pathSeparator + jar);
	}

	@Test
	void jarSurvivesLaterEmptyProject_jarScannedFirst() throws Exception {
		Path projectFolder = writeSourceProjectFolder("widget-src");
		Path jar = writeBundleJar("com.example.widget.jar");
		// Jar first → real contributions; project folder second → must not clobber them.
		assertResolvesPackage(jar + File.pathSeparator + projectFolder);
	}

	/** Scans {@code classpath} with a fresh scanner and asserts the {@link #BSN} descriptor resolves {@link #NS_URI}. */
	private void assertResolvesPackage(String classpath) {
		String saved = System.getProperty("java.class.path");
		try {
			System.setProperty("java.class.path", classpath);
			Map<String, ? extends IProjectDescriptor> descriptors = new StandaloneProjectScanner().getProjectDescriptors();
			IProjectDescriptor descriptor = descriptors.get(BSN);
			assertNotNull(descriptor, "a descriptor was registered for " + BSN);
			Collection<IPackageDescriptor> packages = descriptor.getPackageDescriptors();
			assertNotNull(packages, "the jar's packages superseded the empty .project placeholder (were null)");
			assertTrue(packages.stream().anyMatch(p -> NS_URI.equals(p.getNsURI().toString())),
					"the jar's dynamic_package for " + NS_URI + " is resolved; got " + packages);
		} finally {
			System.setProperty("java.class.path", saved);
		}
	}

	/** A bare source project folder: just a {@code .project} whose {@code <name>} is the bundle's BSN. */
	private Path writeSourceProjectFolder(String dirName) throws Exception {
		Path folder = root.resolve(dirName);
		Files.createDirectories(folder);
		Files.write(folder.resolve(".project"), ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<projectDescription><name>" + BSN + "</name></projectDescription>\n").getBytes(StandardCharsets.UTF_8));
		return folder;
	}

	/** A bundle jar with a {@code Bundle-SymbolicName}, a {@code dynamic_package} plugin.xml, and its ecore. */
	private Path writeBundleJar(String jarName) throws Exception {
		Path jar = root.resolve(jarName);
		Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		manifest.getMainAttributes().putValue("Bundle-SymbolicName", BSN);
		try (OutputStream fos = Files.newOutputStream(jar); JarOutputStream jos = new JarOutputStream(fos, manifest)) {
			put(jos, "plugin.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<?eclipse version=\"3.0\"?>\n<plugin>\n"
					+ "   <extension id=\"Widget-1.0.0\" point=\"org.eclipse.emf.ecore.dynamic_package\">\n"
					+ "      <resource location=\"model/widget.ecore\" uri=\"" + NS_URI + "\"/>\n"
					+ "   </extension>\n</plugin>\n");
			put(jos, "model/widget.ecore", "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
					+ "<ecore:EPackage xmi:version=\"2.0\" xmlns:xmi=\"http://www.omg.org/XMI\" "
					+ "xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" "
					+ "xmlns:ecore=\"http://www.eclipse.org/emf/2002/Ecore\" name=\"widget\" nsURI=\"" + NS_URI
					+ "\" nsPrefix=\"widget\">\n  <eClassifiers xsi:type=\"ecore:EClass\" name=\"Widget\"/>\n"
					+ "</ecore:EPackage>\n");
		}
		return jar;
	}

	private static void put(JarOutputStream jos, String name, String content) throws Exception {
		jos.putNextEntry(new ZipEntry(name));
		jos.write(content.getBytes(StandardCharsets.UTF_8));
		jos.closeEntry();
	}
}
