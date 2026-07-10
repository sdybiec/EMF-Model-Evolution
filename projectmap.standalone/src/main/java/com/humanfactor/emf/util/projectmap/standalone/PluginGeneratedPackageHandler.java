package com.humanfactor.emf.util.projectmap.standalone;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;

import javax.xml.parsers.SAXParser;

import org.apache.log4j.Logger;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * PluginGenModelHandler provides the SAX callbacks to support reading the
 * org.eclipse.emf.ecore.generated_package extension point in a plugin.xml file
 * and activating the GenModelEcorePackageHandler to process the ecorePackage
 * locations and invoking {@link addGenModel()} for each encounter.
 */
class PluginGeneratedPackageHandler extends DefaultHandler {

	private static Logger logger = Logger.getLogger(PluginGeneratedPackageHandler.class);

	public static final String pluginTag = "plugin";

	public static final String extensionTag = "extension";

	public static final String pointTag = "point";

	public static final String packageTag = "package";

	public static final String extensionPointAttribute = "org.eclipse.emf.ecore.generated_package";

	public static final String uriAttribute = "uri";

	public static final String classAttribute = "class";

	public static final String genModelAttribute = "genModel";

	protected final JarFile jarFile;

	protected final IProjectDescriptor.Internal projectDescriptor;

	private int pluginCount = 0;

	private int extensionCount = 0;

	private boolean inPoint = false;

	private int packageCount = 0;

	private Map<String, GenModelEcorePackageHandler> genModelEcorePackageHandlers = new HashMap<String, GenModelEcorePackageHandler>();

	public PluginGeneratedPackageHandler(IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = null;
		this.projectDescriptor = projectDescriptor;
	}

	public PluginGeneratedPackageHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = jarFile;
		this.projectDescriptor = projectDescriptor;
	}

	@Override
	public void endElement(String uri, String localName, String qName) throws SAXException {
		if (pluginCount == 1) {
			if (pluginTag.equals(qName)) {
				pluginCount--;
			}
			if (extensionCount == 1) {
				if (extensionTag.equals(qName)) {
					extensionCount--;
				}
				if (packageCount == 1) {
					if (packageTag.equals(qName)) {
						packageCount--;
					}
				}
			}
		}
	}

	public void scanContents(SAXParser saxParser) throws SAXParseException {
		for (String genModel : genModelEcorePackageHandlers.keySet()) {
			GenModelEcorePackageHandler genModelEcorePackageHandler = genModelEcorePackageHandlers.get(genModel);
			URI locationURI = projectDescriptor.getLocationURI();
			URI genModelURI = URI.createURI(genModel).resolve(locationURI);
			InputStream inputStream = null;
			try {
				if (jarFile != null) {
					ZipEntry entry = jarFile.getEntry(genModel);
					if (entry != null) {
						inputStream = jarFile.getInputStream(entry);
					}
				} else {
					// toFileString() decodes URI escapes (e.g. %20 -> space) and renders the correct
					// platform path, including Windows drive letters. Hand-stripping "file:" via
					// substring left %20 literal, so any path with a space (e.g. a "Scott Dybiec"
					// home directory) produced a bogus path and a FileNotFoundException here.
					inputStream = new FileInputStream(genModelURI.toFileString());
				}
				if (inputStream != null) {
					saxParser.parse(inputStream, genModelEcorePackageHandler);
				}
			} catch (Exception e) {
				throw new SAXParseException("Failed to parse " + locationURI, null, e);
			} finally {
				try {
					if (inputStream != null) {
						inputStream.close();
					}
				} catch (IOException e) {
				}
			}
		}
	}

	@Override
	public void startElement(String uri, String localName, String qName, Attributes attributes) {
		if (pluginCount == 0) {
			if (pluginTag.equals(qName)) {
				pluginCount++;
			}
		} else if (pluginCount == 1) {
			if ((extensionCount == 0) && extensionTag.equals(qName)) {
				extensionCount++;
				inPoint = extensionPointAttribute.equals(attributes.getValue(pointTag));
			} else if ((extensionCount == 1) && inPoint) {
				if ((packageCount == 0) && packageTag.equals(qName)) {
					packageCount++;
					String className = attributes.getValue(classAttribute);
					URI nsURI = URI.createURI(attributes.getValue(uriAttribute));
					String genModel = attributes.getValue(genModelAttribute);
					if (genModel != null) {
						URI locationURI = projectDescriptor.getLocationURI();
						URI absoluteGenModelURI = URI.createURI(genModel).resolve(locationURI);
						URI projectGenModelURI = absoluteGenModelURI.deresolve(locationURI, true, true, true);
						IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal) projectDescriptor
								.getPackageDescriptor(nsURI);
						if (packageDescriptor == null) {
							packageDescriptor = projectDescriptor.createPackageDescriptor(nsURI, projectGenModelURI);
							logger.debug("Found generated package with nsURI '" + nsURI + "' in project at '"
									+ projectGenModelURI + "'");
						}
						packageDescriptor.setGeneratedPackageClassName(className);
						GenModelEcorePackageHandler genModelEcorePackageHandler = packageDescriptor
								.createGenModelEcorePackageHandler();
						genModelEcorePackageHandlers.put(genModel, genModelEcorePackageHandler);

						// If both a dynamic and generated model are declared, then the generated model
						// take priority
						if (packageDescriptor.useDynamicModel()) {
							packageDescriptor.setUseModel(false, null);
						}
					}
				}
			}
		}
	}
}