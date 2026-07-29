package com.humanfactor.emf.util.projectmap.standalone;

import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;

/**
 * PluginContentParserHandler provides the SAX callbacks to support reading the
 * org.eclipse.emf.ecore.content_parser extension point in a plugin.xml file,
 * binding each declared resource-factory class to its package descriptor.
 */
class PluginContentParserHandler extends PluginExtensionHandler {

	private static Logger logger = LoggerFactory.getLogger(PluginContentParserHandler.class);

	public static final String contentParserExtensionPointAttribute = "org.eclipse.emf.ecore.content_parser";
	public static final String parserTag = "parser";
	public static final String classAttribute = "class";
	public static final String contentTypeIdentifierAttribute = "contentTypeIdentifier";

	public PluginContentParserHandler(IProjectDescriptor.Internal projectDescriptor) {
		super(null, projectDescriptor);
	}

	public PluginContentParserHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
		super(jarFile, projectDescriptor);
	}

	@Override
	protected String extensionPointId() {
		return contentParserExtensionPointAttribute;
	}

	@Override
	protected String entryTag() {
		return parserTag;
	}

	@Override
	protected void handleEntry(Attributes attributes) {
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
