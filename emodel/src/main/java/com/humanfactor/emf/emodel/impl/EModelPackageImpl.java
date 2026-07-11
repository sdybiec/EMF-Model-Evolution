/**
 */
package com.humanfactor.emf.emodel.impl;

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

import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;

import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

import java.util.Map;

import java.util.regex.Pattern;

import org.eclipse.emf.common.util.Monitor;

import org.eclipse.emf.ecore.EAttribute;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EEnum;
import org.eclipse.emf.ecore.EOperation;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.EReference;
import org.eclipse.emf.ecore.EcorePackage;

import org.eclipse.emf.ecore.impl.EPackageImpl;

import org.eclipse.emf.ecore.resource.Resource;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model <b>Package</b>.
 * <!-- end-user-doc -->
 * @generated
 */
public class EModelPackageImpl extends EPackageImpl implements EModelPackage {
	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass eModelEvolutionEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass eModelEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass ePackageEvolutionEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass versionedEPackageDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass dynamicEPackageDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass generatedEPackageDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass migratorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass contentHandlerDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass fixedContentHandlerDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass patternContentHandlerDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass resourceDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass dynamicResourceDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass generatedResourceDescriptorEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass serializationOptionEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass optionKeyEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EClass namespaceURIFormatterEClass = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EEnum optionDataTypeEEnum = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EEnum loadOptionKeyTypeEEnum = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EEnum saveOptionKeyTypeEEnum = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EEnum ePackageDescriptorTypeEEnum = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EEnum resourceTypeEEnum = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType objectEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType patternEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType versionIdentifierEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType uriEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType versionedEPackageExceptionEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType modelEvolutionExceptionEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType resourceFactoryDescriptorEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType mapEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType monitorEDataType = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private EDataType ePackageEvolutionFactoryExceptionEDataType = null;

	/**
	 * Creates an instance of the model <b>Package</b>, registered with
	 * {@link org.eclipse.emf.ecore.EPackage.Registry EPackage.Registry} by the package
	 * package URI value.
	 * <p>Note: the correct way to create the package is via the static
	 * factory method {@link #init init()}, which also performs
	 * initialization of the package, or returns the registered package,
	 * if one already exists.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see org.eclipse.emf.ecore.EPackage.Registry
	 * @see com.humanfactor.emf.emodel.EModelPackage#eNS_URI
	 * @see #init()
	 * @generated
	 */
	private EModelPackageImpl() {
		super(eNS_URI, EModelFactory.eINSTANCE);
	}
	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private static boolean isInited = false;

