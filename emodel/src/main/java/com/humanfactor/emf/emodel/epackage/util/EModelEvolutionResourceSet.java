package com.humanfactor.emf.emodel.epackage.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EPackage.Registry;
import org.eclipse.emf.ecore.impl.EPackageRegistryImpl;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.impl.ResourceFactoryRegistryImpl;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.util.EModelEvolutionUtil;
import com.humanfactor.emf.emodel.util.ExceptionUtil;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * A resource set that loads models at given versions of an {@link EModelEvolution} as they are, without upgrading
 * them: its package registry holds those versions' packages (delegating to the global registry for the rest), its
 * resource-factory registry maps each version's content type to its resource factory, and its URI converter has the
 * evolution's content handlers. The upgrade engine loads each source document, and saves each upgraded one,
 * through one of these.
 * <p>
 * Stable API since 1.1.0: construct it with the versions to register, by content type, or with the whole
 * evolution. Its registries are built on first use from the versions registered then.
 *
 * @since 1.1.0 stable (public before as provisional API)
 */
public class EModelEvolutionResourceSet extends ResourceSetImpl {

	private static Logger logger = LoggerFactory.getLogger(EModelEvolutionResourceSet.class);

	EModelEvolution eModelEvolution;
	List<EModel> registeredEModels;

	/** Chooses versions of an evolution. Not used by the resource set itself. */
	public interface EModelRegistryFilter {
		public boolean includeEModel(EModel eModel);
	}

	/**
	 * A resource set for every version of {@code modelEvolution}.
	 *
	 * @since 1.1.0
	 */
	public EModelEvolutionResourceSet(EModelEvolution modelEvolution) {
		this(modelEvolution, modelEvolution.getModels());
	}

	private EModelEvolutionResourceSet(EModelEvolution modelEvolution, List<EModel> registeredEModels) {
		super();
		this.eModelEvolution = modelEvolution;
		this.registeredEModels = registeredEModels;
	}

	/**
	 * A resource set for the versions of {@code modelEvolution} whose content types are {@code contentTypes}; a
	 * content type that is no version of it is skipped, and logged.
	 */
	public EModelEvolutionResourceSet(EModelEvolution modelEvolution, String[] contentTypes) {
		this.eModelEvolution = modelEvolution;
		List<EModel> registeredEModels = new ArrayList<EModel>();
		for (int i = 0; i < contentTypes.length; i++) {
			try {
				EModel eModel = modelEvolution.findEModel(contentTypes[i]);
				if (eModel != null) {
					registeredEModels.add(eModel);
				}
			} catch (ModelEvolutionException e) {
				logger.error(ExceptionUtil.getStackTrace(e), e);
			}
		}

		this.registeredEModels = registeredEModels;
	}

	@Override
	public Registry getPackageRegistry() {
		if (packageRegistry == null) {
			packageRegistry = new EPackageRegistryImpl(EPackage.Registry.INSTANCE);

			if (eModelEvolution != null) {
				// List<EModel> eModels = eModelEvolution.getModels();
				for (EModel model : registeredEModels) {
					List<VersionedEPackageDescriptor> ePackageDescriptors = model.getDependentEPackages();
					for (VersionedEPackageDescriptor versionedEPackageDescriptor : ePackageDescriptors) {
						packageRegistry.put(versionedEPackageDescriptor.getNsURI(), versionedEPackageDescriptor);
					}
				}
			}

		}
		return packageRegistry;
	}

	@Override
	public org.eclipse.emf.ecore.resource.Resource.Factory.Registry getResourceFactoryRegistry() {
		if (resourceFactoryRegistry == null) {
			resourceFactoryRegistry = new ResourceFactoryRegistryImpl() {
				@Override
				protected Resource.Factory delegatedGetFactory(URI uri, String contentTypeIdentifier) {
					return convert(getFactory(uri, Resource.Factory.Registry.INSTANCE.getProtocolToFactoryMap(),
							Resource.Factory.Registry.INSTANCE.getExtensionToFactoryMap(),
							Resource.Factory.Registry.INSTANCE.getContentTypeToFactoryMap(), contentTypeIdentifier,
							false));
				}

				@Override
				protected URIConverter getURIConverter() {
					return EModelEvolutionResourceSet.this.getURIConverter();
				}

				@Override
				protected Map<?, ?> getContentDescriptionOptions() {
					return getLoadOptions();
				}
			};

			if (eModelEvolution != null) {
				// List<EModel> eModels = eModelEvolution.getModels();
				for (EModel model : registeredEModels) {
					ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
					Factory.Descriptor factoryDescriptor = resourceDescriptor.getFactoryDescriptor();
					resourceFactoryRegistry.getContentTypeToFactoryMap().put(resourceDescriptor.getContentType(),
							factoryDescriptor);
				}

				List<ContentHandlerDescriptor> descriptors = eModelEvolution.getContentHandlers();
				for (ContentHandlerDescriptor contentHandlerDescriptor : descriptors) {
					ContentHandler contentHandler = EModelEvolutionUtil
							.convertContentHandlerDescriptor(contentHandlerDescriptor);
					if (contentHandler != null) {
						getURIConverter().getContentHandlers().add(contentHandler);
					}
				}
			}
		}
		return resourceFactoryRegistry;
	}

	/** The evolution whose versions this resource set loads. */
	public EModelEvolution getEModelEvolution() {
		return eModelEvolution;
	}

	public void setEModelEvolution(EModelEvolution modelEvolution) {
		eModelEvolution = modelEvolution;
	}

	/** The versions this resource set loads. */
	public List<EModel> getRegisteredEModels() {
		return registeredEModels;
	}

	public void setRegisteredEModels(List<EModel> registeredEModels) {
		this.registeredEModels = registeredEModels;
	}

}
