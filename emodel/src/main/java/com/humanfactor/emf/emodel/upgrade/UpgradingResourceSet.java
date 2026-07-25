package com.humanfactor.emf.emodel.upgrade;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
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
 * <p>
 * Where the evolution comes from is configurable via an {@link EvolutionResolver}, resolved at
 * {@link #init()}: pass a caller-built {@link EModelEvolution} (the classic constructor), take the sole
 * registered evolution from the global {@link EModelEvolution.Registry} (the no-arg constructor), resolve
 * it from that registry by a version nsURI ({@link #fromRegistry(String)}), or chain these with
 * {@link EvolutionResolver#firstAvailable(EvolutionResolver...)}.
 */
public class UpgradingResourceSet extends BaseResourceSet {

	private static Logger logger = LoggerFactory.getLogger(UpgradingResourceSet.class);

	private final EvolutionResolver evolutionResolver;
	EModelEvolution eModelEvolution;
	Map<Object, Object> options;

	/**
	 * Upgrade against the single evolution registered in the global {@link EModelEvolution.Registry} —
	 * the zero-configuration form for the common case of one registered model lineage. The consumer
	 * supplies nothing and assumes the registries were populated (by Eclipse, {@code StandaloneProjectMap},
	 * or {@code EModelUpgrades.registerScannedEvolutions}); resolution is deferred to {@link #init()}. If
	 * more than one distinct lineage is registered the default is ambiguous — use
	 * {@link #fromRegistry(String)} with a version nsURI instead.
	 */
	public UpgradingResourceSet() {
		this(EvolutionResolver.fromRegistry());
	}

	/**
	 * Upgrade against the given, already-built evolution (the classic, caller-supplied mode). The
	 * evolution is available immediately, before {@link #init()}.
	 */
	public UpgradingResourceSet(EModelEvolution eModelEvolution) {
		this(EvolutionResolver.of(eModelEvolution));
		this.eModelEvolution = eModelEvolution;
	}

	/**
	 * Upgrade against the evolution the given {@link EvolutionResolver} supplies. Resolution is deferred
	 * to {@link #init()} (and cached), so the evolution can come from the global
	 * {@link EModelEvolution.Registry}, a caller-supplied instance, or a priority chain of these — see
	 * {@link EvolutionResolver#fromRegistry(String)}, {@link EvolutionResolver#of(EModelEvolution)}, and
	 * {@link EvolutionResolver#firstAvailable(EvolutionResolver...)}.
	 */
	public UpgradingResourceSet(EvolutionResolver evolutionResolver) {
		super();
		if (evolutionResolver == null) {
			throw new IllegalArgumentException("evolutionResolver must not be null");
		}
		this.evolutionResolver = evolutionResolver;
	}

	/**
	 * Upgrade against the evolution registered in the global {@link EModelEvolution.Registry} under the
	 * given version nsURI — the consumer supplies only a namespace it already knows and assumes the
	 * registries were populated (by Eclipse, {@code StandaloneProjectMap}, or
	 * {@code EModelUpgrades.registerScannedEvolutions}); no reference to the generated builder is needed.
	 */
	public static UpgradingResourceSet fromRegistry(String versionNsUri) {
		return new UpgradingResourceSet(EvolutionResolver.fromRegistry(versionNsUri));
	}

	/**
	 * The evolution this resource set upgrades against, resolved (once) from the configured
	 * {@link EvolutionResolver} and cached. Raises a clear error if the resolver supplies nothing.
	 */
	EModelEvolution evolution() {
		if (eModelEvolution == null) {
			eModelEvolution = evolutionResolver.resolve();
			if (eModelEvolution == null) {
				throw new IllegalStateException("No EModelEvolution could be resolved for this "
						+ "UpgradingResourceSet. When resolving from the global EModelEvolution.Registry, "
						+ "ensure the model's evolution is registered for the requested nsURI — via a declared "
						+ ".evolution, EModelUpgrades.install/installGlobally, or "
						+ "EModelUpgrades.registerScannedEvolutions — before init().");
			}
		}
		return eModelEvolution;
	}

	public void init() {
		// Resolve the evolution up front (registry lookup, caller-supplied, or a chain), so a resolution
		// miss surfaces here — the documented lifecycle point — rather than deep inside registry population.
		EModelEvolution evolution = evolution();

		/*
		 * Set the Registry, because the default Registry in ResourceSet delegates to the global
		 * Resource.Factory.Registry.INSTANCE maps. Only want the ResourceSet to find the
		 * Resource.Factory instances we specify based on content type
		 */
		setResourceFactoryRegistry(new ResourceFactoryRegistryImpl());

		super.init();

		// Register the URI converter that knows how to upgrade models
		IModelUpgrader upgrader = new EModelEvolutionModelUpgrader(evolution);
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
		List<EModel> eModels = evolution().getModels();
		for (EModel model : eModels) {

			List<VersionedEPackageDescriptor> ePackageDescriptors = model.getDependentEPackages();
			for (VersionedEPackageDescriptor versionedEPackageDescriptor : ePackageDescriptors) {
				// Register every version's package so instances of any version can be read (and the
				// upgraded terminal instance written). The evolution's own descriptor wins over any that
				// happens to already be in the registry — it is the one this resource set upgrades against.
				getPackageRegistry().put(versionedEPackageDescriptor.getNsURI(), versionedEPackageDescriptor);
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

		List<ContentHandlerDescriptor> descriptors = evolution().getContentHandlers();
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
	public Resource createResource(URI uri, String contentType) {
		// getResource(uri, true) demand-creates via this two-arg form with an UNSPECIFIED content type,
		// so resolve unspecified requests to the most-recent version's content type. That gives the source
		// resource the terminal resource factory; the upgrading URI converter rewrites an older instance to
		// the terminal version on the way in, so what the factory parses is always the current format. A
		// caller that passes an explicit content type is honoured unchanged.
		String resolved = (contentType == null || ContentHandler.UNSPECIFIED_CONTENT_TYPE.equals(contentType))
				? getMostRecentEModelContentType() : contentType;
		return super.createResource(uri, resolved);
	}

	public String getMostRecentEModelContentType() {
		return evolution().getMostRecentEModelVersion().getResourceDescriptor().getContentType();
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
		return evolution().getMostRecentEModelVersion().getLoadOptions();
	}

	public Map<String, Object> getEvolutionSaveOptions() {
		Map<String, Object> saveOptions = new HashMap<String, Object>();
		EModel eModel = evolution().getMostRecentEModelVersion();
		List<SerializationOption> eModelOptions = eModel.getResourceDescriptor().getSerializationOptions();
		for (SerializationOption serializationOption : eModelOptions) {
			if (serializationOption.getKey().isSaveOption())
				saveOptions.put(serializationOption.getKey().getLiteral(), serializationOption.getValueObject());
		}
		return saveOptions;
	}

}