	/**
	 * Creates, registers, and initializes the <b>Package</b> for this model, and for any others upon which it depends.
	 *
	 * <p>This method is used to initialize {@link EModelPackage#eINSTANCE} when that field is accessed.
	 * Clients should not invoke it directly. Instead, they should simply access that field to obtain the package.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #eNS_URI
	 * @see #createPackageContents()
	 * @see #initializePackageContents()
	 * @generated
	 */
	public static EModelPackage init() {
		if (isInited) return (EModelPackage)EPackage.Registry.INSTANCE.getEPackage(EModelPackage.eNS_URI);

		// Obtain or create and register package
		Object registeredEModelPackage = EPackage.Registry.INSTANCE.get(eNS_URI);
		EModelPackageImpl theEModelPackage = registeredEModelPackage instanceof EModelPackageImpl ? (EModelPackageImpl)registeredEModelPackage : new EModelPackageImpl();

		isInited = true;

		// Initialize simple dependencies
		EcorePackage.eINSTANCE.eClass();

		// Create package meta-data objects
		theEModelPackage.createPackageContents();

		// Initialize created meta-data
		theEModelPackage.initializePackageContents();

		// Mark meta-data to indicate it can't be changed
		theEModelPackage.freeze();

		// Update the registry and return the package
		EPackage.Registry.INSTANCE.put(EModelPackage.eNS_URI, theEModelPackage);
		return theEModelPackage;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getEModelEvolution() {
		return eModelEvolutionEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getEModelEvolution_Name() {
		return (EAttribute)eModelEvolutionEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModelEvolution_Models() {
		return (EReference)eModelEvolutionEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModelEvolution_PackageEvolutions() {
		return (EReference)eModelEvolutionEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModelEvolution_MostRecentEModelVersion() {
		return (EReference)eModelEvolutionEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModelEvolution_ResourceDescriptors() {
		return (EReference)eModelEvolutionEClass.getEStructuralFeatures().get(4);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModelEvolution_OptionKeys() {
		return (EReference)eModelEvolutionEClass.getEStructuralFeatures().get(5);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModelEvolution_ContentHandlers() {
		return (EReference)eModelEvolutionEClass.getEStructuralFeatures().get(6);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getEModel() {
		return eModelEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getEModel_VersionId() {
		return (EAttribute)eModelEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModel_DependentEPackages() {
		return (EReference)eModelEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModel_ResourceDescriptor() {
		return (EReference)eModelEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEModel_Migrator() {
		return (EReference)eModelEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getEPackageEvolution() {
		return ePackageEvolutionEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getEPackageEvolution_PackageId() {
		return (EAttribute)ePackageEvolutionEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEPackageEvolution_DynamicEPackageDescriptors() {
		return (EReference)ePackageEvolutionEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEPackageEvolution_GeneratedEPackageDescriptors() {
		return (EReference)ePackageEvolutionEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getEPackageEvolution_NsURIFormatter() {
		return (EReference)ePackageEvolutionEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getVersionedEPackageDescriptor() {
		return versionedEPackageDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getVersionedEPackageDescriptor_VersionId() {
		return (EAttribute)versionedEPackageDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getVersionedEPackageDescriptor_NsURI() {
		return (EAttribute)versionedEPackageDescriptorEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getVersionedEPackageDescriptor_DeclaredPackageExtension() {
		return (EAttribute)versionedEPackageDescriptorEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getVersionedEPackageDescriptor_EPackage() {
		return (EReference)versionedEPackageDescriptorEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getVersionedEPackageDescriptor_EModel() {
		return (EReference)versionedEPackageDescriptorEClass.getEStructuralFeatures().get(4);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getVersionedEPackageDescriptor_ProjectName() {
		return (EAttribute)versionedEPackageDescriptorEClass.getEStructuralFeatures().get(5);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getDynamicEPackageDescriptor() {
		return dynamicEPackageDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getDynamicEPackageDescriptor_EcoreFileURI() {
		return (EAttribute)dynamicEPackageDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getGeneratedEPackageDescriptor() {
		return generatedEPackageDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getGeneratedEPackageDescriptor_GenModelURI() {
		return (EAttribute)generatedEPackageDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getGeneratedEPackageDescriptor_PackageImplClassName() {
		return (EAttribute)generatedEPackageDescriptorEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getGeneratedEPackageDescriptor_ResourceFactoryImplClassName() {
		return (EAttribute)generatedEPackageDescriptorEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getMigrator() {
		return migratorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getMigrator_NextEModel() {
		return (EReference)migratorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getMigrator_SourceEModel() {
		return (EReference)migratorEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getMigrator_SourceEModelPackageURI() {
		return (EAttribute)migratorEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getMigrator_TargetEModelPackageURI() {
		return (EAttribute)migratorEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getMigrator_MigratorClassName() {
		return (EAttribute)migratorEClass.getEStructuralFeatures().get(4);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getContentHandlerDescriptor() {
		return contentHandlerDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getContentHandlerDescriptor_Id() {
		return (EAttribute)contentHandlerDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getContentHandlerDescriptor_HandledFileExtensions() {
		return (EAttribute)contentHandlerDescriptorEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getContentHandlerDescriptor_XmlResourceType() {
		return (EAttribute)contentHandlerDescriptorEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getFixedContentHandlerDescriptor() {
		return fixedContentHandlerDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getFixedContentHandlerDescriptor_NsURI() {
		return (EAttribute)fixedContentHandlerDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getPatternContentHandlerDescriptor() {
		return patternContentHandlerDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getPatternContentHandlerDescriptor_NsURIPattern() {
		return (EAttribute)patternContentHandlerDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getResourceDescriptor() {
		return resourceDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getResourceDescriptor_ContentType() {
		return (EAttribute)resourceDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getResourceDescriptor_Extension() {
		return (EAttribute)resourceDescriptorEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getResourceDescriptor_FactoryDescriptor() {
		return (EAttribute)resourceDescriptorEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getResourceDescriptor_EModel() {
		return (EReference)resourceDescriptorEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getResourceDescriptor_SerializationOptions() {
		return (EReference)resourceDescriptorEClass.getEStructuralFeatures().get(4);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getDynamicResourceDescriptor() {
		return dynamicResourceDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getDynamicResourceDescriptor_Type() {
		return (EAttribute)dynamicResourceDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getGeneratedResourceDescriptor() {
		return generatedResourceDescriptorEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getGeneratedResourceDescriptor_ResourceFactoryClassName() {
		return (EAttribute)generatedResourceDescriptorEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getSerializationOption() {
		return serializationOptionEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EReference getSerializationOption_Key() {
		return (EReference)serializationOptionEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getSerializationOption_Value() {
		return (EAttribute)serializationOptionEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getSerializationOption_ValueObject() {
		return (EAttribute)serializationOptionEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getOptionKey() {
		return optionKeyEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getOptionKey_Name() {
		return (EAttribute)optionKeyEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getOptionKey_Literal() {
		return (EAttribute)optionKeyEClass.getEStructuralFeatures().get(1);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getOptionKey_DataType() {
		return (EAttribute)optionKeyEClass.getEStructuralFeatures().get(2);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getOptionKey_LoadOption() {
		return (EAttribute)optionKeyEClass.getEStructuralFeatures().get(3);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getOptionKey_SaveOption() {
		return (EAttribute)optionKeyEClass.getEStructuralFeatures().get(4);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EClass getNamespaceURIFormatter() {
		return namespaceURIFormatterEClass;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EAttribute getNamespaceURIFormatter_NsURIFormat() {
		return (EAttribute)namespaceURIFormatterEClass.getEStructuralFeatures().get(0);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EEnum getOptionDataType() {
		return optionDataTypeEEnum;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EEnum getLoadOptionKeyType() {
		return loadOptionKeyTypeEEnum;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EEnum getSaveOptionKeyType() {
		return saveOptionKeyTypeEEnum;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EEnum getEPackageDescriptorType() {
		return ePackageDescriptorTypeEEnum;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EEnum getResourceType() {
		return resourceTypeEEnum;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getObject() {
		return objectEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getPattern() {
		return patternEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getVersionIdentifier() {
		return versionIdentifierEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getURI() {
		return uriEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getVersionedEPackageException() {
		return versionedEPackageExceptionEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getModelEvolutionException() {
		return modelEvolutionExceptionEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getResourceFactoryDescriptor() {
		return resourceFactoryDescriptorEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getMap() {
		return mapEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getMonitor() {
		return monitorEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EDataType getEPackageEvolutionFactoryException() {
		return ePackageEvolutionFactoryExceptionEDataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModelFactory getEModelFactory() {
		return (EModelFactory)getEFactoryInstance();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private boolean isCreated = false;

	/**
	 * Creates the meta-model objects for the package.  This method is
	 * guarded to have no affect on any invocation but its first.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void createPackageContents() {
		if (isCreated) return;
		isCreated = true;

		// Create classes and their features
		eModelEvolutionEClass = createEClass(EMODEL_EVOLUTION);
		createEAttribute(eModelEvolutionEClass, EMODEL_EVOLUTION__NAME);
		createEReference(eModelEvolutionEClass, EMODEL_EVOLUTION__MODELS);
		createEReference(eModelEvolutionEClass, EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS);
		createEReference(eModelEvolutionEClass, EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION);
		createEReference(eModelEvolutionEClass, EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS);
		createEReference(eModelEvolutionEClass, EMODEL_EVOLUTION__OPTION_KEYS);
		createEReference(eModelEvolutionEClass, EMODEL_EVOLUTION__CONTENT_HANDLERS);

		eModelEClass = createEClass(EMODEL);
		createEAttribute(eModelEClass, EMODEL__VERSION_ID);
		createEReference(eModelEClass, EMODEL__DEPENDENT_EPACKAGES);
		createEReference(eModelEClass, EMODEL__RESOURCE_DESCRIPTOR);
		createEReference(eModelEClass, EMODEL__MIGRATOR);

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
		createEAttribute(generatedEPackageDescriptorEClass, GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME);

		migratorEClass = createEClass(MIGRATOR);
		createEReference(migratorEClass, MIGRATOR__NEXT_EMODEL);
		createEReference(migratorEClass, MIGRATOR__SOURCE_EMODEL);
		createEAttribute(migratorEClass, MIGRATOR__SOURCE_EMODEL_PACKAGE_URI);
		createEAttribute(migratorEClass, MIGRATOR__TARGET_EMODEL_PACKAGE_URI);
		createEAttribute(migratorEClass, MIGRATOR__MIGRATOR_CLASS_NAME);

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

		// Create enums
		optionDataTypeEEnum = createEEnum(OPTION_DATA_TYPE);
		loadOptionKeyTypeEEnum = createEEnum(LOAD_OPTION_KEY_TYPE);
		saveOptionKeyTypeEEnum = createEEnum(SAVE_OPTION_KEY_TYPE);
		ePackageDescriptorTypeEEnum = createEEnum(EPACKAGE_DESCRIPTOR_TYPE);
		resourceTypeEEnum = createEEnum(RESOURCE_TYPE);

		// Create data types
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private boolean isInitialized = false;

	/**
	 * Complete the initialization of the package and its meta-model.  This
	 * method is guarded to have no affect on any invocation but its first.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void initializePackageContents() {
		if (isInitialized) return;
		isInitialized = true;

		// Initialize package
		setName(eNAME);
		setNsPrefix(eNS_PREFIX);
		setNsURI(eNS_URI);

		// Create type parameters

		// Set bounds for type parameters

		// Add supertypes to classes
		dynamicEPackageDescriptorEClass.getESuperTypes().add(this.getVersionedEPackageDescriptor());
		generatedEPackageDescriptorEClass.getESuperTypes().add(this.getVersionedEPackageDescriptor());
		fixedContentHandlerDescriptorEClass.getESuperTypes().add(this.getContentHandlerDescriptor());
		patternContentHandlerDescriptorEClass.getESuperTypes().add(this.getContentHandlerDescriptor());
		dynamicResourceDescriptorEClass.getESuperTypes().add(this.getResourceDescriptor());
		generatedResourceDescriptorEClass.getESuperTypes().add(this.getResourceDescriptor());

		// Initialize classes and features; add operations and parameters
		initEClass(eModelEvolutionEClass, EModelEvolution.class, "EModelEvolution", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getEModelEvolution_Name(), ecorePackage.getEString(), "name", null, 0, 1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModelEvolution_Models(), this.getEModel(), null, "models", null, 1, -1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModelEvolution_PackageEvolutions(), this.getEPackageEvolution(), null, "packageEvolutions", null, 1, -1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModelEvolution_MostRecentEModelVersion(), this.getEModel(), null, "mostRecentEModelVersion", null, 0, 1, EModelEvolution.class, IS_TRANSIENT, IS_VOLATILE, !IS_CHANGEABLE, !IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, IS_DERIVED, IS_ORDERED);
		initEReference(getEModelEvolution_ResourceDescriptors(), this.getResourceDescriptor(), null, "resourceDescriptors", null, 0, -1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModelEvolution_OptionKeys(), this.getOptionKey(), null, "optionKeys", null, 0, -1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModelEvolution_ContentHandlers(), this.getContentHandlerDescriptor(), null, "contentHandlers", null, 0, -1, EModelEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		EOperation op = addEOperation(eModelEvolutionEClass, this.getVersionedEPackageDescriptor(), "findEPackageDescriptor", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, ecorePackage.getEString(), "packageId", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getVersionIdentifier(), "versionId", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getEPackageDescriptorType(), "ePackageDescriptorType", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getVersionedEPackageException());

		op = addEOperation(eModelEvolutionEClass, this.getEModel(), "findEModel", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getVersionIdentifier(), "versionId", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getModelEvolutionException());

		op = addEOperation(eModelEvolutionEClass, this.getEModel(), "findEModel", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, ecorePackage.getEString(), "contentType", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getModelEvolutionException());

		initEClass(eModelEClass, EModel.class, "EModel", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getEModel_VersionId(), this.getVersionIdentifier(), "versionId", null, 0, 1, EModel.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModel_DependentEPackages(), this.getVersionedEPackageDescriptor(), this.getVersionedEPackageDescriptor_EModel(), "dependentEPackages", null, 0, -1, EModel.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModel_ResourceDescriptor(), this.getResourceDescriptor(), this.getResourceDescriptor_EModel(), "resourceDescriptor", null, 0, 1, EModel.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEModel_Migrator(), this.getMigrator(), this.getMigrator_SourceEModel(), "migrator", null, 0, 1, EModel.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		addEOperation(eModelEClass, this.getVersionedEPackageDescriptor(), "getRootEPackage", 0, 1, IS_UNIQUE, IS_ORDERED);

		addEOperation(eModelEClass, this.getMap(), "getLoadOptions", 0, 1, IS_UNIQUE, IS_ORDERED);

		initEClass(ePackageEvolutionEClass, EPackageEvolution.class, "EPackageEvolution", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getEPackageEvolution_PackageId(), ecorePackage.getEString(), "packageId", null, 0, 1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEPackageEvolution_DynamicEPackageDescriptors(), this.getDynamicEPackageDescriptor(), null, "dynamicEPackageDescriptors", null, 0, -1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEPackageEvolution_GeneratedEPackageDescriptors(), this.getGeneratedEPackageDescriptor(), null, "generatedEPackageDescriptors", null, 0, -1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getEPackageEvolution_NsURIFormatter(), this.getNamespaceURIFormatter(), null, "nsURIFormatter", null, 0, 1, EPackageEvolution.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		op = addEOperation(ePackageEvolutionEClass, this.getVersionedEPackageDescriptor(), "findEPackageDescriptor", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getVersionIdentifier(), "versionId", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getEPackageDescriptorType(), "ePackageDescriptorType", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getVersionedEPackageException());

		initEClass(versionedEPackageDescriptorEClass, VersionedEPackageDescriptor.class, "VersionedEPackageDescriptor", IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getVersionedEPackageDescriptor_VersionId(), this.getVersionIdentifier(), "versionId", null, 0, 1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getVersionedEPackageDescriptor_NsURI(), ecorePackage.getEString(), "nsURI", null, 0, 1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getVersionedEPackageDescriptor_DeclaredPackageExtension(), ecorePackage.getEBoolean(), "declaredPackageExtension", "false", 0, 1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getVersionedEPackageDescriptor_EPackage(), ecorePackage.getEPackage(), null, "ePackage", null, 1, 1, VersionedEPackageDescriptor.class, IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getVersionedEPackageDescriptor_EModel(), this.getEModel(), this.getEModel_DependentEPackages(), "eModel", null, 0, -1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getVersionedEPackageDescriptor_ProjectName(), ecorePackage.getEString(), "projectName", null, 0, 1, VersionedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		op = addEOperation(versionedEPackageDescriptorEClass, ecorePackage.getEPackage(), "loadEPackage", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getVersionedEPackageException());

		initEClass(dynamicEPackageDescriptorEClass, DynamicEPackageDescriptor.class, "DynamicEPackageDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getDynamicEPackageDescriptor_EcoreFileURI(), this.getURI(), "ecoreFileURI", null, 0, 1, DynamicEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(generatedEPackageDescriptorEClass, GeneratedEPackageDescriptor.class, "GeneratedEPackageDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getGeneratedEPackageDescriptor_GenModelURI(), this.getURI(), "genModelURI", null, 0, 1, GeneratedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getGeneratedEPackageDescriptor_PackageImplClassName(), ecorePackage.getEString(), "packageImplClassName", null, 0, 1, GeneratedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, IS_DERIVED, IS_ORDERED);
		initEAttribute(getGeneratedEPackageDescriptor_ResourceFactoryImplClassName(), ecorePackage.getEString(), "resourceFactoryImplClassName", null, 0, 1, GeneratedEPackageDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(migratorEClass, Migrator.class, "Migrator", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEReference(getMigrator_NextEModel(), this.getEModel(), null, "nextEModel", null, 0, 1, Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getMigrator_SourceEModel(), this.getEModel(), this.getEModel_Migrator(), "sourceEModel", null, 0, 1, Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getMigrator_SourceEModelPackageURI(), ecorePackage.getEString(), "sourceEModelPackageURI", null, 0, 1, Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getMigrator_TargetEModelPackageURI(), ecorePackage.getEString(), "targetEModelPackageURI", null, 0, 1, Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getMigrator_MigratorClassName(), ecorePackage.getEString(), "migratorClassName", null, 0, 1, Migrator.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		op = addEOperation(migratorEClass, ecorePackage.getEObject(), "migrate", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, ecorePackage.getEObject(), "sourceEObject", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getMonitor(), "monitor", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getModelEvolutionException());

		initEClass(contentHandlerDescriptorEClass, ContentHandlerDescriptor.class, "ContentHandlerDescriptor", IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getContentHandlerDescriptor_Id(), ecorePackage.getEString(), "id", null, 0, 1, ContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getContentHandlerDescriptor_HandledFileExtensions(), ecorePackage.getEString(), "handledFileExtensions", null, 0, -1, ContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getContentHandlerDescriptor_XmlResourceType(), this.getResourceType(), "xmlResourceType", null, 0, 1, ContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(fixedContentHandlerDescriptorEClass, FixedContentHandlerDescriptor.class, "FixedContentHandlerDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getFixedContentHandlerDescriptor_NsURI(), ecorePackage.getEString(), "nsURI", null, 0, 1, FixedContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(patternContentHandlerDescriptorEClass, PatternContentHandlerDescriptor.class, "PatternContentHandlerDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getPatternContentHandlerDescriptor_NsURIPattern(), this.getPattern(), "nsURIPattern", null, 0, 1, PatternContentHandlerDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(resourceDescriptorEClass, ResourceDescriptor.class, "ResourceDescriptor", IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getResourceDescriptor_ContentType(), ecorePackage.getEString(), "contentType", null, 0, 1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getResourceDescriptor_Extension(), ecorePackage.getEString(), "extension", null, 0, 1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getResourceDescriptor_FactoryDescriptor(), this.getResourceFactoryDescriptor(), "factoryDescriptor", "", 0, 1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getResourceDescriptor_EModel(), this.getEModel(), this.getEModel_ResourceDescriptor(), "eModel", null, 0, 1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEReference(getResourceDescriptor_SerializationOptions(), this.getSerializationOption(), null, "serializationOptions", null, 0, -1, ResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, IS_COMPOSITE, !IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(dynamicResourceDescriptorEClass, DynamicResourceDescriptor.class, "DynamicResourceDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getDynamicResourceDescriptor_Type(), this.getResourceType(), "type", null, 0, 1, DynamicResourceDescriptor.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(generatedResourceDescriptorEClass, GeneratedResourceDescriptor.class, "GeneratedResourceDescriptor", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getGeneratedResourceDescriptor_ResourceFactoryClassName(), ecorePackage.getEString(), "resourceFactoryClassName", null, 0, 1, GeneratedResourceDescriptor.class, IS_TRANSIENT, IS_VOLATILE, !IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, IS_DERIVED, IS_ORDERED);

		initEClass(serializationOptionEClass, SerializationOption.class, "SerializationOption", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEReference(getSerializationOption_Key(), this.getOptionKey(), null, "key", null, 0, 1, SerializationOption.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_COMPOSITE, IS_RESOLVE_PROXIES, !IS_UNSETTABLE, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getSerializationOption_Value(), ecorePackage.getEString(), "value", null, 0, 1, SerializationOption.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getSerializationOption_ValueObject(), this.getObject(), "valueObject", null, 0, 1, SerializationOption.class, IS_TRANSIENT, IS_VOLATILE, !IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, IS_DERIVED, IS_ORDERED);

		initEClass(optionKeyEClass, OptionKey.class, "OptionKey", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getOptionKey_Name(), ecorePackage.getEString(), "name", null, 0, 1, OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getOptionKey_Literal(), ecorePackage.getEString(), "literal", null, 0, 1, OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getOptionKey_DataType(), this.getOptionDataType(), "dataType", null, 1, 1, OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getOptionKey_LoadOption(), ecorePackage.getEBoolean(), "loadOption", null, 0, 1, OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);
		initEAttribute(getOptionKey_SaveOption(), ecorePackage.getEBoolean(), "saveOption", null, 0, 1, OptionKey.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		initEClass(namespaceURIFormatterEClass, NamespaceURIFormatter.class, "NamespaceURIFormatter", !IS_ABSTRACT, !IS_INTERFACE, IS_GENERATED_INSTANCE_CLASS);
		initEAttribute(getNamespaceURIFormatter_NsURIFormat(), ecorePackage.getEString(), "nsURIFormat", "{0}/{1}/{2}", 0, 1, NamespaceURIFormatter.class, !IS_TRANSIENT, !IS_VOLATILE, IS_CHANGEABLE, !IS_UNSETTABLE, !IS_ID, IS_UNIQUE, !IS_DERIVED, IS_ORDERED);

		op = addEOperation(namespaceURIFormatterEClass, this.getURI(), "formatURI", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, ecorePackage.getEString(), "schemeAndHost", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, this.getVersionIdentifier(), "versionId", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEParameter(op, ecorePackage.getEString(), "packageId", 0, 1, IS_UNIQUE, IS_ORDERED);
		addEException(op, this.getVersionedEPackageException());

		// Initialize enums and add enum literals
		initEEnum(optionDataTypeEEnum, OptionDataType.class, "OptionDataType");
		addEEnumLiteral(optionDataTypeEEnum, OptionDataType.BOOLEAN);
		addEEnumLiteral(optionDataTypeEEnum, OptionDataType.STRING);
		addEEnumLiteral(optionDataTypeEEnum, OptionDataType.INTEGER);

		initEEnum(loadOptionKeyTypeEEnum, LoadOptionKeyType.class, "LoadOptionKeyType");
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_DOM_USE_NAMESPACES_IN_SCOPE);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_LAX_FEATURE_PROCESSING);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_RECORD_UNKNOWN_FEATURE);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_USE_LEXICAL_HANDLER);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_DEFER_ATTACHMENT);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_DEFER_IDREF_RESOLUTION);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_USE_DEPRECATED_METHODS);
		addEEnumLiteral(loadOptionKeyTypeEEnum, LoadOptionKeyType.OPTION_DISABLE_NOTIFY);

		initEEnum(saveOptionKeyTypeEEnum, SaveOptionKeyType.class, "SaveOptionKeyType");
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_KEEP_DEFAULT_CONTENT);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_SAVE_TYPE_INFORMATION);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_USE_ENCODED_ATTRIBUTE_STYLE);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_DECLARE_XML);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_FORMATTED);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_SAVE_DOCTYPE);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_SCHEMA_LOCATION);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_SCHEMA_LOCATION_IMPLEMENTATION);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_SKIP_ESCAPE);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_SKIP_ESCAPE_URI);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_CONFIGURATION_CACHE);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_USE_FILE_BUFFER);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_LINE_WIDTH);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_FLUSH_THRESHOLD);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_ENCODING);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_XML_VERSION);
		addEEnumLiteral(saveOptionKeyTypeEEnum, SaveOptionKeyType.OPTION_PROCESS_DANGLING_HREF);

		initEEnum(ePackageDescriptorTypeEEnum, EPackageDescriptorType.class, "EPackageDescriptorType");
		addEEnumLiteral(ePackageDescriptorTypeEEnum, EPackageDescriptorType.DYNAMIC);
		addEEnumLiteral(ePackageDescriptorTypeEEnum, EPackageDescriptorType.GENERATED);

		initEEnum(resourceTypeEEnum, ResourceType.class, "ResourceType");
		addEEnumLiteral(resourceTypeEEnum, ResourceType.XML);
		addEEnumLiteral(resourceTypeEEnum, ResourceType.XMI);

		// Initialize data types
		initEDataType(objectEDataType, Object.class, "Object", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(patternEDataType, Pattern.class, "Pattern", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(versionIdentifierEDataType, VersionIdentifier.class, "VersionIdentifier", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(uriEDataType, org.eclipse.emf.common.util.URI.class, "URI", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(versionedEPackageExceptionEDataType, VersionedEPackageException.class, "VersionedEPackageException", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(modelEvolutionExceptionEDataType, ModelEvolutionException.class, "ModelEvolutionException", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(resourceFactoryDescriptorEDataType, Resource.Factory.Descriptor.class, "ResourceFactoryDescriptor", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(mapEDataType, Map.class, "Map", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS, "java.util.Map<String, Object>");
		initEDataType(monitorEDataType, Monitor.class, "Monitor", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);
		initEDataType(ePackageEvolutionFactoryExceptionEDataType, EPackageEvolutionFactoryException.class, "EPackageEvolutionFactoryException", IS_SERIALIZABLE, !IS_GENERATED_INSTANCE_CLASS);

		// Create resource
		createResource(eNS_URI);
	}

} //EModelPackageImpl
