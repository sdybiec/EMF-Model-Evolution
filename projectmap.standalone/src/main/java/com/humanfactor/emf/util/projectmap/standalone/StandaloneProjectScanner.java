package com.humanfactor.emf.util.projectmap.standalone;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.common.util.WrappedException;
import org.w3c.dom.Document;


/**
 * 
 * Scans the classpath for bundles and projects that contain EMF metadata.
 * Captures the EMF model locations and descriptions from the metadata in
 * project and package descriptors that, in turn, can be used to access EMF
 * models both in the Eclipse environment and in a standalone Java environment.
 * 
 * Projects are identified by the .project file in the project's root folder.
 * 
 * By keeping track of the location URIs with each project (file:// URIs) and
 * bundle jar (archive:// URIs), any dynamic or generated EMF model is
 * accessible whether it is running in or outside of the Eclipse environment.
 * 
 * @author Owner
 *
 */
public class StandaloneProjectScanner implements IProjectScanner {

	private static final Logger LOG = LoggerFactory.getLogger(StandaloneProjectScanner.class);

	/**
	 * The map of bundle/project name to project descriptor.
	 */
	private Map<String, IProjectDescriptor.Internal> projectDescriptorMap = null;

	/**
	 * Exceptions encountered during processing as a map from File to Exception.
	 */
	private Map<File, Exception> exceptionMap = null;

	/**
	 * Return the mapping of project name or bundle name, as defined in a manifest
	 * file to the location of that project as determined by scanning the classpath.
	 * <p>
	 * e.g. entries such as <br>
	 * org.antlr.runtime => archive:file:/C:/Tools/Eclipse/3.7.1/plugins/org.antlr
	 * .runtime_3.2.0.v201101311130.jar!/ <br>
	 * org.eclipse.ocl.examples.common =>
	 * file:/C:/GIT/org.eclipse.ocl/examples/org.eclipse.ocl.examples.common/
	 * <p>
	 * Any problems arising while creating the project map are gathered into the
	 * exception map accessible using {@link #getExceptionMap()}. An overall problem
	 * may be attributed to the null file.
	 */
	public synchronized Map<String, ? extends IProjectDescriptor> getProjectDescriptors() {
		if (projectDescriptorMap == null) {
			projectDescriptorMap = new HashMap<String, IProjectDescriptor.Internal>();
			SAXParserFactory factory = com.humanfactor.emf.upgrade.SecureXml.newSAXParserFactory(false);
			try {
				scanClassPath(projectDescriptorMap, factory.newSAXParser());
			} catch (Exception e) {
				logException(null, e);
				return null;
			}
		}
		return projectDescriptorMap;
	}

	public IProjectDescriptor.Internal updateProjectDescriptor(URI platformURI) {
		String projectName = platformURI.segment(1);
		getProjectDescriptors();
		IProjectDescriptor.Internal projectDescriptor = projectDescriptorMap.get(projectName);
		if (projectDescriptor == null) {
			URI locationURI = platformURI.trimSegments(platformURI.segmentCount() - 2).appendSegment("");
			projectDescriptor = createProjectDescriptor(projectName, locationURI);
			projectDescriptorMap.put(projectName, projectDescriptor);
		}
		return projectDescriptor;
	}

