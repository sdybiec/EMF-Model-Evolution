package com.humanfactor.emf.util.projectmap.standalone;

import java.util.Map;
import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * PluginMigratorHandler provides the SAX callbacks to support reading the
 * com.humanfactor.emf.emodel.emodel_migrator extension point in a plugin.xml
 * file.
 */
class PluginMigratorHandler extends DefaultHandler {

	private static Logger logger = LoggerFactory.getLogger(PluginMigratorHandler.class);

	public static final String pluginTag = "plugin";
	public static final String extensionTag = "extension";
	public static final String pointTag = "point";

	public static final String migratorExtensionPointAttribute = "com.humanfactor.emf.emodel.emodel_migrator";
	public static final String parserTag = "migrator";
	public static final String classAttribute = "migrator";
	public static final String sourcePackageURIAttribute = "source-package-uri";
	public static final String targetPackageURIAttribute = "target-package-uri";

	protected final JarFile jarFile;

	protected final IProjectDescriptor.Internal projectDescriptor;
	protected Map<String, IProjectDescriptor.Internal> projectDescriptors;

	private int pluginCount = 0;

	private int extensionCount = 0;

	private boolean inMigratorExtensionPoint = false;

	private int parserCount = 0;

	public PluginMigratorHandler(IProjectDescriptor.Internal projectDescriptor,
			Map<String, IProjectDescriptor.Internal> projectDescriptors) {
		this.jarFile = null;
		this.projectDescriptor = projectDescriptor;
		this.projectDescriptors = projectDescriptors;
	}

	public PluginMigratorHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = jarFile;
		this.projectDescriptor = projectDescriptor;
	}

	public synchronized IPackageDescriptor findPackageDescriptor(URI nsURI) {
		// The cross-project map is only supplied for a workspace (Eclipse-layout) scan. In a jar scan it is
		// null, so fall back to the project being scanned — the migrator's source package ships in the same
		// bundle. (Without this fallback the lookup NPEs and the emodel_migrator declaration is silently
		// dropped, so a packaged model's migrators never reach IMigrator.Registry.)
		if (projectDescriptors != null) {
			for (IProjectDescriptor candidate : projectDescriptors.values()) {
				IPackageDescriptor packageDescriptor = candidate.getPackageDescriptor(nsURI);
				if (packageDescriptor != null) {
					return packageDescriptor;
				}
			}
		}
		return (projectDescriptor != null) ? projectDescriptor.getPackageDescriptor(nsURI) : null;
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

				inMigratorExtensionPoint = migratorExtensionPointAttribute.equals(attributes.getValue(pointTag));
			} else if (extensionCount == 1) {
				if (inMigratorExtensionPoint) {
					if ((parserCount == 0) && parserTag.equals(qName)) {
						parserCount++;
						String className = attributes.getValue(classAttribute);
						URI sourcePackageURI = URI.createURI(attributes.getValue(sourcePackageURIAttribute));
						URI targetPackageURI = URI.createURI(attributes.getValue(targetPackageURIAttribute));
						// IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal)
						// projectDescriptor
						// .getPackageDescriptor(sourcePackageURI);
						IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal) findPackageDescriptor(
								sourcePackageURI);
						if (packageDescriptor != null) {
							packageDescriptor.setMigratorClassName(className);
							packageDescriptor.setMigratorSourcePackageURI(sourcePackageURI.toString());
							packageDescriptor.setMigratorTargetPackageURI(targetPackageURI.toString());
						} else {
							logger.error("Unable to find package descriptor for nsURI " + sourcePackageURI
									+ " in project at " + projectDescriptor.getLocationURI());
						}

					}
				}
			}
		}
	}

}