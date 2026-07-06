package com.humanfactor.emf.emodel.impl;

import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcorePackage;
import org.eclipse.emf.ecore.impl.EPackageImpl;
import org.eclipse.emf.ecore.resource.Resource;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.DynamicResourceDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.FixedContentHandlerDescriptor;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;
import com.humanfactor.emf.emodel.LoadOptionKeyType;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.NamespaceURIFormatter;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.ResourceType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The <b>Package</b> implementation for the EModel metamodel.
 *
 * <p>
 * Phase&nbsp;1 note: metamodel operations are exposed as Java methods, so the
 * reflective {@code EOperation} metadata is not registered here.
 * </p>
 */
public class EModelPackageImpl extends EPackageImpl implements EModelPackage {

	private EClass emodelEvolutionEClass = null;
	private EClass emodelEClass = null;
	private EClass ePackageEvolutionEClass = null;
	private EClass versionedEPackageDescriptorEClass = null;
	private EClass dynamicEPackageDescriptorEClass = null;
	private EClass generatedEPackageDescriptorEClass = null;
	private EClass migratorEClass = null;
	private EClass contentHandlerDescriptorEClass = null;
	private EClass fixedContentHandlerDescriptorEClass = null;
	private EClass patternContentHandlerDescriptorEClass = null;
	private EClass resourceDescriptorEClass = null;
	private EClass dynamicResourceDescriptorEClass = null;
	private EClass generatedResourceDescriptorEClass = null;
	private EClass serializationOptionEClass = null;
	private EClass optionKeyEClass = null;
	private EClass namespaceURIFormatterEClass = null;

	private EEnum optionDataTypeEEnum = null;
	private EEnum loadOptionKeyTypeEEnum = null;
	private EEnum saveOptionKeyTypeEEnum = null;
	private EEnum ePackageDescriptorTypeEEnum = null;
	private EEnum resourceTypeEEnum = null;

	private EDataType objectEDataType = null;
	private EDataType patternEDataType = null;
	private EDataType versionIdentifierEDataType = null;
	private EDataType uriEDataType = null;
	private EDataType versionedEPackageExceptionEDataType = null;
	private EDataType modelEvolutionExceptionEDataType = null;
	private EDataType resourceFactoryDescriptorEDataType = null;
	private EDataType mapEDataType = null;
	private EDataType monitorEDataType = null;
	private EDataType ePackageEvolutionFactoryExceptionEDataType = null;

	private boolean isCreated = false;
	private boolean isInitialized = false;

	private EModelPackageImpl() {
		super(eNS_URI, EModelFactory.eINSTANCE);
	}

	private static boolean isInited = false;

	public static EModelPackage init() {
		if (isInited) {
			return (EModelPackage) EPackage.Registry.INSTANCE.getEPackage(EModelPackage.eNS_URI);
		}

		Object registeredEModelPackage = EPackage.Registry.INSTANCE.get(eNS_URI);
		EModelPackageImpl theEModelPackage = registeredEModelPackage instanceof EModelPackageImpl
				? (EModelPackageImpl) registeredEModelPackage
				: new EModelPackageImpl();

		isInited = true;

		// Initialize simple dependencies
		EcorePackage.eINSTANCE.eClass();

		// Create package meta-data objects
		theEModelPackage.createPackageContents();

		// Initialize created meta-data
		theEModelPackage.initializePackageContents();

		// Mark meta-data to indicate it can't be changed
		theEModelPackage.freeze();

		EPackage.Registry.INSTANCE.put(EModelPackage.eNS_URI, theEModelPackage);
		return theEModelPackage;
	}

	// -------------------------------------------------------------------------
	// Local feature accessors (retrieve a feature by its index within the class's
	// own structural features, i.e. featureID - superType feature count).
	// -------------------------------------------------------------------------
	private static EAttribute attr(EClass eClass, int localIndex) {
		return (EAttribute) eClass.getEStructuralFeatures().get(localIndex);
	}

	private static EReference ref(EClass eClass, int localIndex) {
		return (EReference) eClass.getEStructuralFeatures().get(localIndex);
	}