	protected void scanClassPath(Map<String, IProjectDescriptor.Internal> projectDescriptors, SAXParser saxParser) {

		String property = System.getProperty("java.class.path");
		String separator = System.getProperty("path.separator");
		if (property != null) {
			String[] entries = property.split(separator);
			for (String entry : entries) {
				File fileEntry = new File(entry);
				try {
					File f = fileEntry.getCanonicalFile();
					if (f.getPath().endsWith(".jar")) {
						registerBundle(f, saxParser);
					} else if (registerExplodedBundle(f, saxParser) != null) {
						// a build's output folder holding a bundle's plugin.xml (e.g. Maven's target/classes)
					} else if (!scanFolder(f, saxParser, new HashSet<String>(), 0)) {
						// eclipse bin folder?

						File parentFile = f.getParentFile();
						File dotProject = new File(parentFile, ".project");
						if (dotProject.exists()) {
							IProjectDescriptor.Internal projectDescriptor = registerProject(dotProject);
							if (projectDescriptor != null) {
								File plugIn = new File(parentFile, "plugin.xml");
								if (plugIn.exists()) {
									// A normal discovery, not a failure: this classpath entry is a PDE project's
									// output folder (e.g. 'bin'), and its parent holds the .project and plugin.xml
									// whose contributions we register below. Log at INFO like the other scan notes.
									LOG.info("Found project plugin.xml beside the output folder '" + f.getCanonicalPath()
													+ "'; registering its contributions.");
									PluginGeneratedPackageHandler pluginGenModelHandler = new PluginGeneratedPackageHandler(
											projectDescriptor);
									saxParser.parse(plugIn, pluginGenModelHandler);
									pluginGenModelHandler.scanContents(saxParser);

									PluginContentParserHandler pluginContentParserHandler = new PluginContentParserHandler(
											projectDescriptor);
									saxParser.parse(plugIn, pluginContentParserHandler);

									PluginDynamicPackageHandler pluginDynamicPackageHandler = new PluginDynamicPackageHandler(
											projectDescriptor);
									saxParser.parse(plugIn, pluginDynamicPackageHandler);

									PluginMigratorHandler pluginMigratorHandler = new PluginMigratorHandler(
											projectDescriptor, projectDescriptors);
									saxParser.parse(plugIn, pluginMigratorHandler);

									PluginEvolutionHandler pluginEvolutionHandler = new PluginEvolutionHandler(
											projectDescriptor);
									saxParser.parse(plugIn, pluginEvolutionHandler);
								}
							}
						}
					}
				} catch (Exception e) {
					logException(fileEntry, e);
				}
			}
		}
	}

	protected boolean scanFolder(File folder, SAXParser saxParser, Set<String> alreadyVisited, int depth) {
		try {
			if (!alreadyVisited.add(folder.getCanonicalPath()))
				return true;
		} catch (Exception e) {
			logException(folder, e);
			return true;
		}
		File[] files = folder.listFiles();
		boolean containsProject = false;
		File dotProject = null;
		if (files != null) {
			for (File file : files) {
				if (file.exists() && file.isDirectory() && (depth < 2) && !file.getName().startsWith(".")) {
					containsProject |= scanFolder(file, saxParser, alreadyVisited, depth + 1);
				} else if (".project".equals(file.getName())) {
					dotProject = file;
				} else if (file.getName().endsWith(".jar")) {
					registerBundle(file, saxParser);
				}
			}
		}
		if (!containsProject && dotProject != null)
			registerProject(dotProject);
		return containsProject || dotProject != null;
	}

