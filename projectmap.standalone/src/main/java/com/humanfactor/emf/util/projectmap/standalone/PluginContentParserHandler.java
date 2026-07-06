package com.humanfactor.emf.util.projectmap.standalone;

import java.util.jar.JarFile;

import org.apache.log4j.Logger;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * PluginGenModelHandler provides the SAX callbacks to support reading the
 * org.eclipse.emf.ecore.generated_package extension point in a plugin.xml file
 * and activating the GenModelEcorePackageHandler to process the ecorePackage
 * locations and invoking {@link addGenModel()} for each encounter.
 */
class PluginContentParserHandler extends DefaultHandler {

	private static Logger logger = Logger.getLogger(PluginContentParserHandler.class);

	public static final String pluginTag = "plugin";
	public static final String extensionTag = "extension";
	public static final String pointTag = "point";

	public static final String contentParserExtensionPointAttribute = "org.eclipse.emf.ecore.content_parser";
	public static final String parserTag = "parser";
	public static final String classAttribute = "class";
	public static final String contentTypeIdentifierAttribute = "contentTypeIdentifier";

	protected final JarFile jarFile;

	protected final IProjectDescriptor.Internal projectDescriptor;

	private int pluginCount = 0;

	private int extensionCount = 0;

	private boolean inContentParserExtensionPoint = false;

	private int parserCount = 0;

	public PluginContentParserHandler(IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = null;
		this.projectDescriptor = projectDescriptor;
	}

	public PluginContentParserHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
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
				if (parserCount == 1) {
					if (parserTag.equals(qName)) {
						parserCount--;
					}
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
				inContentParserExtensionPoint = contentParserExtensionPointAttribute
						.equals(attributes.getValue(pointTag));
			} else if (extensionCount == 1) {
				if (inContentParserExtensionPoint) {
					if ((parserCount == 0) && parserTag.equals(qName)) {
						parserCount++;
						String className = attributes.getValue(classAttribute);
						URI nsURI = URI.createURI(attributes.getValue(contentTypeIdentifierAttribute));
						IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal) projectDescriptor
								.getPackageDescriptor(nsURI);
						if (packageDescriptor != null) {
							packageDescriptor.setResourceFactoryClassName(className);
						} else {
							logger.error("Unable to find package descriptor for nsURI " + nsURI + " in project at "
									+ projectDescriptor.getLocationURI());
						}

					}
				}
			}
		}
	}
}