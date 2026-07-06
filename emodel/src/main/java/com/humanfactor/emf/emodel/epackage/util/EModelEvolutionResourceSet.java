package com.humanfactor.emf.emodel.epackage.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.log4j.Logger;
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

public class EModelEvolutionResourceSet extends ResourceSetImpl {

	private static Logger logger = Logger.getLogger(EModelEvolutionResourceSet.class);

	EModelEvolution eModelEvolution;
	List<EModel> registeredEModels;

	public interface EModelRegistryFilter {
		public boolean includeEModel(EModel eModel);
	}

	private EModelEvolutionResourceSet(EModelEvolution modelEvolution) {
		this(modelEvolution, modelEvolution.getModels());
	}

	private EModelEvolutionResourceSet(EModelEvolution modelEvolution, List<EModel> registeredEModels) {
		super();
		this.eModelEvolution = modelEvolution;
		this.registeredEModels = registeredEModels;
	}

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

	public EModelEvolution getEModelEvolution() {
		return eModelEvolution;
	}

	public void setEModelEvolution(EModelEvolution modelEvolution) {
		eModelEvolution = modelEvolution;
	}

	public List<EModel> getRegisteredEModels() {
		return registeredEModels;
	}

	public void setRegisteredEModels(List<EModel> registeredEModels) {
		this.registeredEModels = registeredEModels;
	}

}
