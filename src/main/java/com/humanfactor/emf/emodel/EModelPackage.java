package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EPackage;

/**
 * The <b>Package</b> for the EModel metamodel. Defines the namespace metadata,
 * classifier and feature identifiers, and the {@link Literals} used for
 * reflective access.
 *
 * <p>
 * Phase&nbsp;1 note: this generated-style package exposes classifier accessors
 * and the integer feature identifiers required for reflective access
 * (eGet/eSet/serialization). Per-feature convenience accessors and the
 * reflective {@code eInvoke} operation infrastructure are intentionally omitted;
 * the metamodel's operations are invoked as plain Java methods, which is how the
 * framework uses them.
 * </p>
 */
public interface EModelPackage extends EPackage {

	String eNAME = "emodel";

	String eNS_URI = "http://humanfactor.com/eModel/1.0.0";

	String eNS_PREFIX = "emodel";

	EModelPackage eINSTANCE = com.humanfactor.emf.emodel.impl.EModelPackageImpl.init();

	// -------------------------------------------------------------------------
	// Classifier IDs
	// -------------------------------------------------------------------------
	int EMODEL_EVOLUTION = 0;
	int EMODEL = 1;
	int EPACKAGE_EVOLUTION = 2;
	int VERSIONED_EPACKAGE_DESCRIPTOR = 3;
	int DYNAMIC_EPACKAGE_DESCRIPTOR = 4;
	int GENERATED_EPACKAGE_DESCRIPTOR = 5;
	int MIGRATOR = 6;
	int CONTENT_HANDLER_DESCRIPTOR = 7;
	int FIXED_CONTENT_HANDLER_DESCRIPTOR = 8;
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR = 9;
	int RESOURCE_DESCRIPTOR = 10;
	int DYNAMIC_RESOURCE_DESCRIPTOR = 11;
	int GENERATED_RESOURCE_DESCRIPTOR = 12;
	int SERIALIZATION_OPTION = 13;
	int OPTION_KEY = 14;
	int NAMESPACE_URI_FORMATTER = 15;
	int OPTION_DATA_TYPE = 16;
	int LOAD_OPTION_KEY_TYPE = 17;
	int SAVE_OPTION_KEY_TYPE = 18;
	int EPACKAGE_DESCRIPTOR_TYPE = 19;
	int RESOURCE_TYPE = 20;
	int OBJECT = 21;
	int PATTERN = 22;
	int VERSION_IDENTIFIER = 23;
	int URI = 24;
	int VERSIONED_EPACKAGE_EXCEPTION = 25;
	int MODEL_EVOLUTION_EXCEPTION = 26;
	int RESOURCE_FACTORY_DESCRIPTOR = 27;
	int MAP = 28;
	int MONITOR = 29;
	int EPACKAGE_EVOLUTION_FACTORY_EXCEPTION = 30;

	// -------------------------------------------------------------------------
	// EModelEvolution
	// -------------------------------------------------------------------------
	int EMODEL_EVOLUTION__NAME = 0;
	int EMODEL_EVOLUTION__MODELS = 1;
	int EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS = 2;
	int EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION = 3;
	int EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS = 4;
	int EMODEL_EVOLUTION__OPTION_KEYS = 5;
	int EMODEL_EVOLUTION__CONTENT_HANDLERS = 6;
	int EMODEL_EVOLUTION_FEATURE_COUNT = 7;

	// -------------------------------------------------------------------------
	// EModel
	// -------------------------------------------------------------------------
	int EMODEL__VERSION_ID = 0;
	int EMODEL__DEPENDENT_EPACKAGES = 1;
	int EMODEL__RESOURCE_DESCRIPTOR = 2;
	int EMODEL__MIGRATOR = 3;
	int EMODEL_FEATURE_COUNT = 4;

	// -------------------------------------------------------------------------
	// EPackageEvolution
	// -------------------------------------------------------------------------
	int EPACKAGE_EVOLUTION__PACKAGE_ID = 0;
	int EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS = 1;
	int EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS = 2;
	int EPACKAGE_EVOLUTION__NS_URI_FORMATTER = 3;
	int EPACKAGE_EVOLUTION_FEATURE_COUNT = 4;

	// -------------------------------------------------------------------------
	// VersionedEPackageDescriptor
	// -------------------------------------------------------------------------
	int VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID = 0;
	int VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI = 1;
	int VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = 2;
	int VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE = 3;
	int VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL = 4;
	int VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME = 5;
	int VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT = 6;

	// -------------------------------------------------------------------------
	// DynamicEPackageDescriptor
	// -------------------------------------------------------------------------
	int DYNAMIC_EPACKAGE_DESCRIPTOR__VERSION_ID = VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID;
	int DYNAMIC_EPACKAGE_DESCRIPTOR__NS_URI = VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI;
	int DYNAMIC_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION;
	int DYNAMIC_EPACKAGE_DESCRIPTOR__EPACKAGE = VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE;
	int DYNAMIC_EPACKAGE_DESCRIPTOR__EMODEL = VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL;
	int DYNAMIC_EPACKAGE_DESCRIPTOR__PROJECT_NAME = VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME;
	int DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 0;
	int DYNAMIC_EPACKAGE_DESCRIPTOR_FEATURE_COUNT = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 1;

