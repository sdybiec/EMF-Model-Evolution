package com.humanfactor.emf.util.projectmap.standalone;

import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
class PluginDynamicPackageHandler extends DefaultHandler {

	private static Logger logger = LoggerFactory.getLogger(PluginDynamicPackageHandler.class);

	public static final String pluginTag = "plugin";

	public static final String extensionTag = "extension";

	public static final String pointTag = "point";

	public static final String packageTag = "resource";

	public static final String extensionPointAttribute = "org.eclipse.emf.ecore.dynamic_package";

	public static final String uriAttribute = "uri";

	public static final String locationAttribute = "location";

	protected final JarFile jarFile;

	protected final IProjectDescriptor.Internal projectDescriptor;

	private int pluginCount = 0;

	private int extensionCount = 0;

	private boolean inPoint = false;

	private int packageCount = 0;

	public PluginDynamicPackageHandler(IProjectDescriptor.Internal projectDescriptor) {
		this.jarFile = null;
		this.projectDescriptor = projectDescriptor;
	}

	public PluginDynamicPackageHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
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
					String dynamicModelLocation = attributes.getValue(locationAttribute);
					if (dynamicModelLocation != null) {
						URI locationURI = projectDescriptor.getLocationURI();
						URI absoluteDynamicModelLocationURI = URI.createURI(dynamicModelLocation).resolve(locationURI);
						URI projectDynamicModelLocationURI = absoluteDynamicModelLocationURI.deresolve(locationURI,
								true, true, true);
						IPackageDescriptor.Internal packageDescriptor = (IPackageDescriptor.Internal) projectDescriptor
								.getPackageDescriptor(nsURI);
						if (packageDescriptor == null) {
							// A dynamic-only package has no genmodel: create it with a null genModelURI (the
							// second arg is the genModel location). Passing the dynamic .ecore location here
							// left getGenModelURI() non-null, which suppressed the setUseModel(true) below —
							// so a pure-dynamic package (no generated backing) never resolved its EPackage.
							packageDescriptor = projectDescriptor.createPackageDescriptor(nsURI, null);
							logger.debug("Found dynamic package with nsURI '" + nsURI + "' in project at '"
									+ projectDynamicModelLocationURI + "'");
						}
						packageDescriptor.addDynamicPackage(dynamicModelLocation);
						
						// If both a dynamic and generated model are declared, then the generated model
						// take priority
						if (packageDescriptor.getGenModelURI() == null) {
							packageDescriptor.setUseModel(true, null);
						}
					}
				}
			}
		}
	}
}