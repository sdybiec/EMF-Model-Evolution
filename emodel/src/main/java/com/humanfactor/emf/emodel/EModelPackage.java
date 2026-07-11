/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;

/**
 * <!-- begin-user-doc -->
 * The <b>Package</b> for the model.
 * It contains accessors for the meta objects to represent
 * <ul>
 *   <li>each class,</li>
 *   <li>each feature of each class,</li>
 *   <li>each enum,</li>
 *   <li>and each data type</li>
 * </ul>
 * <!-- end-user-doc -->
 * @see com.humanfactor.emf.emodel.EModelFactory
 * @model kind="package"
 * @generated
 */
public interface EModelPackage extends EPackage {
	/**
	 * The package name.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	String eNAME = "emodel";

	/**
	 * The package namespace URI.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	String eNS_URI = "http://humanfactor.com/eModel/1.0.0";

	/**
	 * The package namespace name.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	String eNS_PREFIX = "emodel";

	/**
	 * The singleton instance of the package.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	EModelPackage eINSTANCE = com.humanfactor.emf.emodel.impl.EModelPackageImpl.init();

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl <em>Evolution</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.EModelEvolutionImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEModelEvolution()
	 * @generated
	 */
	int EMODEL_EVOLUTION = 0;

	/**
	 * The feature id for the '<em><b>Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__NAME = 0;

	/**
	 * The feature id for the '<em><b>Models</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__MODELS = 1;

	/**
	 * The feature id for the '<em><b>Package Evolutions</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS = 2;

	/**
	 * The feature id for the '<em><b>Most Recent EModel Version</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION = 3;

	/**
	 * The feature id for the '<em><b>Resource Descriptors</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS = 4;

	/**
	 * The feature id for the '<em><b>Option Keys</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__OPTION_KEYS = 5;

	/**
	 * The feature id for the '<em><b>Content Handlers</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION__CONTENT_HANDLERS = 6;

	/**
	 * The number of structural features of the '<em>Evolution</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_EVOLUTION_FEATURE_COUNT = 7;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.EModelImpl <em>EModel</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.EModelImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEModel()
	 * @generated
	 */
	int EMODEL = 1;

	/**
	 * The feature id for the '<em><b>Version Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL__VERSION_ID = 0;

	/**
	 * The feature id for the '<em><b>Dependent EPackages</b></em>' reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL__DEPENDENT_EPACKAGES = 1;

	/**
	 * The feature id for the '<em><b>Resource Descriptor</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL__RESOURCE_DESCRIPTOR = 2;

	/**
	 * The feature id for the '<em><b>Migrator</b></em>' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL__MIGRATOR = 3;

	/**
	 * The number of structural features of the '<em>EModel</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EMODEL_FEATURE_COUNT = 4;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl <em>EPackage Evolution</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEPackageEvolution()
	 * @generated
	 */
	int EPACKAGE_EVOLUTION = 2;

	/**
	 * The feature id for the '<em><b>Package Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EPACKAGE_EVOLUTION__PACKAGE_ID = 0;

	/**
	 * The feature id for the '<em><b>Dynamic EPackage Descriptors</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS = 1;

	/**
	 * The feature id for the '<em><b>Generated EPackage Descriptors</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS = 2;

	/**
	 * The feature id for the '<em><b>Ns URI Formatter</b></em>' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EPACKAGE_EVOLUTION__NS_URI_FORMATTER = 3;

	/**
	 * The number of structural features of the '<em>EPackage Evolution</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int EPACKAGE_EVOLUTION_FEATURE_COUNT = 4;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl <em>Versioned EPackage Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getVersionedEPackageDescriptor()
	 * @generated
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR = 3;

	/**
	 * The feature id for the '<em><b>Version Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID = 0;

	/**
	 * The feature id for the '<em><b>Ns URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI = 1;

	/**
	 * The feature id for the '<em><b>Declared Package Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = 2;

	/**
	 * The feature id for the '<em><b>EPackage</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE = 3;

	/**
	 * The feature id for the '<em><b>EModel</b></em>' reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL = 4;

	/**
	 * The feature id for the '<em><b>Project Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME = 5;

	/**
	 * The number of structural features of the '<em>Versioned EPackage Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT = 6;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.DynamicEPackageDescriptorImpl <em>Dynamic EPackage Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.DynamicEPackageDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getDynamicEPackageDescriptor()
	 * @generated
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR = 4;

	/**
	 * The feature id for the '<em><b>Version Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__VERSION_ID = VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID;

	/**
	 * The feature id for the '<em><b>Ns URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__NS_URI = VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI;

	/**
	 * The feature id for the '<em><b>Declared Package Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION;

	/**
	 * The feature id for the '<em><b>EPackage</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__EPACKAGE = VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE;

	/**
	 * The feature id for the '<em><b>EModel</b></em>' reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__EMODEL = VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL;

	/**
	 * The feature id for the '<em><b>Project Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__PROJECT_NAME = VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME;

	/**
	 * The feature id for the '<em><b>Ecore File URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 0;

	/**
	 * The number of structural features of the '<em>Dynamic EPackage Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_EPACKAGE_DESCRIPTOR_FEATURE_COUNT = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 1;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl <em>Generated EPackage Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getGeneratedEPackageDescriptor()
	 * @generated
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR = 5;

	/**
	 * The feature id for the '<em><b>Version Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__VERSION_ID = VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID;

	/**
	 * The feature id for the '<em><b>Ns URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__NS_URI = VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI;

	/**
	 * The feature id for the '<em><b>Declared Package Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION;

	/**
	 * The feature id for the '<em><b>EPackage</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__EPACKAGE = VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE;

	/**
	 * The feature id for the '<em><b>EModel</b></em>' reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__EMODEL = VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL;

	/**
	 * The feature id for the '<em><b>Project Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__PROJECT_NAME = VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME;

	/**
	 * The feature id for the '<em><b>Gen Model URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 0;

	/**
	 * The feature id for the '<em><b>Package Impl Class Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 1;

	/**
	 * The feature id for the '<em><b>Resource Factory Impl Class Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 2;

	/**
	 * The number of structural features of the '<em>Generated EPackage Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT = VERSIONED_EPACKAGE_DESCRIPTOR_FEATURE_COUNT + 3;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.MigratorImpl <em>Migrator</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.MigratorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getMigrator()
	 * @generated
	 */
	int MIGRATOR = 6;

	/**
	 * The feature id for the '<em><b>Next EModel</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int MIGRATOR__NEXT_EMODEL = 0;

	/**
	 * The feature id for the '<em><b>Source EModel</b></em>' container reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int MIGRATOR__SOURCE_EMODEL = 1;

	/**
	 * The feature id for the '<em><b>Source EModel Package URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int MIGRATOR__SOURCE_EMODEL_PACKAGE_URI = 2;

	/**
	 * The feature id for the '<em><b>Target EModel Package URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int MIGRATOR__TARGET_EMODEL_PACKAGE_URI = 3;

	/**
	 * The feature id for the '<em><b>Migrator Class Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int MIGRATOR__MIGRATOR_CLASS_NAME = 4;

	/**
	 * The number of structural features of the '<em>Migrator</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int MIGRATOR_FEATURE_COUNT = 5;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl <em>Content Handler Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getContentHandlerDescriptor()
	 * @generated
	 */
	int CONTENT_HANDLER_DESCRIPTOR = 7;

