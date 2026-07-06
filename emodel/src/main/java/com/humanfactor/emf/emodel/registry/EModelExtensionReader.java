package com.humanfactor.emf.emodel.registry;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IConfigurationElement;
import org.eclipse.core.runtime.IExtensionRegistry;
import org.eclipse.core.runtime.Platform;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.common.util.WrappedException;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.util.EModelResourceFactoryImpl;

/**
 * Populates the global {@link IMigrator.Registry} and
 * {@link EModelEvolution.Registry} from the Eclipse extension registry
 * (the {@code emodel_migrator} and {@code emodel_evolution} extension points).
 *
 * <p>
 * This is the Eclipse-runtime counterpart of the standalone project-map scan:
 * both read the same {@code plugin.xml} contributions and populate the same
 * global registries, so a migrator/evolution is declared once and available in
 * either environment. No-op outside Eclipse.
 * </p>
 */
public final class EModelExtensionReader {

	public static final String MIGRATOR_POINT = "com.humanfactor.emf.emodel.emodel_migrator";
	public static final String MIGRATOR_ELEMENT = "migrator";
	public static final String MIGRATOR_CLASS_ATTR = "migrator";
	public static final String SOURCE_URI_ATTR = "source-package-uri";
	public static final String TARGET_URI_ATTR = "target-package-uri";

	public static final String EVOLUTION_POINT = "com.humanfactor.emf.emodel.emodel_evolution";
	public static final String EVOLUTION_ELEMENT = "resource";
	public static final String EVOLUTION_URI_ATTR = "uri";
	public static final String EVOLUTION_LOCATION_ATTR = "location";

	private EModelExtensionReader() {
	}

	/**
	 * Reads both extension points into the global registries. Does nothing when
	 * not running under Eclipse/OSGi.
	 */
	public static void readAll() {
		if (!EModelPlugin.IS_ECLIPSE_RUNNING) {
			return;
		}
		readMigrators(IMigrator.Registry.INSTANCE);
		readEvolutions(EModelEvolution.Registry.INSTANCE);
	}

	public static void readMigrators(IMigrator.Registry registry) {
		IExtensionRegistry extensionRegistry = Platform.getExtensionRegistry();
		if (extensionRegistry == null) {
			return;
		}
		for (final IConfigurationElement element : extensionRegistry.getConfigurationElementsFor(MIGRATOR_POINT)) {
			if (!MIGRATOR_ELEMENT.equals(element.getName())) {
				continue;
			}
			final String sourceURI = element.getAttribute(SOURCE_URI_ATTR);
			final String targetURI = element.getAttribute(TARGET_URI_ATTR);
			if (sourceURI == null) {
				continue;
			}
			registry.put(sourceURI, new IMigrator.Descriptor() {
				@Override
				public IMigrator getMigrator() {
					try {
						// Eclipse instantiates the class from the contributing bundle's loader.
						return (IMigrator) element.createExecutableExtension(MIGRATOR_CLASS_ATTR);
					} catch (CoreException e) {
						throw new WrappedException(e);
					}
				}

				@Override
				public String getSourceEModelPackageURI() {
					return sourceURI;
				}

				@Override
				public String getTargetEModelPackageURI() {
					return targetURI;
				}
			});
		}
	}

	public static void readEvolutions(EModelEvolution.Registry registry) {
		IExtensionRegistry extensionRegistry = Platform.getExtensionRegistry();
		if (extensionRegistry == null) {
			return;
		}
		for (final IConfigurationElement element : extensionRegistry.getConfigurationElementsFor(EVOLUTION_POINT)) {
			if (!EVOLUTION_ELEMENT.equals(element.getName())) {
				continue;
			}
			final String nsURI = element.getAttribute(EVOLUTION_URI_ATTR);
			final String location = element.getAttribute(EVOLUTION_LOCATION_ATTR);
			if (nsURI == null || location == null) {
				continue;
			}
			final String contributor = element.getContributor().getName();
			registry.put(nsURI, new EModelEvolution.Descriptor() {
				@Override
				public EModelEvolution getEModelEvolution() {
					// platform:/plugin/<bundle>/<location> resolves in an Eclipse runtime.
					URI uri = URI.createPlatformPluginURI(contributor + "/" + location, true);
					return loadEvolution(uri);
				}
			});
		}
	}

	static EModelEvolution loadEvolution(URI uri) {
		ResourceSet resourceSet = new ResourceSetImpl();
		resourceSet.getPackageRegistry().put(EModelPackage.eNS_URI, EModelPackage.eINSTANCE);
		resourceSet.getResourceFactoryRegistry().getContentTypeToFactoryMap().put(EModelPackage.eNS_URI,
				new EModelResourceFactoryImpl());
		Resource resource = resourceSet.createResource(uri, EModelPackage.eNS_URI);
		try {
			resource.load(null);
			EcoreUtil.resolveAll(resourceSet);
			return resource.getContents().isEmpty() ? null : (EModelEvolution) resource.getContents().get(0);
		} catch (Exception e) {
			throw new WrappedException(e);
		}
	}
}
