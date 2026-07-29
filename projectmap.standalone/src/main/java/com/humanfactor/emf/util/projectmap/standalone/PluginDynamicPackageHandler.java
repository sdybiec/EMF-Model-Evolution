package com.humanfactor.emf.util.projectmap.standalone;

import java.util.jar.JarFile;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.xml.sax.Attributes;

/**
 * PluginDynamicPackageHandler provides the SAX callbacks to support reading the
 * org.eclipse.emf.ecore.dynamic_package extension point in a plugin.xml file,
 * recording each dynamic-only package's Ecore location.
 */
class PluginDynamicPackageHandler extends PluginExtensionHandler {

	private static Logger logger = LoggerFactory.getLogger(PluginDynamicPackageHandler.class);

	public static final String packageTag = "resource";

	public static final String extensionPointAttribute = "org.eclipse.emf.ecore.dynamic_package";

	public static final String uriAttribute = "uri";

	public static final String locationAttribute = "location";

	public PluginDynamicPackageHandler(IProjectDescriptor.Internal projectDescriptor) {
		super(null, projectDescriptor);
	}

	public PluginDynamicPackageHandler(JarFile jarFile, IProjectDescriptor.Internal projectDescriptor) {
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
