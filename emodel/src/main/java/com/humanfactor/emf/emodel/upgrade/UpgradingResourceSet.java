package com.humanfactor.emf.emodel.upgrade;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.resource.ContentHandler;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipse.emf.ecore.resource.URIHandler;
import org.eclipse.emf.ecore.resource.impl.ResourceFactoryRegistryImpl;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.util.EModelEvolutionUtil;
import com.humanfactor.emf.upgrade.IModelUpgrader;
import com.humanfactor.emf.upgrade.UpgradingURIConverter;
import com.humanfactor.emf.util.TempURIHandler;

/**
 * A self-wiring {@link ResourceSet} for a given {@link EModelEvolution}: after construction, call
 * {@link #init()} and every {@code getResource(uri, true)} transparently upgrades an older-version
 * instance to the most recent version on load. {@code init()} installs an
 * {@link UpgradingURIConverter} backed by an {@link EModelEvolutionModelUpgrader}, registers the
 * lineage's content handlers (for nsURI→version detection), and populates the package and
 * resource-factory registries from the evolution's descriptors so every version's format can be read
 * and written. It also isolates its own {@code Resource.Factory.Registry} so content-type resolution
 * uses only the evolution's factories, not the global defaults.
 * <p>
 * It is the all-in-one alternative to assembling the pieces by hand (the seam the generated {@code
 * <Model>Upgrade} facade and the runtime tutorials otherwise show explicitly: build the evolution →
 * {@code EModelEvolutionModelUpgrader} → {@code UpgradingURIConverter} → {@code setURIConverter}).
 */
public class UpgradingResourceSet extends BaseResourceSet {

	private static Logger logger = LogManager.getLogger(UpgradingResourceSet.class);

	EModelEvolution eModelEvolution;
	Map<Object, Object> options;

	public UpgradingResourceSet(EModelEvolution eModelEvolution) {
		super();
		this.eModelEvolution = eModelEvolution;
	}

	public void init() {
		/*
		 * Set the Registry, because the default Registry in ResourceSet delegates to the global
		 * Resource.Factory.Registry.INSTANCE maps. Only want the ResourceSet to find the
		 * Resource.Factory instances we specify based on content type
		 */
		setResourceFactoryRegistry(new ResourceFactoryRegistryImpl());

		super.init();

		// Register the URI converter that knows how to upgrade models
		IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(eModelEvolution);
		upgrader.setResourceSet(this);

		// Add the VFSURI Handler
		Collection<URIHandler> uriHandlers = new ArrayList<URIHandler>();
		uriHandlers.add(new TempURIHandler());
		// uriHandlers.add(new VFSURIHandlerImpl());
		uriHandlers.addAll(URIHandler.DEFAULT_HANDLERS);
		URIConverter upgradingConverter = new UpgradingURIConverter(uriHandlers,
				ContentHandler.Registry.INSTANCE.contentHandlers(), upgrader);

		List<ContentHandler> handlers = getContentHandlers();
		if (!handlers.isEmpty()) {
			// Add the content types to the front of the list
			upgradingConverter.getContentHandlers().addAll(0, getContentHandlers());
		}
		setURIConverter(upgradingConverter);

		getLoadOptions().putAll(getEvolutionOptions());
	}

	protected void populateRegistries() {
		super.populateRegistries();

		/*
		 * Populate the package and resource factory registries in the ResourceSet so it can read
		 * and write all the model formats.
		 */
		List<EModel> eModels = eModelEvolution.getModels();
		for (EModel model : eModels) {

			List<VersionedEPackageDescriptor> ePackageDescriptors = model.getDependentEPackages();
			for (VersionedEPackageDescriptor versionedEPackageDescriptor : ePackageDescriptors) {
				EPackage.Descriptor descriptor = (EPackage.Descriptor) getPackageRegistry()
						.get(versionedEPackageDescriptor.getNsURI());
				if (descriptor != null) {
					//logger.warn("An EPackage descriptor with this nsURI '" + versionedEPackageDescriptor.getNsURI()
					//		+ "' is already registered in the ResourceSet registry.");
					getPackageRegistry().put(versionedEPackageDescriptor.getNsURI(), versionedEPackageDescriptor);
				}
			}

			ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
			Factory.Descriptor factoryDescriptor = resourceDescriptor.getFactoryDescriptor();

			if (resourceDescriptor.getContentType() != null
					&& resourceDescriptor.getContentType().trim().length() > 0) {
				getResourceFactoryRegistry().getContentTypeToFactoryMap().put(resourceDescriptor.getContentType(),
						factoryDescriptor);
			}

			/*
			 * if (resourceDescriptor.getExtension() != null &&
			 * resourceDescriptor.getExtension().trim().length() > 0) { resourceSet
			 * .getResourceFactoryRegistry().getExtensionToFactoryMap().put(
			 * resourceDescriptor.getExtension(), factoryDescriptor); }
			 */
		}
	}

	@Override
	protected void updateURIHandlers(List<URIHandler> uriHandlers) {
		// TODO Auto-generated method stub
		super.updateURIHandlers(uriHandlers);
	}

	protected List<ContentHandler> getContentHandlers() {
		List<ContentHandler> handlers = new ArrayList<ContentHandler>();

		List<ContentHandlerDescriptor> descriptors = eModelEvolution.getContentHandlers();
		for (ContentHandlerDescriptor contentHandlerDescriptor : descriptors) {
			ContentHandler contentHandler = EModelEvolutionUtil
					.convertContentHandlerDescriptor(contentHandlerDescriptor);
			if (contentHandler != null) {
				handlers.add(contentHandler);
			}
		}
		return handlers;
	}

	@Override
	public Resource createResource(URI uri) {
		return super.createResource(uri, getMostRecentEModelContentType());
	}

	public String getMostRecentEModelContentType() {
		return eModelEvolution.getMostRecentEModelVersion().getResourceDescriptor().getContentType();
	}

	public Map<Object, Object> getEvolutionOptions() {
		if (options == null) {
			options = new HashMap<Object, Object>();
			options.putAll(getEvolutionLoadOptions());
			options.putAll(getEvolutionSaveOptions());
		}
		return options;
	}

	public Map<Object, Object> getEvolutionLoadOptions() {
		// The load options are computed once, by the model version itself.
		return eModelEvolution.getMostRecentEModelVersion().getLoadOptions();
	}

	public Map<String, Object> getEvolutionSaveOptions() {
		Map<String, Object> saveOptions = new HashMap<String, Object>();
		EModel eModel = eModelEvolution.getMostRecentEModelVersion();
		List<SerializationOption> eModelOptions = eModel.getResourceDescriptor().getSerializationOptions();
		for (SerializationOption serializationOption : eModelOptions) {
			if (serializationOption.getKey().isSaveOption())
				saveOptions.put(serializationOption.getKey().getLiteral(), serializationOption.getValueObject());
		}
		return saveOptions;
	}

}
