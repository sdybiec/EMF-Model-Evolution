package com.humanfactor.emf.util.projectmap.standalone;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;

import javax.xml.parsers.SAXParser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;
import org.xml.sax.SAXParseException;

/**
 * PluginGeneratedPackageHandler provides the SAX callbacks to support reading the
 * org.eclipse.emf.ecore.generated_package extension point in a plugin.xml file
 * and activating the GenModelEcorePackageHandler to process the ecorePackage
 * locations and invoking {@link #scanContents(SAXParser)} for each encounter.
 */
class PluginGeneratedPackageHandler extends PluginExtensionHandler {

	private static Logger logger = LoggerFactory.getLogger(PluginGeneratedPackageHandler.class);

	public static final String packageTag = "package";

	public static final String extensionPointAttribute = "org.eclipse.emf.ecore.generated_package";

	public static final String uriAttribute = "uri";

	public static final String classAttribute = "class";

	public static final String genModelAttribute = "genModel";

	private Map<String, GenModelEcorePackageHandler> genModelEcorePackageHandlers = new HashMap<String, GenModelEcorePackageHandler>();

	public PluginGeneratedPackageHandler(IProjectDescriptor.Internal projectDescriptor) {
		super(null, projectDescriptor);
	}

	public PluginGeneratedPackageHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
		super(jarFile, projectDescriptor);
	}

	@Override
	protected String extensionPointId() {
		return extensionPointAttribute;
	}

	@Override
	protected String entryTag() {
		return packageTag;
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
	protected void handleEntry(Attributes attributes) {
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