	// -------------------------------------------------------------------------
	// GeneratedEPackageDescriptor
	// -------------------------------------------------------------------------
	int GENERATED_EPACKAGE_DESCRIPTOR__VERSION_ID = VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID;
	int GENERATED_EPACKAGE_DESCRIPTOR__NS_URI = VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI;
	int GENERATED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION;
	int GENERATED_EPACKAGE_DESCRIPTOR__EPACKAGE = VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE;
	int GENERATED_EPACKAGE_DESCRIPTOR__EMODEL = VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL;
	int GENERATED_EPACKAGE_DESCRIPTOR__PROJECT_NAME = VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME;
	int GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 0;
	int GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 1;
	int GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 2;
	int GENERATED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 3;

	// -------------------------------------------------------------------------
	// Migrator
	// -------------------------------------------------------------------------
	int MIGRATOR__NEXT_EMODEL = 0;
	int MIGRATOR__SOURCE_EMODEL = 1;
	int MIGRATOR__SOURCE_EMODEL_PACKAGE_URI = 2;
	int MIGRATOR__TARGET_EMODEL_PACKAGE_URI = 3;
	int MIGRATOR_FEATURE_COUNT = 4;

	// -------------------------------------------------------------------------
	// ContentHandlerDescriptor
	// -------------------------------------------------------------------------
	int CONTENT_HANDLER_DESCRIPTOR__ID = 0;
	int CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = 1;
	int CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = 2;
	int CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT = 3;

	// -------------------------------------------------------------------------
	// FixedContentHandlerDescriptor
	// -------------------------------------------------------------------------
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__ID = CONTENT_HANDLER_DESCRIPTOR__ID;
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS;
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE;
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 0;
	int FIXED_CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 1;

	// -------------------------------------------------------------------------
	// PatternContentHandlerDescriptor
	// -------------------------------------------------------------------------
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__ID = CONTENT_HANDLER_DESCRIPTOR__ID;
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS;
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE;
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 0;
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 1;

	// -------------------------------------------------------------------------
	// ResourceDescriptor
	// -------------------------------------------------------------------------
	int RESOURCE_DESCRIPTOR__CONTENT_TYPE = 0;
	int RESOURCE_DESCRIPTOR__EXTENSION = 1;
	int RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = 2;
	int RESOURCE_DESCRIPTOR__EMODEL = 3;
	int RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = 4;
	int RESOURCE_DESCRIPTOR_FEATURE_COUNT = 5;

	// -------------------------------------------------------------------------
	// DynamicResourceDescriptor
	// -------------------------------------------------------------------------
	int DYNAMIC_RESOURCE_DESCRIPTOR__CONTENT_TYPE = RESOURCE_DESCRIPTOR__CONTENT_TYPE;
	int DYNAMIC_RESOURCE_DESCRIPTOR__EXTENSION = RESOURCE_DESCRIPTOR__EXTENSION;
	int DYNAMIC_RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR;
	int DYNAMIC_RESOURCE_DESCRIPTOR__EMODEL = RESOURCE_DESCRIPTOR__EMODEL;
	int DYNAMIC_RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS;
	int DYNAMIC_RESOURCE_DESCRIPTOR__TYPE = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 0;
	int DYNAMIC_RESOURCE_DESCRIPTOR_FEATURE_COUNT = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 1;

	// -------------------------------------------------------------------------
	// GeneratedResourceDescriptor
	// -------------------------------------------------------------------------
	int GENERATED_RESOURCE_DESCRIPTOR__CONTENT_TYPE = RESOURCE_DESCRIPTOR__CONTENT_TYPE;
	int GENERATED_RESOURCE_DESCRIPTOR__EXTENSION = RESOURCE_DESCRIPTOR__EXTENSION;
	int GENERATED_RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR;
	int GENERATED_RESOURCE_DESCRIPTOR__EMODEL = RESOURCE_DESCRIPTOR__EMODEL;
	int GENERATED_RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS;
	int GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 0;
	int GENERATED_RESOURCE_DESCRIPTOR_FEATURE_COUNT = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 1;

	// -------------------------------------------------------------------------
	// SerializationOption
	// -------------------------------------------------------------------------
	int SERIALIZATION_OPTION__KEY = 0;
	int SERIALIZATION_OPTION__VALUE = 1;
	int SERIALIZATION_OPTION__VALUE_OBJECT = 2;
	int SERIALIZATION_OPTION_FEATURE_COUNT = 3;

	// -------------------------------------------------------------------------
	// OptionKey
	// -------------------------------------------------------------------------
	int OPTION_KEY__NAME = 0;
	int OPTION_KEY__LITERAL = 1;
	int OPTION_KEY__DATA_TYPE = 2;
	int OPTION_KEY__LOAD_OPTION = 3;
	int OPTION_KEY__SAVE_OPTION = 4;
	int OPTION_KEY_FEATURE_COUNT = 5;

