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
class PluginEvolutionHandler extends DefaultHandler {

	private static Logger logger = Logger.getLogger(PluginEvolutionHandler.class);

	public static final String pluginTag = "plugin";

	public static final String extensionTag = "extension";

	public static final String pointTag = "point";

	public static final String packageTag = "resource";

	public static final String extensionPointAttribute = "com.humanfactor.emf.emodel.emodel_evolution";

	public static final String uriAttribute = "uri";

	public static final String locationAttribute = "location";

	protected final JarFile jarFile;

	protected final IProjectDescriptor.Internal projectDescriptor;

	private int pluginCount = 0;

	private int extensionCount = 0;

	private boolean inPoint = false;

	private int packageCount = 0;

	public PluginEvolutionHandler(IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = null;
		this.projectDescriptor = projectDescriptor;
	}

	public PluginEvolutionHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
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
					URI nsURI = URI.createURI(attributes.getValue(uriAttribute));
					String evolutionLocation = attributes.getValue(locationAttribute);
					if (evolutionLocation != null) {
						URI locationURI = projectDescriptor.getLocationURI();
						URI absoluteEvolutionLocationURI = URI.createURI(evolutionLocation).resolve(locationURI);
						URI projectEvolutionLocationURI = absoluteEvolutionLocationURI.deresolve(locationURI, true,
								true, true);
						IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal) projectDescriptor
								.getPackageDescriptor(nsURI);
						if (packageDescriptor == null) {
							packageDescriptor = projectDescriptor.createPackageDescriptor(nsURI,
									projectEvolutionLocationURI);
							logger.debug("Created new package descriptor for nsURI '" + nsURI + "'");
							// packageDescriptor.setEvolutionPath(evolutionLocation);
						}
						packageDescriptor.setEvolutionPath(evolutionLocation);
						logger.debug("Found evolution for nsURI '" + nsURI + "' in project at '"
								+ projectEvolutionLocationURI + "'");
					}
				}
			}
		}
	}
}