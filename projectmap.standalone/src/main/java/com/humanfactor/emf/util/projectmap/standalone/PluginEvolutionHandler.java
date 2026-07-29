package com.humanfactor.emf.util.projectmap.standalone;

import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;

/**
 * PluginEvolutionHandler provides the SAX callbacks to support reading the
 * com.humanfactor.emf.emodel.emodel_evolution extension point in a plugin.xml
 * file, recording each package's evolution snapshot location.
 */
class PluginEvolutionHandler extends PluginExtensionHandler {

	private static Logger logger = LoggerFactory.getLogger(PluginEvolutionHandler.class);

	public static final String packageTag = "resource";

	public static final String extensionPointAttribute = "com.humanfactor.emf.emodel.emodel_evolution";

	public static final String uriAttribute = "uri";

	public static final String locationAttribute = "location";

	public PluginEvolutionHandler(IProjectDescriptor.Internal projectDescriptor) {
		super(null, projectDescriptor);
	}

	public PluginEvolutionHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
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

	@Override
	protected void handleEntry(Attributes attributes) {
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