	protected IProjectDescriptor registerBundle(File bundleJarfile, SAXParser saxParser) {
		JarFile jarFile = null;
		try {
			jarFile = new JarFile(bundleJarfile);
			Manifest manifest = jarFile.getManifest();
			String projectName = manifest == null ? null
					: manifest.getMainAttributes().getValue("Bundle-SymbolicName");
			if (projectName == null && jarFile.getEntry("plugin.xml") != null) {
				// A plain Maven jar that carries a plugin.xml (an adopted ordinary project): no bundle name, so it is
				// named by the artifactId Maven records in it, the name its evolution builder scans for.
				projectName = mavenArtifactId(jarFile);
			}
			if (projectName != null) {
				final int indexOf = projectName.indexOf(';');
				if (indexOf > 0) {
					projectName = projectName.substring(0, indexOf);
				}
				// logger.debug("Found bundle '" + project + "'");
				// A bundle already contributing packages wins (e.g. an imported project whose plugin.xml was
				// parsed). But an EMPTY placeholder does not: a source project folder is registered by its
				// .project <name> WITHOUT its plugin.xml (see registerProject), and for a native-PDE bundle that
				// <name> IS the Bundle-SymbolicName — so without this guard that empty descriptor would shadow
				// the built jar's real contributions. Let the jar's parsed plugin.xml supersede the placeholder.
				IProjectDescriptor.Internal projectDescriptor = projectDescriptorMap.get(projectName);
				if (projectDescriptor != null && hasContributions(projectDescriptor))
					return projectDescriptor;
				String path = "archive:" + bundleJarfile.toURI() + "!/";
				URI locationURI = URI.createURI(path);
				projectDescriptor = registerProjectDescriptor(projectName, locationURI);
				ZipEntry entry = jarFile.getEntry("plugin.xml");
				if (entry != null) {
					InputStream inputStream = jarFile.getInputStream(entry);
					try {
						PluginGeneratedPackageHandler pluginGenModelHandler = new PluginGeneratedPackageHandler(jarFile,
								projectDescriptor);
						saxParser.parse(inputStream, pluginGenModelHandler);
						pluginGenModelHandler.scanContents(saxParser);
					} finally {
						inputStream.close();
					}

					inputStream = jarFile.getInputStream(entry);
					try {
						PluginDynamicPackageHandler pluginDynamicPackageHandler = new PluginDynamicPackageHandler(
								projectDescriptor);
						saxParser.parse(inputStream, pluginDynamicPackageHandler);
					} finally {
						inputStream.close();
					}

					inputStream = jarFile.getInputStream(entry);
					try {
						PluginContentParserHandler pluginContentParserHandler = new PluginContentParserHandler(jarFile,
								projectDescriptor);
						saxParser.parse(inputStream, pluginContentParserHandler);
					} finally {
						inputStream.close();
					}

					inputStream = jarFile.getInputStream(entry);
					try {
						PluginMigratorHandler pluginMigratorHandler = new PluginMigratorHandler(jarFile,
								projectDescriptor);
						saxParser.parse(inputStream, pluginMigratorHandler);
					} finally {
						inputStream.close();
					}

					inputStream = jarFile.getInputStream(entry);
					try {
						PluginEvolutionHandler pluginEvolutionHandler = new PluginEvolutionHandler(jarFile,
								projectDescriptor);
						saxParser.parse(inputStream, pluginEvolutionHandler);
					} finally {
						inputStream.close();
					}
				}
				return projectDescriptor;
			}
		} catch (ZipException e) {
			logException(bundleJarfile,
					new WrappedException("Could not open Jar file " + bundleJarfile.getAbsolutePath() + ".", e));
		} catch (Exception e) {
			logException(bundleJarfile, e);
		} finally {
			try {
				if (jarFile != null) {
					jarFile.close();
				}
			} catch (IOException e) {
			}
		}
		return null;
	}

	/**
	 * Registers a classpath folder that is an exploded bundle: one with a {@code plugin.xml} at its root, as a
	 * Maven bundle module's {@code target/classes} has once its resources are copied. It is named by the
	 * {@code Bundle-SymbolicName} of its {@code META-INF/MANIFEST.MF}, or, when that has none (an IDE build's
	 * manifest), by the {@code .project} of the project that builds it, found one or two folders up
	 * ({@code bin}, {@code target/classes}); failing both, by its Maven artifactId (the {@code pom.properties} m2e
	 * writes into the folder, else the {@code pom.xml} of the project two folders up), which is how a plain Maven
	 * project built outside an IDE is found. Its {@code plugin.xml} locations resolve against the folder itself,
	 * where the build put the model files beside it. Returns {@code null}, registering nothing, for a folder
	 * without a {@code plugin.xml} or a name.
	 *
	 * @since 2.1.0
	 */
	protected IProjectDescriptor.Internal registerExplodedBundle(File folder, SAXParser saxParser) {
		File plugIn = new File(folder, "plugin.xml");
		if (!folder.isDirectory() || !plugIn.isFile()) {
			return null;
		}
		String name = bundleSymbolicName(new File(folder, "META-INF/MANIFEST.MF"));
		File parent = folder.getParentFile();
		File[] projectFolders = { parent, parent == null ? null : parent.getParentFile() };
		for (File up : projectFolders) {
			if (name == null && up != null && new File(up, ".project").isFile()) {
				name = projectName(new File(up, ".project"));
			}
		}
		if (name == null) {
			// A Maven build's output folder, outside an IDE: the artifactId m2e records in it, or else the pom of
			// the project that builds it (target/classes -> the project root).
			name = mavenArtifactId(folder);
		}
		if (name == null && projectFolders[1] != null) {
			name = pomArtifactId(new File(projectFolders[1], "pom.xml"));
		}
		if (name == null) {
			return null;
		}
		try {
			IProjectDescriptor.Internal projectDescriptor = registerProjectDescriptor(name,
					URI.createFileURI(folder.getCanonicalPath() + File.separator));
			LOG.info("Found plugin.xml in the classpath folder '" + folder.getCanonicalPath() + "'; registering it as '"
					+ name + "'.");
			PluginGeneratedPackageHandler pluginGenModelHandler = new PluginGeneratedPackageHandler(projectDescriptor);
			saxParser.parse(plugIn, pluginGenModelHandler);
			pluginGenModelHandler.scanContents(saxParser);
			saxParser.parse(plugIn, new PluginContentParserHandler(projectDescriptor));
			saxParser.parse(plugIn, new PluginDynamicPackageHandler(projectDescriptor));
			saxParser.parse(plugIn, new PluginMigratorHandler(projectDescriptor, projectDescriptorMap));
			saxParser.parse(plugIn, new PluginEvolutionHandler(projectDescriptor));
			return projectDescriptor;
		} catch (Exception e) {
			logException(folder, e);
			return null;
		}
	}

