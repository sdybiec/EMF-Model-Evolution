package com.humanfactor.emf.emodel.evolutionbuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.DynamicResourceDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;
import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.ResourceType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.emodel.registry.ClasspathMigratorScanner;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The base {@link IEvolutionBuilder} that supplies everything about a lineage a scan can't derive,
 * leaving a subclass only the model-specific parts. {@link #buildEModelEvolution()} runs the fixed
 * sequence — content handler, load/save {@code OptionKey}s, {@link #buildPackageEvolutions()}, then
 * {@link #buildEModels()} — and the abstract hooks ({@link #getNSURIRegExPattern()},
 * {@link #getPackageIds()}, {@code buildPackageEvolutions}, {@code buildEModels},
 * {@link #getFileExtension}) are what a subclass fills in.
 * <p>
 * Two families of helpers do the heavy lifting so a subclass stays declarative:
 * <ul>
 * <li>{@link #createEModel createEModel} / {@link #createEModelAutoDetect createEModelAutoDetect}
 * turn a (packageId, version) into an {@code EModel}, auto-detecting GENERATED (compiled Java) vs
 * DYNAMIC ({@code .ecore}-only) from what is actually on the classpath.</li>
 * <li>{@link #autoWireScannedMigrators(String) autoWireScannedMigrators} and
 * {@link #buildEModelsFromScan buildEModelsFromScan} discover the migrator chain by scanning a
 * migrator package (see {@code ClasspathMigratorScanner}) and link each step's {@code nextEModel},
 * replacing the drift-prone hand-listed {@code new XMigrator(); setNextEModel(); registry.put()}.</li>
 * </ul>
 * A single-package model can often reduce {@code buildEModels()} to one call to
 * {@code buildEModelsFromScan}; a multi-package model keeps an explicit {@code buildEModels} because
 * a scan cannot derive cross-package dependencies. See {@link BatchEvolutionBuilder} for the
 * directory-driven variant and the reference {@code ScanningLibraryEvolutionBuilder} in the test
 * corpus for a worked example.
 */
public abstract class AbstractEvolutionBuilder implements IEvolutionBuilder {

	private static Logger logger = LoggerFactory.getLogger(AbstractEvolutionBuilder.class);

	protected EModelEvolution eModelEvolution;

	protected void createNewEModelEvolution() {
		eModelEvolution = EModelFactory.eINSTANCE.createEModelEvolution();
	}

	public EModelEvolution getEModelEvolution() {
		return eModelEvolution;
	}

	public void buildEModelEvolution() throws ModelEvolutionException {
		createNewEModelEvolution();
		try {
			buildContentHandler();
			buildOptionKeys();
			buildPackageEvolutions();
			buildEModels();
		} catch (EPackageEvolutionFactoryException | VersionedEPackageException e) {
			throw new ModelEvolutionException(e);
		}
	}

	public void buildOptionKeys() {
		eModelEvolution.getOptionKeys().addAll(createLoadOptionKeys());
		eModelEvolution.getOptionKeys().addAll(createSaveOptionKeys());
	}

	public void buildContentHandler() throws EPackageEvolutionFactoryException {
		PatternContentHandlerDescriptor handlerDescriptor = EModelFactory.eINSTANCE.createPatternContentHandlerDescriptor();
		handlerDescriptor.setId("");
		Pattern regExPattern = Pattern.compile(getNSURIRegExPattern());
		handlerDescriptor.setNsURIPattern(regExPattern);
		handlerDescriptor.setXmlResourceType(ResourceType.XMI);
		eModelEvolution.getContentHandlers().add(handlerDescriptor);
	}

	public abstract String getNSURIRegExPattern();

	protected abstract String[] getPackageIds();

	public abstract void buildPackageEvolutions() throws EPackageEvolutionFactoryException;

	public abstract void buildEModels() throws VersionedEPackageException;

	public List<OptionKey> createLoadOptionKeys() {
		List<OptionKey> optionKeys = new ArrayList<OptionKey>();

		optionKeys.add(
				createLoadOptionKey(LoadOptionKeyType.OPTION_DOM_USE_NAMESPACES_IN_SCOPE, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_LAX_FEATURE_PROCESSING, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS,
				OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE, OptionDataType.BOOLEAN));
		optionKeys.add(
				createLoadOptionKey(LoadOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_USE_LEXICAL_HANDLER, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DEFER_ATTACHMENT, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_USE_DEPRECATED_METHODS, OptionDataType.BOOLEAN));
		optionKeys.add(createLoadOptionKey(LoadOptionKeyType.OPTION_DISABLE_NOTIFY, OptionDataType.BOOLEAN));

		return optionKeys;
	}

	public List<OptionKey> createSaveOptionKeys() {
		List<OptionKey> optionKeys = new ArrayList<OptionKey>();

		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_ENCODING, OptionDataType.STRING));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_XML_VERSION, OptionDataType.STRING));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_PROCESS_DANGLING_HREF, OptionDataType.STRING));

		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_KEEP_DEFAULT_CONTENT, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SAVE_TYPE_INFORMATION, OptionDataType.BOOLEAN));
		optionKeys.add(
				createSaveOptionKey(SaveOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_DECLARE_XML, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_FORMATTED, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SAVE_DOCTYPE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SCHEMA_LOCATION, OptionDataType.BOOLEAN));
		optionKeys.add(
				createSaveOptionKey(SaveOptionKeyType.OPTION_SCHEMA_LOCATION_IMPLEMENTATION, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SKIP_ESCAPE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_SKIP_ESCAPE_URI, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_CONFIGURATION_CACHE, OptionDataType.BOOLEAN));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_USE_FILE_BUFFER, OptionDataType.BOOLEAN));

		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_LINE_WIDTH, OptionDataType.INTEGER));
		optionKeys.add(createSaveOptionKey(SaveOptionKeyType.OPTION_FLUSH_THRESHOLD, OptionDataType.INTEGER));

		return optionKeys;
	}

	public OptionKey createLoadOptionKey(LoadOptionKeyType loadOptionKeyType, OptionDataType optionDataType) {
		return createLoadOptionKey(loadOptionKeyType.getName(), loadOptionKeyType.getLiteral(), optionDataType);
	}

	public OptionKey createSaveOptionKey(SaveOptionKeyType saveOptionKeyType, OptionDataType optionDataType) {
		return createSaveOptionKey(saveOptionKeyType.getName(), saveOptionKeyType.getLiteral(), optionDataType);
	}

	public OptionKey createLoadOptionKey(String name, String literal, OptionDataType optionDataType) {
		OptionKey optionKey;
		optionKey = findOptionKey(name);
		if (optionKey == null) {
			optionKey = EModelFactory.eINSTANCE.createOptionKey();
			optionKey.setDataType(optionDataType);
			optionKey.setLoadOption(true);
			optionKey.setName(name);
			optionKey.setLiteral(literal);
		} else {
			optionKey.setLoadOption(true);
		}
		return optionKey;
	}

	public OptionKey createSaveOptionKey(String name, String literal, OptionDataType optionDataType) {
		OptionKey optionKey;
		optionKey = findOptionKey(name);
		if (optionKey == null) {
			optionKey = EModelFactory.eINSTANCE.createOptionKey();
			optionKey.setDataType(optionDataType);
			optionKey.setSaveOption(true);
			optionKey.setName(name);
			optionKey.setLiteral(literal);
		} else {
			optionKey.setSaveOption(true);
		}
		return optionKey;
	}

	public OptionKey findOptionKey(String name) {
		OptionKey key = null;
		List<OptionKey> keys = eModelEvolution.getOptionKeys();
		for (OptionKey optionKey : keys) {
			if (optionKey.getName().equals(name)) {
				key = optionKey;
				break;
			}
		}
		return key;
	}

	public EModel createEModel(String packageId, VersionIdentifier rootVersionId, EPackageDescriptorType descriptorType)
			throws VersionedEPackageException {
		return createEModel(packageId, rootVersionId, descriptorType, null);
	}

	public EModel createEModel(String packageId, VersionIdentifier rootVersionId, EPackageDescriptorType descriptorType,
			EModel nextEModel) throws VersionedEPackageException {
		EModel eModel;
		VersionedEPackageDescriptor descriptor = eModelEvolution.findEPackageDescriptor(packageId, rootVersionId,
				descriptorType);
		if (descriptor == null) {
			logger.debug("Unable to find a package descriptor for '" + packageId + "' with version " + rootVersionId
					+ " and descriptor type " + descriptorType);
			eModel = null;
		} else {
			eModel = createEModel(rootVersionId, descriptor, nextEModel);
		}
		return eModel;
	}

	public EModel createEModel(VersionIdentifier rootVersionId, VersionedEPackageDescriptor descriptor,
			EModel nextEModel) {
		EModel eModel = EModelFactory.eINSTANCE.createEModel();

		eModel.setVersionId(rootVersionId);

		ResourceDescriptor resourceDescriptor;
		if (descriptor instanceof DynamicEPackageDescriptor) {
			resourceDescriptor = createDynamicResourceDescriptor(eModel, ResourceType.XMI);
		} else if (descriptor instanceof GeneratedEPackageDescriptor) {
			resourceDescriptor = createGeneratedResourceDescriptor(eModel);
		} else {
			logger.error("Don't know how to handle packge descriptor " + descriptor + " of class "
					+ descriptor.getClass().getName() + ". Defaulting to simple XMI resource.");
			resourceDescriptor = createDynamicResourceDescriptor(eModel, ResourceType.XMI);
		}

		resourceDescriptor.setContentType(descriptor.getNsURI());
		resourceDescriptor.setExtension(getFileExtension(descriptor));
		eModelEvolution.getResourceDescriptors().add(resourceDescriptor);
		eModel.setResourceDescriptor(resourceDescriptor);

		eModel.getDependentEPackages().add(descriptor);

		if (nextEModel != null) {
			Migrator migrator = EModelFactory.eINSTANCE.createMigrator();
			migrator.setNextEModel(nextEModel);
			eModel.setMigrator(migrator);
		}

		return eModel;
	}

	/**
	 * Discovers every {@link IMigrator} in {@code migratorPackage} on the classpath, registers each
	 * in the global {@link IMigrator.Registry} (keyed by its source nsURI — the key the runtime looks
	 * migrators up by), and links its {@code nextEModel} to the target {@link EModel} by nsURI. This
	 * replaces the hand-written, drift-prone {@code new XMigrator(); setNextEModel(); registry.put()}
	 * list: a migrator joins the evolution simply by existing in the scanned package. Call it from
	 * {@link #buildEModels()} <em>after</em> the EModels are created (so the targets resolve). Because
	 * the scan is authoritative, it also repairs a stale {@code plugin.xml} that omits a step.
	 *
	 * @return the number of migrators wired to a target EModel.
	 */
	protected int autoWireScannedMigrators(String migratorPackage) {
		return autoWireScannedMigrators(ClasspathMigratorScanner.scan(migratorPackage));
	}

	/** As {@link #autoWireScannedMigrators(String)}, over an already-scanned migrator list. */
	protected int autoWireScannedMigrators(List<IMigrator> migrators) {
		int wired = 0;
		for (IMigrator migrator : migrators) {
			IMigrator.Registry.INSTANCE.put(migrator.getSourceEModelPackageURI(), migrator);
			try {
				EModel target = eModelEvolution.findEModel(migrator.getTargetEModelPackageURI());
				if (target != null) {
					migrator.setNextEModel(target);
					wired++;
				} else {
					logger.warn("Scanned migrator " + migrator.getClass().getName() + " targets an unknown EModel: "
							+ migrator.getTargetEModelPackageURI());
				}
			} catch (ModelEvolutionException e) {
				logger.warn("Could not resolve target EModel for " + migrator.getClass().getName() + ": "
						+ e.getMessage());
			}
		}
		logger.info("Auto-wired " + wired + " of " + migrators.size() + " scanned migrator(s)");
		return wired;
	}

	/**
	 * Creates an EModel for {@code versionId}, <b>auto-detecting</b> its descriptor type: a generated
	 * descriptor is preferred when one exists (compiled Java classes), else the dynamic
	 * ({@code .ecore}-only) descriptor. This lets a builder create a version node without stating
	 * GENERATED vs DYNAMIC — the packaging decides. Returns null (with a warning) if neither exists.
	 */
	public EModel createEModelAutoDetect(String packageId, VersionIdentifier versionId, EModel nextEModel)
			throws VersionedEPackageException {
		if (hasDescriptor(packageId, versionId, EPackageDescriptorType.GENERATED)) {
			return createEModel(packageId, versionId, EPackageDescriptorType.GENERATED, nextEModel);
		}
		if (hasDescriptor(packageId, versionId, EPackageDescriptorType.DYNAMIC)) {
			return createEModel(packageId, versionId, EPackageDescriptorType.DYNAMIC, nextEModel);
		}
		logger.warn("No generated or dynamic package descriptor for " + packageId + " " + versionId + "; skipping.");
		return null;
	}

	private boolean hasDescriptor(String packageId, VersionIdentifier versionId, EPackageDescriptorType type) {
		try {
			return eModelEvolution.findEPackageDescriptor(packageId, versionId, type) != null;
		} catch (VersionedEPackageException e) {
			return false;
		}
	}

	/**
	 * A fully <b>scan-derived</b> {@code buildEModels} for a single-package model: it enumerates every
	 * version from the discovered package descriptors, creates an EModel per version with its
	 * descriptor type {@linkplain #createEModelAutoDetect auto-detected}, links the chain from the
	 * migrators discovered in {@code migratorPackage} (newest-first so each successor exists before
	 * its predecessor), and registers/wires those migrators. A version with no migrator (e.g. the
	 * initial one) is still created; the migrators supply the ordering. Multi-package models keep an
	 * explicit {@code buildEModels} because a scan can't derive cross-package dependencies.
	 */
	protected void buildEModelsFromScan(String packageId, String migratorPackage) throws VersionedEPackageException {
		buildEModelsFromScan(packageId, ClasspathMigratorScanner.scan(migratorPackage));
	}

	/**
	 * As {@link #buildEModelsFromScan(String, String)}, but sourcing the migrator chain from the global
	 * {@link IMigrator.Registry} (already populated by the runtime scan) instead of a migrator-package
	 * scan — so an evolution can be assembled with no compile-time knowledge of the migrator package.
	 */
	protected void buildEModelsFromScan(String packageId) throws VersionedEPackageException {
		buildEModelsFromScan(packageId, registeredMigrators());
	}

	/** The registered migrators (resolving {@link IMigrator.Descriptor} wrappers) from the global registry. */
	private static List<IMigrator> registeredMigrators() {
		List<IMigrator> migrators = new ArrayList<IMigrator>();
		for (Object value : new ArrayList<Object>(IMigrator.Registry.INSTANCE.values())) {
			if (value instanceof IMigrator) {
				migrators.add((IMigrator) value);
			} else if (value instanceof IMigrator.Descriptor) {
				IMigrator migrator = ((IMigrator.Descriptor) value).getMigrator();
				if (migrator != null) {
					migrators.add(migrator);
				}
			}
		}
		return migrators;
	}

	/** Assembles the EModel chain for {@code packageId} from the discovered versions and {@code migrators}. */
	protected void buildEModelsFromScan(String packageId, List<IMigrator> migrators) throws VersionedEPackageException {
		// Migrator edges (source package nsURI -> target package nsURI) give the chain order.
		final Map<String, String> successorNsUri = new HashMap<String, String>();
		for (IMigrator migrator : migrators) {
			successorNsUri.put(migrator.getSourceEModelPackageURI(), migrator.getTargetEModelPackageURI());
		}

		// Every version of this package that has a descriptor, keyed by its package nsURI.
		final Map<String, VersionIdentifier> versionByNsUri = new HashMap<String, VersionIdentifier>();
		EPackageEvolution packageEvolution = findPackageEvolution(packageId);
		if (packageEvolution != null) {
			for (GeneratedEPackageDescriptor descriptor : packageEvolution.getGeneratedEPackageDescriptors()) {
				versionByNsUri.put(descriptor.getNsURI(), descriptor.getVersionId());
			}
			for (DynamicEPackageDescriptor descriptor : packageEvolution.getDynamicEPackageDescriptors()) {
				versionByNsUri.put(descriptor.getNsURI(), descriptor.getVersionId());
			}
		}

		// Newest-first, so a version's successor EModel is created before the version itself.
		List<String> nsUris = new ArrayList<String>(versionByNsUri.keySet());
		Collections.sort(nsUris, new Comparator<String>() {
			public int compare(String a, String b) {
				return versionByNsUri.get(b).compareTo(versionByNsUri.get(a));
			}
		});

		Map<String, EModel> createdByNsUri = new HashMap<String, EModel>();
		for (String nsUri : nsUris) {
			String targetNsUri = successorNsUri.get(nsUri);
			EModel successor = (targetNsUri != null) ? createdByNsUri.get(targetNsUri) : null;
			EModel eModel = createEModelAutoDetect(packageId, versionByNsUri.get(nsUri), successor);
			if (eModel != null) {
				createdByNsUri.put(nsUri, eModel);
				eModelEvolution.getModels().add(eModel);
			}
		}

		autoWireScannedMigrators(migrators);
	}

	private EPackageEvolution findPackageEvolution(String packageId) {
		for (EPackageEvolution packageEvolution : eModelEvolution.getPackageEvolutions()) {
			if (packageId.equals(packageEvolution.getPackageId())) {
				return packageEvolution;
			}
		}
		return null;
	}

	protected abstract String getFileExtension(VersionedEPackageDescriptor descriptor);

	public ResourceDescriptor createDynamicResourceDescriptor(EModel eModel, ResourceType resourceType) {
		final DynamicResourceDescriptor resourceDescriptor = EModelFactory.eINSTANCE.createDynamicResourceDescriptor();
		resourceDescriptor.setType(resourceType);
		List<SerializationOption> options = createOptions(eModel);
		resourceDescriptor.getSerializationOptions().addAll(options);

		/*
		 * Map<String, Object> factoryMap = Resource.Factory.Registry.INSTANCE
		 * .getContentTypeToFactoryMap(); Object object =
		 * factoryMap.get(resourceDescriptor.getContentType()); if (object != null) {
		 * Resource.Factory.Descriptor factoryDescriptor; if (object instanceof
		 * Resource.Factory.Descriptor) { factoryDescriptor =
		 * (Resource.Factory.Descriptor) object;
		 * resourceDescriptor.setFactoryDescriptor(factoryDescriptor); } else if (object
		 * instanceof Factory) { factoryDescriptor = new Resource.Factory.Descriptor() {
		 * public Factory createFactory() { Map<String, Object> factoryMap =
		 * Resource.Factory.Registry.INSTANCE .getContentTypeToFactoryMap(); Factory
		 * factory = (Factory) factoryMap.get(resourceDescriptor .getContentType());
		 * return factory; } };
		 * resourceDescriptor.setFactoryDescriptor(factoryDescriptor); } }
		 */

		return resourceDescriptor;
	}

	public ResourceDescriptor createGeneratedResourceDescriptor(EModel eModel) {
		final GeneratedResourceDescriptor resourceDescriptor = EModelFactory.eINSTANCE.createGeneratedResourceDescriptor();
		List<SerializationOption> options = createOptions(eModel);
		resourceDescriptor.getSerializationOptions().addAll(options);

		/*
		 * Map<String, Object> factoryMap = Resource.Factory.Registry.INSTANCE
		 * .getContentTypeToFactoryMap(); Object object =
		 * factoryMap.get(resourceDescriptor.getContentType()); if (object != null) {
		 * Resource.Factory.Descriptor factoryDescriptor; if (object instanceof
		 * Resource.Factory.Descriptor) { factoryDescriptor =
		 * (Resource.Factory.Descriptor) object;
		 * resourceDescriptor.setFactoryDescriptor(factoryDescriptor); } else if (object
		 * instanceof Factory) { factoryDescriptor = new Resource.Factory.Descriptor() {
		 * public Factory createFactory() { Map<String, Object> factoryMap =
		 * Resource.Factory.Registry.INSTANCE .getContentTypeToFactoryMap(); Factory
		 * factory = (Factory) factoryMap.get(resourceDescriptor .getContentType());
		 * return factory; } };
		 * resourceDescriptor.setFactoryDescriptor(factoryDescriptor); } }
		 */

		return resourceDescriptor;
	}

	public List<SerializationOption> createOptions(EModel eModel) {
		List<SerializationOption> serializationOptions = new ArrayList<SerializationOption>();
		return serializationOptions;
	}

}