	public void createPackageContents() {
		if (isCreated) {
			return;
		}
		isCreated = true;

		emodelEvolutionEClass = createEClass(EMODEL_EVOLUTION);
		createEAttribute(emodelEvolutionEClass, EMODEL_EVOLUTION__NAME);
		createEReference(emodelEvolutionEClass, EMODEL_EVOLUTION__MODELS);
		createEReference(emodelEvolutionEClass, EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS);
		createEReference(emodelEvolutionEClass, EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION);
		createEReference(emodelEvolutionEClass, EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS);
		createEReference(emodelEvolutionEClass, EMODEL_EVOLUTION__OPTION_KEYS);
		createEReference(emodelEvolutionEClass, EMODEL_EVOLUTION__CONTENT_HANDLERS);

		emodelEClass = createEClass(EMODEL);
		createEAttribute(emodelEClass, EMODEL__VERSION_ID);
		createEReference(emodelEClass, EMODEL__DEPENDENT_EPACKAGES);
		createEReference(emodelEClass, EMODEL__RESOURCE_DESCRIPTOR);
		createEReference(emodelEClass, EMODEL__MIGRATOR);

		ePackageEvolutionEClass = createEClass(EPACKAGE_EVOLUTION);
		createEAttribute(ePackageEvolutionEClass, EPACKAGE_EVOLUTION__PACKAGE_ID);
		createEReference(ePackageEvolutionEClass, EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS);
		createEReference(ePackageEvolutionEClass, EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS);
		createEReference(ePackageEvolutionEClass, EPACKAGE_EVOLUTION__NS_URI_FORMATTER);

		versionedEPackageDescriptorEClass = createEClass(VERSIONED_EPACKAGE_DESCRIPTOR);
		createEAttribute(versionedEPackageDescriptorEClass, VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID);
		createEAttribute(versionedEPackageDescriptorEClass, VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI);
		createEAttribute(versionedEPackageDescriptorEClass, VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION);
		createEReference(versionedEPackageDescriptorEClass, VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE);
		createEReference(versionedEPackageDescriptorEClass, VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL);
		createEAttribute(versionedEPackageDescriptorEClass, VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME);

		dynamicEPackageDescriptorEClass = createEClass(DYNAMIC_EPACKAGE_DESCRIPTOR);
		createEAttribute(dynamicEPackageDescriptorEClass, DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI);

		generatedEPackageDescriptorEClass = createEClass(GENERATED_EPACKAGE_DESCRIPTOR);
		createEAttribute(generatedEPackageDescriptorEClass, GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI);
		createEAttribute(generatedEPackageDescriptorEClass, GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME);
		createEAttribute(generatedEPackageDescriptorEClass,
				GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME);

		migratorEClass = createEClass(MIGRATOR);
		createEReference(migratorEClass, MIGRATOR__NEXT_EMODEL);
		createEReference(migratorEClass, MIGRATOR__SOURCE_EMODEL);
		createEAttribute(migratorEClass, MIGRATOR__SOURCE_EMODEL_PACKAGE_URI);
		createEAttribute(migratorEClass, MIGRATOR__TARGET_EMODEL_PACKAGE_URI);

		contentHandlerDescriptorEClass = createEClass(CONTENT_HANDLER_DESCRIPTOR);
		createEAttribute(contentHandlerDescriptorEClass, CONTENT_HANDLER_DESCRIPTOR__ID);
		createEAttribute(contentHandlerDescriptorEClass, CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS);
		createEAttribute(contentHandlerDescriptorEClass, CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE);

		fixedContentHandlerDescriptorEClass = createEClass(FIXED_CONTENT_HANDLER_DESCRIPTOR);
		createEAttribute(fixedContentHandlerDescriptorEClass, FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI);

		patternContentHandlerDescriptorEClass = createEClass(PATTERN_CONTENT_HANDLER_DESCRIPTOR);
		createEAttribute(patternContentHandlerDescriptorEClass, PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN);

		resourceDescriptorEClass = createEClass(RESOURCE_DESCRIPTOR);
		createEAttribute(resourceDescriptorEClass, RESOURCE_DESCRIPTOR__CONTENT_TYPE);
		createEAttribute(resourceDescriptorEClass, RESOURCE_DESCRIPTOR__EXTENSION);
		createEAttribute(resourceDescriptorEClass, RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR);
		createEReference(resourceDescriptorEClass, RESOURCE_DESCRIPTOR__EMODEL);
		createEReference(resourceDescriptorEClass, RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS);

		dynamicResourceDescriptorEClass = createEClass(DYNAMIC_RESOURCE_DESCRIPTOR);
		createEAttribute(dynamicResourceDescriptorEClass, DYNAMIC_RESOURCE_DESCRIPTOR__TYPE);

		generatedResourceDescriptorEClass = createEClass(GENERATED_RESOURCE_DESCRIPTOR);
		createEAttribute(generatedResourceDescriptorEClass, GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME);

		serializationOptionEClass = createEClass(SERIALIZATION_OPTION);
		createEReference(serializationOptionEClass, SERIALIZATION_OPTION__KEY);
		createEAttribute(serializationOptionEClass, SERIALIZATION_OPTION__VALUE);
		createEAttribute(serializationOptionEClass, SERIALIZATION_OPTION__VALUE_OBJECT);

		optionKeyEClass = createEClass(OPTION_KEY);
		createEAttribute(optionKeyEClass, OPTION_KEY__NAME);
		createEAttribute(optionKeyEClass, OPTION_KEY__LITERAL);
		createEAttribute(optionKeyEClass, OPTION_KEY__DATA_TYPE);
		createEAttribute(optionKeyEClass, OPTION_KEY__LOAD_OPTION);
		createEAttribute(optionKeyEClass, OPTION_KEY__SAVE_OPTION);

		namespaceURIFormatterEClass = createEClass(NAMESPACE_URI_FORMATTER);
		createEAttribute(namespaceURIFormatterEClass, NAMESPACE_URI_FORMATTER__NS_URI_FORMAT);

		optionDataTypeEEnum = createEEnum(OPTION_DATA_TYPE);
		loadOptionKeyTypeEEnum = createEEnum(LOAD_OPTION_KEY_TYPE);
		saveOptionKeyTypeEEnum = createEEnum(SAVE_OPTION_KEY_TYPE);
		ePackageDescriptorTypeEEnum = createEEnum(EPACKAGE_DESCRIPTOR_TYPE);
		resourceTypeEEnum = createEEnum(RESOURCE_TYPE);

		objectEDataType = createEDataType(OBJECT);
		patternEDataType = createEDataType(PATTERN);
		versionIdentifierEDataType = createEDataType(VERSION_IDENTIFIER);
		uriEDataType = createEDataType(URI);
		versionedEPackageExceptionEDataType = createEDataType(VERSIONED_EPACKAGE_EXCEPTION);
		modelEvolutionExceptionEDataType = createEDataType(MODEL_EVOLUTION_EXCEPTION);
		resourceFactoryDescriptorEDataType = createEDataType(RESOURCE_FACTORY_DESCRIPTOR);
		mapEDataType = createEDataType(MAP);
		monitorEDataType = createEDataType(MONITOR);
		ePackageEvolutionFactoryExceptionEDataType = createEDataType(EPACKAGE_EVOLUTION_FACTORY_EXCEPTION);
	}