	/**
	 * The artifactId of the one {@code META-INF/maven/<groupId>/<artifactId>/pom.properties} in a jar; {@code null}
	 * if there is none, or more than one (a shaded jar), which would make the name ambiguous.
	 */
	private static String mavenArtifactId(JarFile jar) {
		String found = null;
		for (java.util.Enumeration<java.util.jar.JarEntry> e = jar.entries(); e.hasMoreElements();) {
			String entry = e.nextElement().getName();
			if (entry.startsWith("META-INF/maven/") && entry.endsWith("/pom.properties")) {
				if (found != null) {
					return null;
				}
				found = entry;
			}
		}
		if (found == null) {
			return null;
		}
		try (InputStream in = jar.getInputStream(jar.getEntry(found))) {
			return artifactIdOf(in);
		} catch (IOException e) {
			return null;
		}
	}

	/** As {@link #mavenArtifactId(JarFile)}, for an output folder that has {@code META-INF/maven/…} (m2e writes it). */
	private static String mavenArtifactId(File folder) {
		File maven = new File(folder, "META-INF/maven");
		File[] groups = maven.listFiles(File::isDirectory);
		if (groups == null || groups.length != 1) {
			return null;
		}
		File[] artifacts = groups[0].listFiles(File::isDirectory);
		if (artifacts == null || artifacts.length != 1) {
			return null;
		}
		File props = new File(artifacts[0], "pom.properties");
		if (!props.isFile()) {
			return artifacts[0].getName();
		}
		try (InputStream in = new FileInputStream(props)) {
			return artifactIdOf(in);
		} catch (IOException e) {
			return null;
		}
	}

	private static String artifactIdOf(InputStream pomProperties) throws IOException {
		java.util.Properties p = new java.util.Properties();
		p.load(pomProperties);
		String id = p.getProperty("artifactId");
		return id == null || id.trim().isEmpty() ? null : id.trim();
	}

	/** The project's own {@code <artifactId>} in a {@code pom.xml} (not its parent's); {@code null} if none. */
	private static String pomArtifactId(File pom) {
		if (!pom.isFile()) {
			return null;
		}
		try (FileInputStream in = new FileInputStream(pom)) {
			Document document = com.humanfactor.emf.upgrade.SecureXml.newDocumentBuilderFactory().newDocumentBuilder()
					.parse(in);
			for (org.w3c.dom.Node n = document.getDocumentElement().getFirstChild(); n != null; n = n.getNextSibling()) {
				if (n.getNodeType() == org.w3c.dom.Node.ELEMENT_NODE && "artifactId".equals(n.getLocalName() != null
						? n.getLocalName() : n.getNodeName())) {
					String id = n.getTextContent().trim();
					return id.isEmpty() ? null : id;
				}
			}
			return null;
		} catch (Exception e) {
			return null;
		}
	}