	// -------------------------------------------------------------------------
	// NamespaceURIFormatter
	// -------------------------------------------------------------------------
	int NAMESPACE_URI_FORMATTER__NS_URI_FORMAT = 0;
	int NAMESPACE_URI_FORMATTER_FEATURE_COUNT = 1;

	// -------------------------------------------------------------------------
	// Classifier accessors
	// -------------------------------------------------------------------------
	EClass getEModelEvolution();

	EClass getEModel();

	EClass getEPackageEvolution();

	EClass getVersionedEPackageDescriptor();

	EClass getDynamicEPackageDescriptor();

	EClass getGeneratedEPackageDescriptor();

	EClass getMigrator();

	EClass getContentHandlerDescriptor();

	EClass getFixedContentHandlerDescriptor();

	EClass getPatternContentHandlerDescriptor();

	EClass getResourceDescriptor();

	EClass getDynamicResourceDescriptor();

	EClass getGeneratedResourceDescriptor();

	EClass getSerializationOption();

	EClass getOptionKey();

	EClass getNamespaceURIFormatter();

	EEnum getOptionDataType();

	EEnum getLoadOptionKeyType();

	EEnum getSaveOptionKeyType();

	EEnum getEPackageDescriptorType();

	EEnum getResourceType();

	EDataType getObject();

	EDataType getPattern();

	EDataType getVersionIdentifier();

	EDataType getURI();

	EDataType getVersionedEPackageException();

	EDataType getModelEvolutionException();

	EDataType getResourceFactoryDescriptor();

	EDataType getMap();

	EDataType getMonitor();

	EDataType getEPackageEvolutionFactoryException();

	EModelFactory getEModelFactory();

	/**
	 * Defines literals for the metamodel's classifiers, for reflective access.
	 */
	interface Literals {
		EClass EMODEL_EVOLUTION = eINSTANCE.getEModelEvolution();
		EClass EMODEL = eINSTANCE.getEModel();
		EClass EPACKAGE_EVOLUTION = eINSTANCE.getEPackageEvolution();
		EClass VERSIONED_EPACKAGE_DESCRIPTOR = eINSTANCE.getVersionedEPackageDescriptor();
		EClass DYNAMIC_EPACKAGE_DESCRIPTOR = eINSTANCE.getDynamicEPackageDescriptor();
		EClass GENERATED_EPACKAGE_DESCRIPTOR = eINSTANCE.getGeneratedEPackageDescriptor();
		EClass MIGRATOR = eINSTANCE.getMigrator();
		EClass CONTENT_HANDLER_DESCRIPTOR = eINSTANCE.getContentHandlerDescriptor();
		EClass FIXED_CONTENT_HANDLER_DESCRIPTOR = eINSTANCE.getFixedContentHandlerDescriptor();
		EClass PATTERN_CONTENT_HANDLER_DESCRIPTOR = eINSTANCE.getPatternContentHandlerDescriptor();
		EClass RESOURCE_DESCRIPTOR = eINSTANCE.getResourceDescriptor();
		EClass DYNAMIC_RESOURCE_DESCRIPTOR = eINSTANCE.getDynamicResourceDescriptor();
		EClass GENERATED_RESOURCE_DESCRIPTOR = eINSTANCE.getGeneratedResourceDescriptor();
		EClass SERIALIZATION_OPTION = eINSTANCE.getSerializationOption();
		EClass OPTION_KEY = eINSTANCE.getOptionKey();
		EClass NAMESPACE_URI_FORMATTER = eINSTANCE.getNamespaceURIFormatter();
		EEnum OPTION_DATA_TYPE = eINSTANCE.getOptionDataType();
		EEnum LOAD_OPTION_KEY_TYPE = eINSTANCE.getLoadOptionKeyType();
		EEnum SAVE_OPTION_KEY_TYPE = eINSTANCE.getSaveOptionKeyType();
		EEnum EPACKAGE_DESCRIPTOR_TYPE = eINSTANCE.getEPackageDescriptorType();
		EEnum RESOURCE_TYPE = eINSTANCE.getResourceType();
		EDataType OBJECT = eINSTANCE.getObject();
		EDataType PATTERN = eINSTANCE.getPattern();
		EDataType VERSION_IDENTIFIER = eINSTANCE.getVersionIdentifier();
		EDataType URI = eINSTANCE.getURI();
		EDataType VERSIONED_EPACKAGE_EXCEPTION = eINSTANCE.getVersionedEPackageException();
		EDataType MODEL_EVOLUTION_EXCEPTION = eINSTANCE.getModelEvolutionException();
		EDataType RESOURCE_FACTORY_DESCRIPTOR = eINSTANCE.getResourceFactoryDescriptor();
		EDataType MAP = eINSTANCE.getMap();
		EDataType MONITOR = eINSTANCE.getMonitor();
		EDataType EPACKAGE_EVOLUTION_FACTORY_EXCEPTION = eINSTANCE.getEPackageEvolutionFactoryException();
	}
}