	/**
	 * The feature id for the '<em><b>Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int CONTENT_HANDLER_DESCRIPTOR__ID = 0;

	/**
	 * The feature id for the '<em><b>Handled File Extensions</b></em>' attribute list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = 1;

	/**
	 * The feature id for the '<em><b>Xml Resource Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = 2;

	/**
	 * The number of structural features of the '<em>Content Handler Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT = 3;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.FixedContentHandlerDescriptorImpl <em>Fixed Content Handler Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.FixedContentHandlerDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getFixedContentHandlerDescriptor()
	 * @generated
	 */
	int FIXED_CONTENT_HANDLER_DESCRIPTOR = 8;

	/**
	 * The feature id for the '<em><b>Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__ID = CONTENT_HANDLER_DESCRIPTOR__ID;

	/**
	 * The feature id for the '<em><b>Handled File Extensions</b></em>' attribute list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS;

	/**
	 * The feature id for the '<em><b>Xml Resource Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE;

	/**
	 * The feature id for the '<em><b>Ns URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 0;

	/**
	 * The number of structural features of the '<em>Fixed Content Handler Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int FIXED_CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 1;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.PatternContentHandlerDescriptorImpl <em>Pattern Content Handler Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.PatternContentHandlerDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getPatternContentHandlerDescriptor()
	 * @generated
	 */
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR = 9;

	/**
	 * The feature id for the '<em><b>Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__ID = CONTENT_HANDLER_DESCRIPTOR__ID;

	/**
	 * The feature id for the '<em><b>Handled File Extensions</b></em>' attribute list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS;

	/**
	 * The feature id for the '<em><b>Xml Resource Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE;

	/**
	 * The feature id for the '<em><b>Ns URI Pattern</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 0;

	/**
	 * The number of structural features of the '<em>Pattern Content Handler Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int PATTERN_CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT = CONTENT_HANDLER_DESCRIPTOR_FEATURE_COUNT + 1;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl <em>Resource Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getResourceDescriptor()
	 * @generated
	 */
	int RESOURCE_DESCRIPTOR = 10;

	/**
	 * The feature id for the '<em><b>Content Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int RESOURCE_DESCRIPTOR__CONTENT_TYPE = 0;

	/**
	 * The feature id for the '<em><b>Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int RESOURCE_DESCRIPTOR__EXTENSION = 1;

	/**
	 * The feature id for the '<em><b>Factory Descriptor</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = 2;

	/**
	 * The feature id for the '<em><b>EModel</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int RESOURCE_DESCRIPTOR__EMODEL = 3;

	/**
	 * The feature id for the '<em><b>Serialization Options</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = 4;

	/**
	 * The number of structural features of the '<em>Resource Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int RESOURCE_DESCRIPTOR_FEATURE_COUNT = 5;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.DynamicResourceDescriptorImpl <em>Dynamic Resource Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.DynamicResourceDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getDynamicResourceDescriptor()
	 * @generated
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR = 11;

	/**
	 * The feature id for the '<em><b>Content Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR__CONTENT_TYPE = RESOURCE_DESCRIPTOR__CONTENT_TYPE;

	/**
	 * The feature id for the '<em><b>Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR__EXTENSION = RESOURCE_DESCRIPTOR__EXTENSION;

	/**
	 * The feature id for the '<em><b>Factory Descriptor</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR;

	/**
	 * The feature id for the '<em><b>EModel</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR__EMODEL = RESOURCE_DESCRIPTOR__EMODEL;

	/**
	 * The feature id for the '<em><b>Serialization Options</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS;

	/**
	 * The feature id for the '<em><b>Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR__TYPE = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 0;

	/**
	 * The number of structural features of the '<em>Dynamic Resource Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int DYNAMIC_RESOURCE_DESCRIPTOR_FEATURE_COUNT = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 1;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.GeneratedResourceDescriptorImpl <em>Generated Resource Descriptor</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.GeneratedResourceDescriptorImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getGeneratedResourceDescriptor()
	 * @generated
	 */
	int GENERATED_RESOURCE_DESCRIPTOR = 12;

	/**
	 * The feature id for the '<em><b>Content Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR__CONTENT_TYPE = RESOURCE_DESCRIPTOR__CONTENT_TYPE;

	/**
	 * The feature id for the '<em><b>Extension</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR__EXTENSION = RESOURCE_DESCRIPTOR__EXTENSION;

	/**
	 * The feature id for the '<em><b>Factory Descriptor</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR;

	/**
	 * The feature id for the '<em><b>EModel</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR__EMODEL = RESOURCE_DESCRIPTOR__EMODEL;

	/**
	 * The feature id for the '<em><b>Serialization Options</b></em>' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS;

	/**
	 * The feature id for the '<em><b>Resource Factory Class Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 0;

	/**
	 * The number of structural features of the '<em>Generated Resource Descriptor</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int GENERATED_RESOURCE_DESCRIPTOR_FEATURE_COUNT = RESOURCE_DESCRIPTOR_FEATURE_COUNT + 1;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.SerializationOptionImpl <em>Serialization Option</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.SerializationOptionImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getSerializationOption()
	 * @generated
	 */
	int SERIALIZATION_OPTION = 13;

	/**
	 * The feature id for the '<em><b>Key</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int SERIALIZATION_OPTION__KEY = 0;

	/**
	 * The feature id for the '<em><b>Value</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int SERIALIZATION_OPTION__VALUE = 1;

	/**
	 * The feature id for the '<em><b>Value Object</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int SERIALIZATION_OPTION__VALUE_OBJECT = 2;

	/**
	 * The number of structural features of the '<em>Serialization Option</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int SERIALIZATION_OPTION_FEATURE_COUNT = 3;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl <em>Option Key</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.OptionKeyImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getOptionKey()
	 * @generated
	 */
	int OPTION_KEY = 14;

	/**
	 * The feature id for the '<em><b>Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int OPTION_KEY__NAME = 0;

	/**
	 * The feature id for the '<em><b>Literal</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int OPTION_KEY__LITERAL = 1;

	/**
	 * The feature id for the '<em><b>Data Type</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int OPTION_KEY__DATA_TYPE = 2;

	/**
	 * The feature id for the '<em><b>Load Option</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int OPTION_KEY__LOAD_OPTION = 3;

	/**
	 * The feature id for the '<em><b>Save Option</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int OPTION_KEY__SAVE_OPTION = 4;

	/**
	 * The number of structural features of the '<em>Option Key</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int OPTION_KEY_FEATURE_COUNT = 5;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.impl.NamespaceURIFormatterImpl <em>Namespace URI Formatter</em>}' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.impl.NamespaceURIFormatterImpl
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getNamespaceURIFormatter()
	 * @generated
	 */
	int NAMESPACE_URI_FORMATTER = 15;