	/** The {@code Bundle-SymbolicName} of a manifest file, without its attributes; {@code null} if none. */
	private static String bundleSymbolicName(File manifestFile) {
		if (!manifestFile.isFile()) {
			return null;
		}
		try (FileInputStream in = new FileInputStream(manifestFile)) {
			String bsn = new Manifest(in).getMainAttributes().getValue("Bundle-SymbolicName");
			if (bsn == null || bsn.trim().isEmpty()) {
				return null;
			}
			int semicolon = bsn.indexOf(';');
			return (semicolon > 0 ? bsn.substring(0, semicolon) : bsn).trim();
		} catch (IOException e) {
			return null;
		}
	}

	/** The {@code <name>} of a {@code .project} file; {@code null} if it cannot be read. */
	private static String projectName(File dotProjectFile) {
		try (FileInputStream in = new FileInputStream(dotProjectFile)) {
			Document document = com.humanfactor.emf.upgrade.SecureXml.newDocumentBuilderFactory().newDocumentBuilder()
					.parse(in);
			return document.getDocumentElement().getElementsByTagName("name").item(0).getTextContent().trim();
		} catch (Exception e) {
			return null;
		}
	}

	protected IProjectDescriptor.Internal registerProject(File dotProjectFile) {
		FileInputStream inputStream = null;
		try {
			inputStream = new FileInputStream(dotProjectFile);
			Document document = com.humanfactor.emf.upgrade.SecureXml.newDocumentBuilderFactory()
					.newDocumentBuilder().parse(inputStream);
			String projectName = document.getDocumentElement().getElementsByTagName("name").item(0).getTextContent();
			URI locationURI = URI.createFileURI(dotProjectFile.getParentFile().getCanonicalPath() + File.separator);
			IProjectDescriptor.Internal projectDescriptor = registerProjectDescriptor(projectName, locationURI);
			return projectDescriptor;
		} catch (Exception e) {
			logException(dotProjectFile, new WrappedException("Couldn't read " + dotProjectFile, e));
			return null;
		} finally {
			if (inputStream != null) {
				try {
					inputStream.close();
				} catch (IOException e) {
				}
			}
		}
	}

	private IProjectDescriptor.Internal registerProjectDescriptor(String projectName, URI locationURI) {
		// Never replace a descriptor that already contributes packages with a fresh empty one — so a source
		// .project folder scanned AFTER a bundle jar of the same name (its <name> == the BSN, in native PDE)
		// cannot clobber the jar's parsed contributions. Symmetric with registerBundle's placeholder guard.
		IProjectDescriptor.Internal existing = projectDescriptorMap.get(projectName);
		if (existing != null && hasContributions(existing)) {
			return existing;
		}
		IProjectDescriptor.Internal projectDescriptor = createProjectDescriptor(projectName, locationURI);
		projectDescriptorMap.put(projectName, projectDescriptor);
		// System.out.println("Registering project '" + project + "' at location '" +
		// locationURI + "'");
		return projectDescriptor;
	}

	/**
	 * Whether a descriptor already carries package contributions (dynamic/generated packages — the store that
	 * also holds each package's migrator/evolution). A descriptor with none is an empty placeholder: registered
	 * by name from a {@code .project} whose {@code plugin.xml} was not parsed, it resolves nothing, so a real
	 * bundle of the same name should supersede it rather than be blocked by it.
	 */
	private static boolean hasContributions(IProjectDescriptor descriptor) {
		java.util.Collection<IPackageDescriptor> packages = descriptor.getPackageDescriptors();
		return packages != null && !packages.isEmpty();
	}

	protected IProjectDescriptor.Internal createProjectDescriptor(String projectName, URI locationURI) {
		return new StandaloneProjectDescriptor(projectName, locationURI);
	}

	protected void logException(File file, Exception e) {
		if (exceptionMap == null) {
			exceptionMap = new HashMap<File, Exception>();
		}
		exceptionMap.put(file, e);
	}

	/**
	 * Return the mapping of problem files to exceptions, or null if not yet
	 * computed or if no exceptions thrown.
	 */
	public Map<File, Exception> getExceptionMap() {
		return exceptionMap;
	}
}