	public void initializePackageContents() {
		if (isInitialized) {
			return;
		}
		isInitialized = true;

		setName(eNAME);
		setNsPrefix(eNS_PREFIX);
		setNsURI(eNS_URI);

		EcorePackage theEcorePackage = (EcorePackage) EPackage.Registry.INSTANCE.getEPackage(EcorePackage.eNS_URI);

		// Supertypes
		dynamicEPackageDescriptorEClass.getESuperTypes().add(this.getVersionedEPackageDescriptor());
		generatedEPackageDescriptorEClass.getESuperTypes().add(this.getVersionedEPackageDescriptor());
		fixedContentHandlerDescriptorEClass.getESuperTypes().add(this.getContentHandlerDescriptor());
		patternContentHandlerDescriptorEClass.getESuperTypes().add(this.getContentHandlerDescriptor());
		dynamicResourceDescriptorEClass.getESuperTypes().add(this.getResourceDescriptor());
		generatedResourceDescriptorEClass.getESuperTypes().add(this.getResourceDescriptor());

		// EModelEvolution
		initEClass(emodelEvolutionEClass, EModelEvolution.class, "EModelEvolution", !IS_ABSTRACT, !IS_INTERFACE,
				IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(emodelEvolutionEClass, 0), theEcorePackage.getEString(), "name", null, 0, 1,
				EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEvolutionEClass, 1), this.getEModel(), null, "models", null, 1, -1,
				EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEvolutionEClass, 2), this.getEPackageEvolution(), null, "packageEvolutions", null, 1,
				-1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEvolutionEClass, 3), this.getEModel(), null, "mostRecentEModelVersion", null, 0, 1,
				EModelEvolution.class, IS_TRANSIENT, IS_VOLATILE, !IS_CHANGEABLE, !IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEvolutionEClass, 4), this.getResourceDescriptor(), null, "resourceDescriptors", null, 0,
				-1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEvolutionEClass, 5), this.getOptionKey(), null, "optionKeys", null, 0, -1,
				EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEvolutionEClass, 6), this.getContentHandlerDescriptor(), null, "contentHandlers", null,
				0, -1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE,
				!IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// EModel
		initEClass(emodelEClass, EModel.class, "EModel", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(emodelEClass, 0), this.getVersionIdentifier(), "versionId", null, 0, 1, EModel.class,
				!IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEClass, 1), this.getVersionedEPackageDescriptor(),
				this.getVersionedEPackageDescriptor_EModel(), "dependentEPackages", null, 0, -1, EModel.class,
				!IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEClass, 2), this.getResourceDescriptor(), this.getResourceDescriptor_EModel(),
				"resourceDescriptor", null, 0, 1, EModel.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE,
				!IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(emodelEClass, 3), this.getMigrator(), this.getMigrator_SourceEModel(), "migrator", null, 0, 1,
				EModel.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// EPackageEvolution
		initEClass(ePackageEvolutionEClass, EPackageEvolution.class, "EPackageEvolution", !IS_ABSTRACT, !IS_INTERFACE,
				IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(ePackageEvolutionEClass, 0), theEcorePackage.getEString(), "packageId", null, 0, 1,
				EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEReference(ref(ePackageEvolutionEClass, 1), this.getDynamicEPackageDescriptor(), null,
				"dynamicEPackageDescriptors", null, 0, -1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE,
				IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(ePackageEvolutionEClass, 2), this.getGeneratedEPackageDescriptor(), null,
				"generatedEPackageDescriptors", null, 0, -1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE,
				IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(ePackageEvolutionEClass, 3), this.getNamespaceURIFormatter(), null, "nsURIFormatter", null, 0,
				1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// VersionedEPackageDescriptor
		initEClass(versionedEPackageDescriptorEClass, VersionedEPackageDescriptor.class, "VersionedEPackageDescriptor",
				IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(versionedEPackageDescriptorEClass, 0), this.getVersionIdentifier(), "versionId", null, 0, 1,
				VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(versionedEPackageDescriptorEClass, 1), theEcorePackage.getEString(), "nsURI", null, 0, 1,
				VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(versionedEPackageDescriptorEClass, 2), theEcorePackage.getEBoolean(),
				"declaredPackageExtension", "false", 0, 1, VersionedEPackageDescriptor.class, !IS_TRANSIENT,
				!IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(versionedEPackageDescriptorEClass, 3), theEcorePackage.getEPackage(), null, "ePackage", null,
				1, 1, VersionedEPackageDescriptor.class, IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE,
				IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(versionedEPackageDescriptorEClass, 4), this.getEModel(), this.getEModel_DependentEPackages(),
				"eModel", null, 0, -1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE,
				!IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(versionedEPackageDescriptorEClass, 5), theEcorePackage.getEString(), "projectName", null, 0,
				1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// DynamicEPackageDescriptor
		initEClass(dynamicEPackageDescriptorEClass, DynamicEPackageDescriptor.class, "DynamicEPackageDescriptor",
				!IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(dynamicEPackageDescriptorEClass, 0), this.getURI(), "ecoreFileURI", null, 0, 1,
				DynamicEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// GeneratedEPackageDescriptor
		initEClass(generatedEPackageDescriptorEClass, GeneratedEPackageDescriptor.class, "GeneratedEPackageDescriptor",
				!IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(generatedEPackageDescriptorEClass, 0), this.getURI(), "genModelURI", null, 0, 1,
				GeneratedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(generatedEPackageDescriptorEClass, 1), theEcorePackage.getEString(), "packageImplClassName",
				null, 0, 1, GeneratedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE,
				!IS_ID, IS_UNIQUE, IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(generatedEPackageDescriptorEClass, 2), theEcorePackage.getEString(),
				"resourceFactoryImplClassName", null, 0, 1, GeneratedEPackageDescriptor.class, !IS_TRANSIENT,
				!IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// Migrator
		initEClass(migratorEClass, Migrator.class, "Migrator", !IS_ABSTRACT, !IS_INTERFACE,
				IS_GENERATED_INSTANCE_CLASS);
		initEReference(ref(migratorEClass, 0), this.getEModel(), null, "nextEModel", null, 0, 1, Migrator.class,
				!IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEReference(ref(migratorEClass, 1), this.getEModel(), this.getEModel_Migrator(), "sourceEModel", null, 0, 1,
				Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(migratorEClass, 2), theEcorePackage.getEString(), "sourceEModelPackageURI", null, 0, 1,
				Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(migratorEClass, 3), theEcorePackage.getEString(), "targetEModelPackageURI", null, 0, 1,
				Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);

		// ContentHandlerDescriptor
		initEClass(contentHandlerDescriptorEClass, ContentHandlerDescriptor.class, "ContentHandlerDescriptor",
				IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(contentHandlerDescriptorEClass, 0), theEcorePackage.getEString(), "id", null, 0, 1,
				ContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(contentHandlerDescriptorEClass, 1), theEcorePackage.getEString(), "handledFileExtensions",
				null, 0, -1, ContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE,
				!IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(contentHandlerDescriptorEClass, 2), this.getResourceType(), "xmlResourceType", null, 0, 1,
				ContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// FixedContentHandlerDescriptor
		initEClass(fixedContentHandlerDescriptorEClass, FixedContentHandlerDescriptor.class,
				"FixedContentHandlerDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(fixedContentHandlerDescriptorEClass, 0), theEcorePackage.getEString(), "nsURI", null, 0, 1,
				FixedContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// PatternContentHandlerDescriptor
		initEClass(patternContentHandlerDescriptorEClass, PatternContentHandlerDescriptor.class,
				"PatternContentHandlerDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(patternContentHandlerDescriptorEClass, 0), this.getPattern(), "nsURIPattern", null, 0, 1,
				PatternContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE,
				!IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// ResourceDescriptor
		initEClass(resourceDescriptorEClass, ResourceDescriptor.class, "ResourceDescriptor", IS_ABSTRACT, !IS_INTERFACE,
				IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(resourceDescriptorEClass, 0), theEcorePackage.getEString(), "contentType", null, 0, 1,
				ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(resourceDescriptorEClass, 1), theEcorePackage.getEString(), "extension", null, 0, 1,
				ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(resourceDescriptorEClass, 2), this.getResourceFactoryDescriptor(), "factoryDescriptor", "",
				0, 1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(resourceDescriptorEClass, 3), this.getEModel(), this.getEModel_ResourceDescriptor(), "eModel",
				null, 0, 1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE,
				IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(ref(resourceDescriptorEClass, 4), this.getSerializationOption(), null, "serializationOptions",
				null, 0, -1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE,
				!IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// DynamicResourceDescriptor
		initEClass(dynamicResourceDescriptorEClass, DynamicResourceDescriptor.class, "DynamicResourceDescriptor",
				!IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(dynamicResourceDescriptorEClass, 0), this.getResourceType(), "type", null, 0, 1,
				DynamicResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// GeneratedResourceDescriptor
		initEClass(generatedResourceDescriptorEClass, GeneratedResourceDescriptor.class, "GeneratedResourceDescriptor",
				!IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(generatedResourceDescriptorEClass, 0), theEcorePackage.getEString(),
				"resourceFactoryClassName", null, 0, 1, GeneratedResourceDescriptor.class, IS_TRANSIENT, IS_VOLATILE,
				!IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, IS_DERIVED, IS_ORDERED);

		// SerializationOption
		initEClass(serializationOptionEClass, SerializationOption.class, "SerializationOption", !IS_ABSTRACT,
				!IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEReference(ref(serializationOptionEClass, 0), this.getOptionKey(), null, "key", null, 0, 1,
				SerializationOption.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES,
				!IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(serializationOptionEClass, 1), theEcorePackage.getEString(), "value", null, 0, 1,
				SerializationOption.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(serializationOptionEClass, 2), this.getObject(), "valueObject", null, 0, 1,
				SerializationOption.class, IS_TRANSIENT, IS_VOLATILE, !IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				IS_DERIVED, IS_ORDERED);

		// OptionKey
		initEClass(optionKeyEClass, OptionKey.class, "OptionKey", !IS_ABSTRACT, !IS_INTERFACE,
				IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(optionKeyEClass, 0), theEcorePackage.getEString(), "name", null, 0, 1, OptionKey.class,
				!IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(optionKeyEClass, 1), theEcorePackage.getEString(), "literal", null, 0, 1, OptionKey.class,
				!IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(optionKeyEClass, 2), this.getOptionDataType(), "dataType", null, 1, 1, OptionKey.class,
				!IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(optionKeyEClass, 3), theEcorePackage.getEBoolean(), "loadOption", null, 0, 1,
				OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);
		initEAttribute(attr(optionKeyEClass, 4), theEcorePackage.getEBoolean(), "saveOption", null, 0, 1,
				OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE,
				!IS_DERIVED, IS_ORDERED);

		// NamespaceURIFormatter
		initEClass(namespaceURIFormatterEClass, NamespaceURIFormatter.class, "NamespaceURIFormatter", !IS_ABSTRACT,
				!IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(attr(namespaceURIFormatterEClass, 0), theEcorePackage.getEString(), "nsURIFormat", "{0}/{1}/{2}",
				0, 1, NamespaceURIFormatter.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID,
				IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		// Enums
		initEEnum(optionDataTypeEEnum, OptionDataType.class, "OptionDataType");
		addEEnumLiteral(optionDataTypeEEnum, OptionDataType.BOOLEAN);
		addEEnumLiteral(optionDataTypeEEnum, OptionDataType.STRING);
		addEEnumLiteral(optionDataTypeEEnum, OptionDataType.INTEGER);

		initEEnum(loadOptionKeyTypeEEnum, LoadOptionKeyType.class, "LoadOptionKeyType");
		for (LoadOptionKeyType literal : LoadOptionKeyType.VALUES) {
			addEEnumLiteral(loadOptionKeyTypeEEnum, literal);
		}

		initEEnum(saveOptionKeyTypeEEnum, SaveOptionKeyType.class, "SaveOptionKeyType");
		for (SaveOptionKeyType literal : SaveOptionKeyType.VALUES) {
			addEEnumLiteral(saveOptionKeyTypeEEnum, literal);
		}

		initEEnum(ePackageDescriptorTypeEEnum, EPackageDescriptorType.class, "EPackageDescriptorType");
		addEEnumLiteral(ePackageDescriptorTypeEEnum, EPackageDescriptorType.DYNAMIC);
		addEEnumLiteral(ePackageDescriptorTypeEEnum, EPackageDescriptorType.GENERATED);

		initEEnum(resourceTypeEEnum, ResourceType.class, "ResourceType");
		addEEnumLiteral(resourceTypeEEnum, ResourceType.XML);
		addEEnumLiteral(resourceTypeEEnum, ResourceType.XMI);

		// Data types
		initEDataType(objectEDataType, Object.class, "Object", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(patternEDataType, Pattern.class, "Pattern", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(versionIdentifierEDataType, VersionIdentifier.class, "VersionIdentifier", IS_SERIALIZABLE,
				!IS_GENERATED_INSTANCE_CLASS);
		initEDataType(uriEDataType, URI.class, "URI", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(versionedEPackageExceptionEDataType, VersionedEPackageException.class, "VersionedEPackageException",
				IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(modelEvolutionExceptionEDataType, ModelEvolutionException.class, "ModelEvolutionException",
				IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(resourceFactoryDescriptorEDataType, Resource.Factory.Descriptor.class, "ResourceFactoryDescriptor",
				IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(mapEDataType, Map.class, "Map", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(monitorEDataType, Monitor.class, "Monitor", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(ePackageEvolutionFactoryExceptionEDataType,
				com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException.class,
				"EPackageEvolutionFactoryException", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);

		mapEDataType.setInstanceTypeName("java.util.Map<String, Object>");

		// Create resource
		createResource(eNS_URI);
	}

	// -------------------------------------------------------------------------
	// Classifier accessors
	// -------------------------------------------------------------------------
	public EClass getEModelEvolution() {
		return emodelEvolutionEClass;
	}

	public EClass getEModel() {
		return emodelEClass;
	}

	public EClass getEPackageEvolution() {
		return ePackageEvolutionEClass;
	}

	public EClass getVersionedEPackageDescriptor() {
		return versionedEPackageDescriptorEClass;
	}

	public EClass getDynamicEPackageDescriptor() {
		return dynamicEPackageDescriptorEClass;
	}

	public EClass getGeneratedEPackageDescriptor() {
		return generatedEPackageDescriptorEClass;
	}

	public EClass getMigrator() {
		return migratorEClass;
	}

	public EClass getContentHandlerDescriptor() {
		return contentHandlerDescriptorEClass;
	}

	public EClass getFixedContentHandlerDescriptor() {
		return fixedContentHandlerDescriptorEClass;
	}

	public EClass getPatternContentHandlerDescriptor() {
		return patternContentHandlerDescriptorEClass;
	}

	public EClass getResourceDescriptor() {
		return resourceDescriptorEClass;
	}

	public EClass getDynamicResourceDescriptor() {
		return dynamicResourceDescriptorEClass;
	}

	public EClass getGeneratedResourceDescriptor() {
		return generatedResourceDescriptorEClass;
	}

	public EClass getSerializationOption() {
		return serializationOptionEClass;
	}

	public EClass getOptionKey() {
		return optionKeyEClass;
	}

	public EClass getNamespaceURIFormatter() {
		return namespaceURIFormatterEClass;
	}

	public EEnum getOptionDataType() {
		return optionDataTypeEEnum;
	}

	public EEnum getLoadOptionKeyType() {
		return loadOptionKeyTypeEEnum;
	}

	public EEnum getSaveOptionKeyType() {
		return saveOptionKeyTypeEEnum;
	}

	public EEnum getEPackageDescriptorType() {
		return ePackageDescriptorTypeEEnum;
	}

	public EEnum getResourceType() {
		return resourceTypeEEnum;
	}

	public EDataType getObject() {
		return objectEDataType;
	}

	public EDataType getPattern() {
		return patternEDataType;
	}

	public EDataType getVersionIdentifier() {
		return versionIdentifierEDataType;
	}

	public EDataType getURI() {
		return uriEDataType;
	}

	public EDataType getVersionedEPackageException() {
		return versionedEPackageExceptionEDataType;
	}

	public EDataType getModelEvolutionException() {
		return modelEvolutionExceptionEDataType;
	}

	public EDataType getResourceFactoryDescriptor() {
		return resourceFactoryDescriptorEDataType;
	}

	public EDataType getMap() {
		return mapEDataType;
	}

	public EDataType getMonitor() {
		return monitorEDataType;
	}

	public EDataType getEPackageEvolutionFactoryException() {
		return ePackageEvolutionFactoryExceptionEDataType;
	}

	// -------------------------------------------------------------------------
	// Feature accessors used internally for bidirectional-reference wiring.
	// -------------------------------------------------------------------------
	private EReference getEModel_DependentEPackages() {
		return ref(emodelEClass, 1);
	}

	private EReference getEModel_ResourceDescriptor() {
		return ref(emodelEClass, 2);
	}

	private EReference getEModel_Migrator() {
		return ref(emodelEClass, 3);
	}

	private EReference getVersionedEPackageDescriptor_EModel() {
		return ref(versionedEPackageDescriptorEClass, 4);
	}

	private EReference getResourceDescriptor_EModel() {
		return ref(resourceDescriptorEClass, 3);
	}

	private EReference getMigrator_SourceEModel() {
		return ref(migratorEClass, 1);
	}

	public EModelFactory getEModelFactory() {
		return (EModelFactory) getEFactoryInstance();
	}
}