	/**
	 * The feature id for the '<em><b>Ns URI Format</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int NAMESPACE_URI_FORMATTER__NS_URI_FORMAT = 0;

	/**
	 * The number of structural features of the '<em>Namespace URI Formatter</em>' class.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	int NAMESPACE_URI_FORMATTER_FEATURE_COUNT = 1;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.OptionDataType <em>Option Data Type</em>}' enum.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.OptionDataType
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getOptionDataType()
	 * @generated
	 */
	int OPTION_DATA_TYPE = 16;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.LoadOptionKeyType <em>Load Option Key Type</em>}' enum.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.LoadOptionKeyType
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getLoadOptionKeyType()
	 * @generated
	 */
	int LOAD_OPTION_KEY_TYPE = 17;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.SaveOptionKeyType <em>Save Option Key Type</em>}' enum.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.SaveOptionKeyType
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getSaveOptionKeyType()
	 * @generated
	 */
	int SAVE_OPTION_KEY_TYPE = 18;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.EPackageDescriptorType <em>EPackage Descriptor Type</em>}' enum.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.EPackageDescriptorType
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEPackageDescriptorType()
	 * @generated
	 */
	int EPACKAGE_DESCRIPTOR_TYPE = 19;

	/**
	 * The meta object id for the '{@link com.humanfactor.emf.emodel.ResourceType <em>Resource Type</em>}' enum.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.ResourceType
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getResourceType()
	 * @generated
	 */
	int RESOURCE_TYPE = 20;

	/**
	 * The meta object id for the '<em>Object</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see java.lang.Object
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getObject()
	 * @generated
	 */
	int OBJECT = 21;

	/**
	 * The meta object id for the '<em>Pattern</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see java.util.regex.Pattern
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getPattern()
	 * @generated
	 */
	int PATTERN = 22;

	/**
	 * The meta object id for the '<em>Version Identifier</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.upgrade.VersionIdentifier
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getVersionIdentifier()
	 * @generated
	 */
	int VERSION_IDENTIFIER = 23;

	/**
	 * The meta object id for the '<em>URI</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see org.eclipse.emf.common.util.URI
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getURI()
	 * @generated
	 */
	int URI = 24;

	/**
	 * The meta object id for the '<em>Versioned EPackage Exception</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getVersionedEPackageException()
	 * @generated
	 */
	int VERSIONED_EPACKAGE_EXCEPTION = 25;

	/**
	 * The meta object id for the '<em>Model Evolution Exception</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.upgrade.ModelEvolutionException
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getModelEvolutionException()
	 * @generated
	 */
	int MODEL_EVOLUTION_EXCEPTION = 26;

	/**
	 * The meta object id for the '<em>Resource Factory Descriptor</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see org.eclipse.emf.ecore.resource.Resource.Factory.Descriptor
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getResourceFactoryDescriptor()
	 * @generated
	 */
	int RESOURCE_FACTORY_DESCRIPTOR = 27;

	/**
	 * The meta object id for the '<em>Map</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see java.util.Map
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getMap()
	 * @generated
	 */
	int MAP = 28;

	/**
	 * The meta object id for the '<em>Monitor</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see org.eclipse.emf.common.util.Monitor
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getMonitor()
	 * @generated
	 */
	int MONITOR = 29;

	/**
	 * The meta object id for the '<em>EPackage Evolution Factory Exception</em>' data type.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException
	 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEPackageEvolutionFactoryException()
	 * @generated
	 */
	int EPACKAGE_EVOLUTION_FACTORY_EXCEPTION = 30;


	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.EModelEvolution <em>Evolution</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Evolution</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution
	 * @generated
	 */
	EClass getEModelEvolution();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.EModelEvolution#getName <em>Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Name</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getName()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EAttribute getEModelEvolution_Name();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EModelEvolution#getModels <em>Models</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Models</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getModels()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EReference getEModelEvolution_Models();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EModelEvolution#getPackageEvolutions <em>Package Evolutions</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Package Evolutions</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getPackageEvolutions()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EReference getEModelEvolution_PackageEvolutions();

	/**
	 * Returns the meta object for the reference '{@link com.humanfactor.emf.emodel.EModelEvolution#getMostRecentEModelVersion <em>Most Recent EModel Version</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference '<em>Most Recent EModel Version</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getMostRecentEModelVersion()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EReference getEModelEvolution_MostRecentEModelVersion();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EModelEvolution#getResourceDescriptors <em>Resource Descriptors</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Resource Descriptors</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getResourceDescriptors()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EReference getEModelEvolution_ResourceDescriptors();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EModelEvolution#getOptionKeys <em>Option Keys</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Option Keys</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getOptionKeys()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EReference getEModelEvolution_OptionKeys();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EModelEvolution#getContentHandlers <em>Content Handlers</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Content Handlers</em>'.
	 * @see com.humanfactor.emf.emodel.EModelEvolution#getContentHandlers()
	 * @see #getEModelEvolution()
	 * @generated
	 */
	EReference getEModelEvolution_ContentHandlers();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.EModel <em>EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>EModel</em>'.
	 * @see com.humanfactor.emf.emodel.EModel
	 * @generated
	 */
	EClass getEModel();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.EModel#getVersionId <em>Version Id</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Version Id</em>'.
	 * @see com.humanfactor.emf.emodel.EModel#getVersionId()
	 * @see #getEModel()
	 * @generated
	 */
	EAttribute getEModel_VersionId();

	/**
	 * Returns the meta object for the reference list '{@link com.humanfactor.emf.emodel.EModel#getDependentEPackages <em>Dependent EPackages</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference list '<em>Dependent EPackages</em>'.
	 * @see com.humanfactor.emf.emodel.EModel#getDependentEPackages()
	 * @see #getEModel()
	 * @generated
	 */
	EReference getEModel_DependentEPackages();

	/**
	 * Returns the meta object for the reference '{@link com.humanfactor.emf.emodel.EModel#getResourceDescriptor <em>Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference '<em>Resource Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.EModel#getResourceDescriptor()
	 * @see #getEModel()
	 * @generated
	 */
	EReference getEModel_ResourceDescriptor();

	/**
	 * Returns the meta object for the containment reference '{@link com.humanfactor.emf.emodel.EModel#getMigrator <em>Migrator</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference '<em>Migrator</em>'.
	 * @see com.humanfactor.emf.emodel.EModel#getMigrator()
	 * @see #getEModel()
	 * @generated
	 */
	EReference getEModel_Migrator();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.EPackageEvolution <em>EPackage Evolution</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>EPackage Evolution</em>'.
	 * @see com.humanfactor.emf.emodel.EPackageEvolution
	 * @generated
	 */
	EClass getEPackageEvolution();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.EPackageEvolution#getPackageId <em>Package Id</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Package Id</em>'.
	 * @see com.humanfactor.emf.emodel.EPackageEvolution#getPackageId()
	 * @see #getEPackageEvolution()
	 * @generated
	 */
	EAttribute getEPackageEvolution_PackageId();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EPackageEvolution#getDynamicEPackageDescriptors <em>Dynamic EPackage Descriptors</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Dynamic EPackage Descriptors</em>'.
	 * @see com.humanfactor.emf.emodel.EPackageEvolution#getDynamicEPackageDescriptors()
	 * @see #getEPackageEvolution()
	 * @generated
	 */
	EReference getEPackageEvolution_DynamicEPackageDescriptors();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.EPackageEvolution#getGeneratedEPackageDescriptors <em>Generated EPackage Descriptors</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Generated EPackage Descriptors</em>'.
	 * @see com.humanfactor.emf.emodel.EPackageEvolution#getGeneratedEPackageDescriptors()
	 * @see #getEPackageEvolution()
	 * @generated
	 */
	EReference getEPackageEvolution_GeneratedEPackageDescriptors();

	/**
	 * Returns the meta object for the containment reference '{@link com.humanfactor.emf.emodel.EPackageEvolution#getNsURIFormatter <em>Ns URI Formatter</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference '<em>Ns URI Formatter</em>'.
	 * @see com.humanfactor.emf.emodel.EPackageEvolution#getNsURIFormatter()
	 * @see #getEPackageEvolution()
	 * @generated
	 */
	EReference getEPackageEvolution_NsURIFormatter();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor <em>Versioned EPackage Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Versioned EPackage Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor
	 * @generated
	 */
	EClass getVersionedEPackageDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getVersionId <em>Version Id</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Version Id</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getVersionId()
	 * @see #getVersionedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getVersionedEPackageDescriptor_VersionId();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getNsURI <em>Ns URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Ns URI</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getNsURI()
	 * @see #getVersionedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getVersionedEPackageDescriptor_NsURI();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#isDeclaredPackageExtension <em>Declared Package Extension</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Declared Package Extension</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#isDeclaredPackageExtension()
	 * @see #getVersionedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getVersionedEPackageDescriptor_DeclaredPackageExtension();

	/**
	 * Returns the meta object for the reference '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEPackage <em>EPackage</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference '<em>EPackage</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEPackage()
	 * @see #getVersionedEPackageDescriptor()
	 * @generated
	 */
	EReference getVersionedEPackageDescriptor_EPackage();

	/**
	 * Returns the meta object for the reference list '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEModel <em>EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference list '<em>EModel</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEModel()
	 * @see #getVersionedEPackageDescriptor()
	 * @generated
	 */
	EReference getVersionedEPackageDescriptor_EModel();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getProjectName <em>Project Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Project Name</em>'.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getProjectName()
	 * @see #getVersionedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getVersionedEPackageDescriptor_ProjectName();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.DynamicEPackageDescriptor <em>Dynamic EPackage Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Dynamic EPackage Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.DynamicEPackageDescriptor
	 * @generated
	 */
	EClass getDynamicEPackageDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.DynamicEPackageDescriptor#getEcoreFileURI <em>Ecore File URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Ecore File URI</em>'.
	 * @see com.humanfactor.emf.emodel.DynamicEPackageDescriptor#getEcoreFileURI()
	 * @see #getDynamicEPackageDescriptor()
	 * @generated
	 */
	EAttribute getDynamicEPackageDescriptor_EcoreFileURI();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor <em>Generated EPackage Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Generated EPackage Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.GeneratedEPackageDescriptor
	 * @generated
	 */
	EClass getGeneratedEPackageDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getGenModelURI <em>Gen Model URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Gen Model URI</em>'.
	 * @see com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getGenModelURI()
	 * @see #getGeneratedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getGeneratedEPackageDescriptor_GenModelURI();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getPackageImplClassName <em>Package Impl Class Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Package Impl Class Name</em>'.
	 * @see com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getPackageImplClassName()
	 * @see #getGeneratedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getGeneratedEPackageDescriptor_PackageImplClassName();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getResourceFactoryImplClassName <em>Resource Factory Impl Class Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Resource Factory Impl Class Name</em>'.
	 * @see com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getResourceFactoryImplClassName()
	 * @see #getGeneratedEPackageDescriptor()
	 * @generated
	 */
	EAttribute getGeneratedEPackageDescriptor_ResourceFactoryImplClassName();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.Migrator <em>Migrator</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Migrator</em>'.
	 * @see com.humanfactor.emf.emodel.Migrator
	 * @generated
	 */
	EClass getMigrator();

	/**
	 * Returns the meta object for the reference '{@link com.humanfactor.emf.emodel.Migrator#getNextEModel <em>Next EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference '<em>Next EModel</em>'.
	 * @see com.humanfactor.emf.emodel.Migrator#getNextEModel()
	 * @see #getMigrator()
	 * @generated
	 */
	EReference getMigrator_NextEModel();

	/**
	 * Returns the meta object for the container reference '{@link com.humanfactor.emf.emodel.Migrator#getSourceEModel <em>Source EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the container reference '<em>Source EModel</em>'.
	 * @see com.humanfactor.emf.emodel.Migrator#getSourceEModel()
	 * @see #getMigrator()
	 * @generated
	 */
	EReference getMigrator_SourceEModel();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.Migrator#getSourceEModelPackageURI <em>Source EModel Package URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Source EModel Package URI</em>'.
	 * @see com.humanfactor.emf.emodel.Migrator#getSourceEModelPackageURI()
	 * @see #getMigrator()
	 * @generated
	 */
	EAttribute getMigrator_SourceEModelPackageURI();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.Migrator#getTargetEModelPackageURI <em>Target EModel Package URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Target EModel Package URI</em>'.
	 * @see com.humanfactor.emf.emodel.Migrator#getTargetEModelPackageURI()
	 * @see #getMigrator()
	 * @generated
	 */
	EAttribute getMigrator_TargetEModelPackageURI();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.Migrator#getMigratorClassName <em>Migrator Class Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Migrator Class Name</em>'.
	 * @see com.humanfactor.emf.emodel.Migrator#getMigratorClassName()
	 * @see #getMigrator()
	 * @generated
	 */
	EAttribute getMigrator_MigratorClassName();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor <em>Content Handler Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Content Handler Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.ContentHandlerDescriptor
	 * @generated
	 */
	EClass getContentHandlerDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getId <em>Id</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Id</em>'.
	 * @see com.humanfactor.emf.emodel.ContentHandlerDescriptor#getId()
	 * @see #getContentHandlerDescriptor()
	 * @generated
	 */
	EAttribute getContentHandlerDescriptor_Id();

	/**
	 * Returns the meta object for the attribute list '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getHandledFileExtensions <em>Handled File Extensions</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute list '<em>Handled File Extensions</em>'.
	 * @see com.humanfactor.emf.emodel.ContentHandlerDescriptor#getHandledFileExtensions()
	 * @see #getContentHandlerDescriptor()
	 * @generated
	 */
	EAttribute getContentHandlerDescriptor_HandledFileExtensions();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor#getXmlResourceType <em>Xml Resource Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Xml Resource Type</em>'.
	 * @see com.humanfactor.emf.emodel.ContentHandlerDescriptor#getXmlResourceType()
	 * @see #getContentHandlerDescriptor()
	 * @generated
	 */
	EAttribute getContentHandlerDescriptor_XmlResourceType();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.FixedContentHandlerDescriptor <em>Fixed Content Handler Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Fixed Content Handler Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.FixedContentHandlerDescriptor
	 * @generated
	 */
	EClass getFixedContentHandlerDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.FixedContentHandlerDescriptor#getNsURI <em>Ns URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Ns URI</em>'.
	 * @see com.humanfactor.emf.emodel.FixedContentHandlerDescriptor#getNsURI()
	 * @see #getFixedContentHandlerDescriptor()
	 * @generated
	 */
	EAttribute getFixedContentHandlerDescriptor_NsURI();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.PatternContentHandlerDescriptor <em>Pattern Content Handler Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Pattern Content Handler Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.PatternContentHandlerDescriptor
	 * @generated
	 */
	EClass getPatternContentHandlerDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.PatternContentHandlerDescriptor#getNsURIPattern <em>Ns URI Pattern</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Ns URI Pattern</em>'.
	 * @see com.humanfactor.emf.emodel.PatternContentHandlerDescriptor#getNsURIPattern()
	 * @see #getPatternContentHandlerDescriptor()
	 * @generated
	 */
	EAttribute getPatternContentHandlerDescriptor_NsURIPattern();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.ResourceDescriptor <em>Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Resource Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor
	 * @generated
	 */
	EClass getResourceDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getContentType <em>Content Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Content Type</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor#getContentType()
	 * @see #getResourceDescriptor()
	 * @generated
	 */
	EAttribute getResourceDescriptor_ContentType();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getExtension <em>Extension</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Extension</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor#getExtension()
	 * @see #getResourceDescriptor()
	 * @generated
	 */
	EAttribute getResourceDescriptor_Extension();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getFactoryDescriptor <em>Factory Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Factory Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor#getFactoryDescriptor()
	 * @see #getResourceDescriptor()
	 * @generated
	 */
	EAttribute getResourceDescriptor_FactoryDescriptor();

	/**
	 * Returns the meta object for the reference '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getEModel <em>EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference '<em>EModel</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor#getEModel()
	 * @see #getResourceDescriptor()
	 * @generated
	 */
	EReference getResourceDescriptor_EModel();

	/**
	 * Returns the meta object for the containment reference list '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getSerializationOptions <em>Serialization Options</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the containment reference list '<em>Serialization Options</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor#getSerializationOptions()
	 * @see #getResourceDescriptor()
	 * @generated
	 */
	EReference getResourceDescriptor_SerializationOptions();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.DynamicResourceDescriptor <em>Dynamic Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Dynamic Resource Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.DynamicResourceDescriptor
	 * @generated
	 */
	EClass getDynamicResourceDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.DynamicResourceDescriptor#getType <em>Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Type</em>'.
	 * @see com.humanfactor.emf.emodel.DynamicResourceDescriptor#getType()
	 * @see #getDynamicResourceDescriptor()
	 * @generated
	 */
	EAttribute getDynamicResourceDescriptor_Type();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.GeneratedResourceDescriptor <em>Generated Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Generated Resource Descriptor</em>'.
	 * @see com.humanfactor.emf.emodel.GeneratedResourceDescriptor
	 * @generated
	 */
	EClass getGeneratedResourceDescriptor();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.GeneratedResourceDescriptor#getResourceFactoryClassName <em>Resource Factory Class Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Resource Factory Class Name</em>'.
	 * @see com.humanfactor.emf.emodel.GeneratedResourceDescriptor#getResourceFactoryClassName()
	 * @see #getGeneratedResourceDescriptor()
	 * @generated
	 */
	EAttribute getGeneratedResourceDescriptor_ResourceFactoryClassName();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.SerializationOption <em>Serialization Option</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Serialization Option</em>'.
	 * @see com.humanfactor.emf.emodel.SerializationOption
	 * @generated
	 */
	EClass getSerializationOption();

	/**
	 * Returns the meta object for the reference '{@link com.humanfactor.emf.emodel.SerializationOption#getKey <em>Key</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the reference '<em>Key</em>'.
	 * @see com.humanfactor.emf.emodel.SerializationOption#getKey()
	 * @see #getSerializationOption()
	 * @generated
	 */
	EReference getSerializationOption_Key();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.SerializationOption#getValue <em>Value</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Value</em>'.
	 * @see com.humanfactor.emf.emodel.SerializationOption#getValue()
	 * @see #getSerializationOption()
	 * @generated
	 */
	EAttribute getSerializationOption_Value();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.SerializationOption#getValueObject <em>Value Object</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Value Object</em>'.
	 * @see com.humanfactor.emf.emodel.SerializationOption#getValueObject()
	 * @see #getSerializationOption()
	 * @generated
	 */
	EAttribute getSerializationOption_ValueObject();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.OptionKey <em>Option Key</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Option Key</em>'.
	 * @see com.humanfactor.emf.emodel.OptionKey
	 * @generated
	 */
	EClass getOptionKey();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.OptionKey#getName <em>Name</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Name</em>'.
	 * @see com.humanfactor.emf.emodel.OptionKey#getName()
	 * @see #getOptionKey()
	 * @generated
	 */
	EAttribute getOptionKey_Name();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.OptionKey#getLiteral <em>Literal</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Literal</em>'.
	 * @see com.humanfactor.emf.emodel.OptionKey#getLiteral()
	 * @see #getOptionKey()
	 * @generated
	 */
	EAttribute getOptionKey_Literal();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.OptionKey#getDataType <em>Data Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Data Type</em>'.
	 * @see com.humanfactor.emf.emodel.OptionKey#getDataType()
	 * @see #getOptionKey()
	 * @generated
	 */
	EAttribute getOptionKey_DataType();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.OptionKey#isLoadOption <em>Load Option</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Load Option</em>'.
	 * @see com.humanfactor.emf.emodel.OptionKey#isLoadOption()
	 * @see #getOptionKey()
	 * @generated
	 */
	EAttribute getOptionKey_LoadOption();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.OptionKey#isSaveOption <em>Save Option</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Save Option</em>'.
	 * @see com.humanfactor.emf.emodel.OptionKey#isSaveOption()
	 * @see #getOptionKey()
	 * @generated
	 */
	EAttribute getOptionKey_SaveOption();

	/**
	 * Returns the meta object for class '{@link com.humanfactor.emf.emodel.NamespaceURIFormatter <em>Namespace URI Formatter</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for class '<em>Namespace URI Formatter</em>'.
	 * @see com.humanfactor.emf.emodel.NamespaceURIFormatter
	 * @generated
	 */
	EClass getNamespaceURIFormatter();

	/**
	 * Returns the meta object for the attribute '{@link com.humanfactor.emf.emodel.NamespaceURIFormatter#getNsURIFormat <em>Ns URI Format</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for the attribute '<em>Ns URI Format</em>'.
	 * @see com.humanfactor.emf.emodel.NamespaceURIFormatter#getNsURIFormat()
	 * @see #getNamespaceURIFormatter()
	 * @generated
	 */
	EAttribute getNamespaceURIFormatter_NsURIFormat();

	/**
	 * Returns the meta object for enum '{@link com.humanfactor.emf.emodel.OptionDataType <em>Option Data Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for enum '<em>Option Data Type</em>'.
	 * @see com.humanfactor.emf.emodel.OptionDataType
	 * @generated
	 */
	EEnum getOptionDataType();

	/**
	 * Returns the meta object for enum '{@link com.humanfactor.emf.emodel.LoadOptionKeyType <em>Load Option Key Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for enum '<em>Load Option Key Type</em>'.
	 * @see com.humanfactor.emf.emodel.LoadOptionKeyType
	 * @generated
	 */
	EEnum getLoadOptionKeyType();

	/**
	 * Returns the meta object for enum '{@link com.humanfactor.emf.emodel.SaveOptionKeyType <em>Save Option Key Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for enum '<em>Save Option Key Type</em>'.
	 * @see com.humanfactor.emf.emodel.SaveOptionKeyType
	 * @generated
	 */
	EEnum getSaveOptionKeyType();

	/**
	 * Returns the meta object for enum '{@link com.humanfactor.emf.emodel.EPackageDescriptorType <em>EPackage Descriptor Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for enum '<em>EPackage Descriptor Type</em>'.
	 * @see com.humanfactor.emf.emodel.EPackageDescriptorType
	 * @generated
	 */
	EEnum getEPackageDescriptorType();

	/**
	 * Returns the meta object for enum '{@link com.humanfactor.emf.emodel.ResourceType <em>Resource Type</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for enum '<em>Resource Type</em>'.
	 * @see com.humanfactor.emf.emodel.ResourceType
	 * @generated
	 */
	EEnum getResourceType();

	/**
	 * Returns the meta object for data type '{@link java.lang.Object <em>Object</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Object</em>'.
	 * @see java.lang.Object
	 * @model instanceClass="java.lang.Object"
	 * @generated
	 */
	EDataType getObject();

	/**
	 * Returns the meta object for data type '{@link java.util.regex.Pattern <em>Pattern</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Pattern</em>'.
	 * @see java.util.regex.Pattern
	 * @model instanceClass="java.util.regex.Pattern"
	 * @generated
	 */
	EDataType getPattern();

	/**
	 * Returns the meta object for data type '{@link com.humanfactor.emf.upgrade.VersionIdentifier <em>Version Identifier</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Version Identifier</em>'.
	 * @see com.humanfactor.emf.upgrade.VersionIdentifier
	 * @model instanceClass="com.humanfactor.emf.upgrade.VersionIdentifier"
	 * @generated
	 */
	EDataType getVersionIdentifier();

	/**
	 * Returns the meta object for data type '{@link org.eclipse.emf.common.util.URI <em>URI</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>URI</em>'.
	 * @see org.eclipse.emf.common.util.URI
	 * @model instanceClass="org.eclipse.emf.common.util.URI"
	 * @generated
	 */
	EDataType getURI();

	/**
	 * Returns the meta object for data type '{@link com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException <em>Versioned EPackage Exception</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Versioned EPackage Exception</em>'.
	 * @see com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException
	 * @model instanceClass="com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException"
	 * @generated
	 */
	EDataType getVersionedEPackageException();

	/**
	 * Returns the meta object for data type '{@link com.humanfactor.emf.upgrade.ModelEvolutionException <em>Model Evolution Exception</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Model Evolution Exception</em>'.
	 * @see com.humanfactor.emf.upgrade.ModelEvolutionException
	 * @model instanceClass="com.humanfactor.emf.upgrade.ModelEvolutionException"
	 * @generated
	 */
	EDataType getModelEvolutionException();

	/**
	 * Returns the meta object for data type '{@link org.eclipse.emf.ecore.resource.Resource.Factory.Descriptor <em>Resource Factory Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Resource Factory Descriptor</em>'.
	 * @see org.eclipse.emf.ecore.resource.Resource.Factory.Descriptor
	 * @model instanceClass="org.eclipse.emf.ecore.resource.Resource$Factory$Descriptor"
	 * @generated
	 */
	EDataType getResourceFactoryDescriptor();

	/**
	 * Returns the meta object for data type '{@link java.util.Map <em>Map</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Map</em>'.
	 * @see java.util.Map
	 * @model instanceClass="java.util.Map&lt;java.lang.Object, java.lang.Object&gt;"
	 * @generated
	 */
	EDataType getMap();

	/**
	 * Returns the meta object for data type '{@link org.eclipse.emf.common.util.Monitor <em>Monitor</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>Monitor</em>'.
	 * @see org.eclipse.emf.common.util.Monitor
	 * @model instanceClass="org.eclipse.emf.common.util.Monitor"
	 * @generated
	 */
	EDataType getMonitor();

	/**
	 * Returns the meta object for data type '{@link com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException <em>EPackage Evolution Factory Exception</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the meta object for data type '<em>EPackage Evolution Factory Exception</em>'.
	 * @see com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException
	 * @model instanceClass="com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException"
	 * @generated
	 */
	EDataType getEPackageEvolutionFactoryException();

	/**
	 * Returns the factory that creates the instances of the model.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the factory that creates the instances of the model.
	 * @generated
	 */
	EModelFactory getEModelFactory();

	/**
	 * <!-- begin-user-doc -->
	 * Defines literals for the meta objects that represent
	 * <ul>
	 *   <li>each class,</li>
	 *   <li>each feature of each class,</li>
	 *   <li>each enum,</li>
	 *   <li>and each data type</li>
	 * </ul>
	 * <!-- end-user-doc -->
	 * @generated
	 */
	interface Literals {
		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl <em>Evolution</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.EModelEvolutionImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEModelEvolution()
		 * @generated
		 */
		EClass EMODEL_EVOLUTION = eINSTANCE.getEModelEvolution();

		/**
		 * The meta object literal for the '<em><b>Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute EMODEL_EVOLUTION__NAME = eINSTANCE.getEModelEvolution_Name();

		/**
		 * The meta object literal for the '<em><b>Models</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL_EVOLUTION__MODELS = eINSTANCE.getEModelEvolution_Models();

		/**
		 * The meta object literal for the '<em><b>Package Evolutions</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS = eINSTANCE.getEModelEvolution_PackageEvolutions();

		/**
		 * The meta object literal for the '<em><b>Most Recent EModel Version</b></em>' reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION = eINSTANCE.getEModelEvolution_MostRecentEModelVersion();

		/**
		 * The meta object literal for the '<em><b>Resource Descriptors</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS = eINSTANCE.getEModelEvolution_ResourceDescriptors();

		/**
		 * The meta object literal for the '<em><b>Option Keys</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL_EVOLUTION__OPTION_KEYS = eINSTANCE.getEModelEvolution_OptionKeys();

		/**
		 * The meta object literal for the '<em><b>Content Handlers</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL_EVOLUTION__CONTENT_HANDLERS = eINSTANCE.getEModelEvolution_ContentHandlers();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.EModelImpl <em>EModel</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.EModelImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEModel()
		 * @generated
		 */
		EClass EMODEL = eINSTANCE.getEModel();

		/**
		 * The meta object literal for the '<em><b>Version Id</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute EMODEL__VERSION_ID = eINSTANCE.getEModel_VersionId();

		/**
		 * The meta object literal for the '<em><b>Dependent EPackages</b></em>' reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL__DEPENDENT_EPACKAGES = eINSTANCE.getEModel_DependentEPackages();

		/**
		 * The meta object literal for the '<em><b>Resource Descriptor</b></em>' reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL__RESOURCE_DESCRIPTOR = eINSTANCE.getEModel_ResourceDescriptor();

		/**
		 * The meta object literal for the '<em><b>Migrator</b></em>' containment reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EMODEL__MIGRATOR = eINSTANCE.getEModel_Migrator();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl <em>EPackage Evolution</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEPackageEvolution()
		 * @generated
		 */
		EClass EPACKAGE_EVOLUTION = eINSTANCE.getEPackageEvolution();

		/**
		 * The meta object literal for the '<em><b>Package Id</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute EPACKAGE_EVOLUTION__PACKAGE_ID = eINSTANCE.getEPackageEvolution_PackageId();

		/**
		 * The meta object literal for the '<em><b>Dynamic EPackage Descriptors</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS = eINSTANCE.getEPackageEvolution_DynamicEPackageDescriptors();

		/**
		 * The meta object literal for the '<em><b>Generated EPackage Descriptors</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS = eINSTANCE.getEPackageEvolution_GeneratedEPackageDescriptors();

		/**
		 * The meta object literal for the '<em><b>Ns URI Formatter</b></em>' containment reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference EPACKAGE_EVOLUTION__NS_URI_FORMATTER = eINSTANCE.getEPackageEvolution_NsURIFormatter();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl <em>Versioned EPackage Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getVersionedEPackageDescriptor()
		 * @generated
		 */
		EClass VERSIONED_EPACKAGE_DESCRIPTOR = eINSTANCE.getVersionedEPackageDescriptor();

		/**
		 * The meta object literal for the '<em><b>Version Id</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID = eINSTANCE.getVersionedEPackageDescriptor_VersionId();

		/**
		 * The meta object literal for the '<em><b>Ns URI</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI = eINSTANCE.getVersionedEPackageDescriptor_NsURI();

		/**
		 * The meta object literal for the '<em><b>Declared Package Extension</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION = eINSTANCE.getVersionedEPackageDescriptor_DeclaredPackageExtension();

		/**
		 * The meta object literal for the '<em><b>EPackage</b></em>' reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE = eINSTANCE.getVersionedEPackageDescriptor_EPackage();

		/**
		 * The meta object literal for the '<em><b>EModel</b></em>' reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL = eINSTANCE.getVersionedEPackageDescriptor_EModel();

		/**
		 * The meta object literal for the '<em><b>Project Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME = eINSTANCE.getVersionedEPackageDescriptor_ProjectName();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.DynamicEPackageDescriptorImpl <em>Dynamic EPackage Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.DynamicEPackageDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getDynamicEPackageDescriptor()
		 * @generated
		 */
		EClass DYNAMIC_EPACKAGE_DESCRIPTOR = eINSTANCE.getDynamicEPackageDescriptor();

		/**
		 * The meta object literal for the '<em><b>Ecore File URI</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI = eINSTANCE.getDynamicEPackageDescriptor_EcoreFileURI();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl <em>Generated EPackage Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getGeneratedEPackageDescriptor()
		 * @generated
		 */
		EClass GENERATED_EPACKAGE_DESCRIPTOR = eINSTANCE.getGeneratedEPackageDescriptor();

		/**
		 * The meta object literal for the '<em><b>Gen Model URI</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI = eINSTANCE.getGeneratedEPackageDescriptor_GenModelURI();

		/**
		 * The meta object literal for the '<em><b>Package Impl Class Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME = eINSTANCE.getGeneratedEPackageDescriptor_PackageImplClassName();

		/**
		 * The meta object literal for the '<em><b>Resource Factory Impl Class Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME = eINSTANCE.getGeneratedEPackageDescriptor_ResourceFactoryImplClassName();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.MigratorImpl <em>Migrator</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.MigratorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getMigrator()
		 * @generated
		 */
		EClass MIGRATOR = eINSTANCE.getMigrator();

		/**
		 * The meta object literal for the '<em><b>Next EModel</b></em>' reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference MIGRATOR__NEXT_EMODEL = eINSTANCE.getMigrator_NextEModel();

		/**
		 * The meta object literal for the '<em><b>Source EModel</b></em>' container reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference MIGRATOR__SOURCE_EMODEL = eINSTANCE.getMigrator_SourceEModel();

		/**
		 * The meta object literal for the '<em><b>Source EModel Package URI</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute MIGRATOR__SOURCE_EMODEL_PACKAGE_URI = eINSTANCE.getMigrator_SourceEModelPackageURI();

		/**
		 * The meta object literal for the '<em><b>Target EModel Package URI</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute MIGRATOR__TARGET_EMODEL_PACKAGE_URI = eINSTANCE.getMigrator_TargetEModelPackageURI();

		/**
		 * The meta object literal for the '<em><b>Migrator Class Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute MIGRATOR__MIGRATOR_CLASS_NAME = eINSTANCE.getMigrator_MigratorClassName();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl <em>Content Handler Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getContentHandlerDescriptor()
		 * @generated
		 */
		EClass CONTENT_HANDLER_DESCRIPTOR = eINSTANCE.getContentHandlerDescriptor();

		/**
		 * The meta object literal for the '<em><b>Id</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute CONTENT_HANDLER_DESCRIPTOR__ID = eINSTANCE.getContentHandlerDescriptor_Id();

		/**
		 * The meta object literal for the '<em><b>Handled File Extensions</b></em>' attribute list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS = eINSTANCE.getContentHandlerDescriptor_HandledFileExtensions();

		/**
		 * The meta object literal for the '<em><b>Xml Resource Type</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE = eINSTANCE.getContentHandlerDescriptor_XmlResourceType();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.FixedContentHandlerDescriptorImpl <em>Fixed Content Handler Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.FixedContentHandlerDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getFixedContentHandlerDescriptor()
		 * @generated
		 */
		EClass FIXED_CONTENT_HANDLER_DESCRIPTOR = eINSTANCE.getFixedContentHandlerDescriptor();

		/**
		 * The meta object literal for the '<em><b>Ns URI</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI = eINSTANCE.getFixedContentHandlerDescriptor_NsURI();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.PatternContentHandlerDescriptorImpl <em>Pattern Content Handler Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.PatternContentHandlerDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getPatternContentHandlerDescriptor()
		 * @generated
		 */
		EClass PATTERN_CONTENT_HANDLER_DESCRIPTOR = eINSTANCE.getPatternContentHandlerDescriptor();

		/**
		 * The meta object literal for the '<em><b>Ns URI Pattern</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN = eINSTANCE.getPatternContentHandlerDescriptor_NsURIPattern();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl <em>Resource Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getResourceDescriptor()
		 * @generated
		 */
		EClass RESOURCE_DESCRIPTOR = eINSTANCE.getResourceDescriptor();

		/**
		 * The meta object literal for the '<em><b>Content Type</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute RESOURCE_DESCRIPTOR__CONTENT_TYPE = eINSTANCE.getResourceDescriptor_ContentType();

		/**
		 * The meta object literal for the '<em><b>Extension</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute RESOURCE_DESCRIPTOR__EXTENSION = eINSTANCE.getResourceDescriptor_Extension();

		/**
		 * The meta object literal for the '<em><b>Factory Descriptor</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR = eINSTANCE.getResourceDescriptor_FactoryDescriptor();

		/**
		 * The meta object literal for the '<em><b>EModel</b></em>' reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference RESOURCE_DESCRIPTOR__EMODEL = eINSTANCE.getResourceDescriptor_EModel();

		/**
		 * The meta object literal for the '<em><b>Serialization Options</b></em>' containment reference list feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS = eINSTANCE.getResourceDescriptor_SerializationOptions();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.DynamicResourceDescriptorImpl <em>Dynamic Resource Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.DynamicResourceDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getDynamicResourceDescriptor()
		 * @generated
		 */
		EClass DYNAMIC_RESOURCE_DESCRIPTOR = eINSTANCE.getDynamicResourceDescriptor();

		/**
		 * The meta object literal for the '<em><b>Type</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute DYNAMIC_RESOURCE_DESCRIPTOR__TYPE = eINSTANCE.getDynamicResourceDescriptor_Type();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.GeneratedResourceDescriptorImpl <em>Generated Resource Descriptor</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.GeneratedResourceDescriptorImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getGeneratedResourceDescriptor()
		 * @generated
		 */
		EClass GENERATED_RESOURCE_DESCRIPTOR = eINSTANCE.getGeneratedResourceDescriptor();

		/**
		 * The meta object literal for the '<em><b>Resource Factory Class Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME = eINSTANCE.getGeneratedResourceDescriptor_ResourceFactoryClassName();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.SerializationOptionImpl <em>Serialization Option</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.SerializationOptionImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getSerializationOption()
		 * @generated
		 */
		EClass SERIALIZATION_OPTION = eINSTANCE.getSerializationOption();

		/**
		 * The meta object literal for the '<em><b>Key</b></em>' reference feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EReference SERIALIZATION_OPTION__KEY = eINSTANCE.getSerializationOption_Key();

		/**
		 * The meta object literal for the '<em><b>Value</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute SERIALIZATION_OPTION__VALUE = eINSTANCE.getSerializationOption_Value();

		/**
		 * The meta object literal for the '<em><b>Value Object</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute SERIALIZATION_OPTION__VALUE_OBJECT = eINSTANCE.getSerializationOption_ValueObject();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl <em>Option Key</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.OptionKeyImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getOptionKey()
		 * @generated
		 */
		EClass OPTION_KEY = eINSTANCE.getOptionKey();

		/**
		 * The meta object literal for the '<em><b>Name</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute OPTION_KEY__NAME = eINSTANCE.getOptionKey_Name();

		/**
		 * The meta object literal for the '<em><b>Literal</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute OPTION_KEY__LITERAL = eINSTANCE.getOptionKey_Literal();

		/**
		 * The meta object literal for the '<em><b>Data Type</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute OPTION_KEY__DATA_TYPE = eINSTANCE.getOptionKey_DataType();

		/**
		 * The meta object literal for the '<em><b>Load Option</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute OPTION_KEY__LOAD_OPTION = eINSTANCE.getOptionKey_LoadOption();

		/**
		 * The meta object literal for the '<em><b>Save Option</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute OPTION_KEY__SAVE_OPTION = eINSTANCE.getOptionKey_SaveOption();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.impl.NamespaceURIFormatterImpl <em>Namespace URI Formatter</em>}' class.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.impl.NamespaceURIFormatterImpl
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getNamespaceURIFormatter()
		 * @generated
		 */
		EClass NAMESPACE_URI_FORMATTER = eINSTANCE.getNamespaceURIFormatter();

		/**
		 * The meta object literal for the '<em><b>Ns URI Format</b></em>' attribute feature.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @generated
		 */
		EAttribute NAMESPACE_URI_FORMATTER__NS_URI_FORMAT = eINSTANCE.getNamespaceURIFormatter_NsURIFormat();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.OptionDataType <em>Option Data Type</em>}' enum.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.OptionDataType
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getOptionDataType()
		 * @generated
		 */
		EEnum OPTION_DATA_TYPE = eINSTANCE.getOptionDataType();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.LoadOptionKeyType <em>Load Option Key Type</em>}' enum.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.LoadOptionKeyType
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getLoadOptionKeyType()
		 * @generated
		 */
		EEnum LOAD_OPTION_KEY_TYPE = eINSTANCE.getLoadOptionKeyType();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.SaveOptionKeyType <em>Save Option Key Type</em>}' enum.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.SaveOptionKeyType
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getSaveOptionKeyType()
		 * @generated
		 */
		EEnum SAVE_OPTION_KEY_TYPE = eINSTANCE.getSaveOptionKeyType();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.EPackageDescriptorType <em>EPackage Descriptor Type</em>}' enum.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.EPackageDescriptorType
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEPackageDescriptorType()
		 * @generated
		 */
		EEnum EPACKAGE_DESCRIPTOR_TYPE = eINSTANCE.getEPackageDescriptorType();

		/**
		 * The meta object literal for the '{@link com.humanfactor.emf.emodel.ResourceType <em>Resource Type</em>}' enum.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.ResourceType
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getResourceType()
		 * @generated
		 */
		EEnum RESOURCE_TYPE = eINSTANCE.getResourceType();

		/**
		 * The meta object literal for the '<em>Object</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see java.lang.Object
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getObject()
		 * @generated
		 */
		EDataType OBJECT = eINSTANCE.getObject();

		/**
		 * The meta object literal for the '<em>Pattern</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see java.util.regex.Pattern
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getPattern()
		 * @generated
		 */
		EDataType PATTERN = eINSTANCE.getPattern();

		/**
		 * The meta object literal for the '<em>Version Identifier</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.upgrade.VersionIdentifier
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getVersionIdentifier()
		 * @generated
		 */
		EDataType VERSION_IDENTIFIER = eINSTANCE.getVersionIdentifier();

		/**
		 * The meta object literal for the '<em>URI</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see org.eclipse.emf.common.util.URI
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getURI()
		 * @generated
		 */
		EDataType URI = eINSTANCE.getURI();

		/**
		 * The meta object literal for the '<em>Versioned EPackage Exception</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getVersionedEPackageException()
		 * @generated
		 */
		EDataType VERSIONED_EPACKAGE_EXCEPTION = eINSTANCE.getVersionedEPackageException();

		/**
		 * The meta object literal for the '<em>Model Evolution Exception</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.upgrade.ModelEvolutionException
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getModelEvolutionException()
		 * @generated
		 */
		EDataType MODEL_EVOLUTION_EXCEPTION = eINSTANCE.getModelEvolutionException();

		/**
		 * The meta object literal for the '<em>Resource Factory Descriptor</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see org.eclipse.emf.ecore.resource.Resource.Factory.Descriptor
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getResourceFactoryDescriptor()
		 * @generated
		 */
		EDataType RESOURCE_FACTORY_DESCRIPTOR = eINSTANCE.getResourceFactoryDescriptor();

		/**
		 * The meta object literal for the '<em>Map</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see java.util.Map
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getMap()
		 * @generated
		 */
		EDataType MAP = eINSTANCE.getMap();

		/**
		 * The meta object literal for the '<em>Monitor</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see org.eclipse.emf.common.util.Monitor
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getMonitor()
		 * @generated
		 */
		EDataType MONITOR = eINSTANCE.getMonitor();

		/**
		 * The meta object literal for the '<em>EPackage Evolution Factory Exception</em>' data type.
		 * <!-- begin-user-doc -->
		 * <!-- end-user-doc -->
		 * @see com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException
		 * @see com.humanfactor.emf.emodel.impl.EModelPackageImpl#getEPackageEvolutionFactoryException()
		 * @generated
		 */
		EDataType EPACKAGE_EVOLUTION_FACTORY_EXCEPTION = eINSTANCE.getEPackageEvolutionFactoryException();

	}

} //EModelPackage
