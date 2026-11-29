/**
 * <copyright>
 * </copyright>
 *
 * $Id: EModelFactoryImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.impl;

import java.util.Map;
import java.util.regex.Pattern;

import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.impl.EFactoryImpl;
import org.eclipse.emf.ecore.plugin.EcorePlugin;
import org.eclipse.emf.ecore.resource.Resource.Factory.Descriptor;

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
import com.humanfactor.emf.emodel.ResourceType;
import com.humanfactor.emf.emodel.SaveOptionKeyType;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.emodel.packageevolution.factory.EPackageEvolutionFactoryException;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model <b>Factory</b>.
 * <!-- end-user-doc -->
 * @generated
 */
public class EModelFactoryImpl extends EFactoryImpl implements EModelFactory {
	/**
	 * Creates the default factory implementation.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public static EModelFactory init() {
		try {
			EModelFactory theEModelFactory = (EModelFactory)EPackage.Registry.INSTANCE.getEFactory(EModelPackage.eNS_URI);
			if (theEModelFactory != null) {
				return theEModelFactory;
			}
		}
		catch (Exception exception) {
			EcorePlugin.INSTANCE.log(exception);
		}
		return new EModelFactoryImpl();
	}

	/**
	 * Creates an instance of the factory.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModelFactoryImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public EObject create(EClass eClass) {
		switch (eClass.getClassifierID()) {
			case EModelPackage.EMODEL_EVOLUTION: return createEModelEvolution();
			case EModelPackage.EMODEL: return createEModel();
			case EModelPackage.EPACKAGE_EVOLUTION: return createEPackageEvolution();
			case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR: return createDynamicEPackageDescriptor();
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR: return createGeneratedEPackageDescriptor();
			case EModelPackage.MIGRATOR: return createMigrator();
			case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR: return createFixedContentHandlerDescriptor();
			case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR: return createPatternContentHandlerDescriptor();
			case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR: return createDynamicResourceDescriptor();
			case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR: return createGeneratedResourceDescriptor();
			case EModelPackage.SERIALIZATION_OPTION: return createSerializationOption();
			case EModelPackage.OPTION_KEY: return createOptionKey();
			case EModelPackage.NAMESPACE_URI_FORMATTER: return createNamespaceURIFormatter();
			default:
				throw new IllegalArgumentException("The class '" + eClass.getName() + "' is not a valid classifier");
		}
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object createFromString(EDataType eDataType, String initialValue) {
		switch (eDataType.getClassifierID()) {
			case EModelPackage.OPTION_DATA_TYPE:
				return createOptionDataTypeFromString(eDataType, initialValue);
			case EModelPackage.LOAD_OPTION_KEY_TYPE:
				return createLoadOptionKeyTypeFromString(eDataType, initialValue);
			case EModelPackage.SAVE_OPTION_KEY_TYPE:
				return createSaveOptionKeyTypeFromString(eDataType, initialValue);
			case EModelPackage.EPACKAGE_DESCRIPTOR_TYPE:
				return createEPackageDescriptorTypeFromString(eDataType, initialValue);
			case EModelPackage.RESOURCE_TYPE:
				return createResourceTypeFromString(eDataType, initialValue);
			case EModelPackage.OBJECT:
				return createObjectFromString(eDataType, initialValue);
			case EModelPackage.PATTERN:
				return createPatternFromString(eDataType, initialValue);
			case EModelPackage.VERSION_IDENTIFIER:
				return createVersionIdentifierFromString(eDataType, initialValue);
			case EModelPackage.URI:
				return createURIFromString(eDataType, initialValue);
			case EModelPackage.VERSIONED_EPACKAGE_EXCEPTION:
				return createVersionedEPackageExceptionFromString(eDataType, initialValue);
			case EModelPackage.MODEL_EVOLUTION_EXCEPTION:
				return createModelEvolutionExceptionFromString(eDataType, initialValue);
			case EModelPackage.RESOURCE_FACTORY_DESCRIPTOR:
				return createResourceFactoryDescriptorFromString(eDataType, initialValue);
			case EModelPackage.MAP:
				return createMapFromString(eDataType, initialValue);
			case EModelPackage.MONITOR:
				return createMonitorFromString(eDataType, initialValue);
			case EModelPackage.EPACKAGE_EVOLUTION_FACTORY_EXCEPTION:
				return createEPackageEvolutionFactoryExceptionFromString(eDataType, initialValue);
			default:
				throw new IllegalArgumentException("The datatype '" + eDataType.getName() + "' is not a valid classifier");
		}
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String convertToString(EDataType eDataType, Object instanceValue) {
		switch (eDataType.getClassifierID()) {
			case EModelPackage.OPTION_DATA_TYPE:
				return convertOptionDataTypeToString(eDataType, instanceValue);
			case EModelPackage.LOAD_OPTION_KEY_TYPE:
				return convertLoadOptionKeyTypeToString(eDataType, instanceValue);
			case EModelPackage.SAVE_OPTION_KEY_TYPE:
				return convertSaveOptionKeyTypeToString(eDataType, instanceValue);
			case EModelPackage.EPACKAGE_DESCRIPTOR_TYPE:
				return convertEPackageDescriptorTypeToString(eDataType, instanceValue);
			case EModelPackage.RESOURCE_TYPE:
				return convertResourceTypeToString(eDataType, instanceValue);
			case EModelPackage.OBJECT:
				return convertObjectToString(eDataType, instanceValue);
			case EModelPackage.PATTERN:
				return convertPatternToString(eDataType, instanceValue);
			case EModelPackage.VERSION_IDENTIFIER:
				return convertVersionIdentifierToString(eDataType, instanceValue);
			case EModelPackage.URI:
				return convertURIToString(eDataType, instanceValue);
			case EModelPackage.VERSIONED_EPACKAGE_EXCEPTION:
				return convertVersionedEPackageExceptionToString(eDataType, instanceValue);
			case EModelPackage.MODEL_EVOLUTION_EXCEPTION:
				return convertModelEvolutionExceptionToString(eDataType, instanceValue);
			case EModelPackage.RESOURCE_FACTORY_DESCRIPTOR:
				return convertResourceFactoryDescriptorToString(eDataType, instanceValue);
			case EModelPackage.MAP:
				return convertMapToString(eDataType, instanceValue);
			case EModelPackage.MONITOR:
				return convertMonitorToString(eDataType, instanceValue);
			case EModelPackage.EPACKAGE_EVOLUTION_FACTORY_EXCEPTION:
				return convertEPackageEvolutionFactoryExceptionToString(eDataType, instanceValue);
			default:
				throw new IllegalArgumentException("The datatype '" + eDataType.getName() + "' is not a valid classifier");
		}
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModelEvolution createEModelEvolution() {
		EModelEvolutionImpl eModelEvolution = new EModelEvolutionImpl();
		return eModelEvolution;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModel createEModel() {
		EModelImpl eModel = new EModelImpl();
		return eModel;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EPackageEvolution createEPackageEvolution() {
		EPackageEvolutionImpl ePackageEvolution = new EPackageEvolutionImpl();
		return ePackageEvolution;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public DynamicEPackageDescriptor createDynamicEPackageDescriptor() {
		DynamicEPackageDescriptorImpl dynamicEPackageDescriptor = new DynamicEPackageDescriptorImpl();
		return dynamicEPackageDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public GeneratedEPackageDescriptor createGeneratedEPackageDescriptor() {
		GeneratedEPackageDescriptorImpl generatedEPackageDescriptor = new GeneratedEPackageDescriptorImpl();
		return generatedEPackageDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public Migrator createMigrator() {
		MigratorImpl migrator = new MigratorImpl();
		return migrator;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public FixedContentHandlerDescriptor createFixedContentHandlerDescriptor() {
		FixedContentHandlerDescriptorImpl fixedContentHandlerDescriptor = new FixedContentHandlerDescriptorImpl();
		return fixedContentHandlerDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public PatternContentHandlerDescriptor createPatternContentHandlerDescriptor() {
		PatternContentHandlerDescriptorImpl patternContentHandlerDescriptor = new PatternContentHandlerDescriptorImpl();
		return patternContentHandlerDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public DynamicResourceDescriptor createDynamicResourceDescriptor() {
		DynamicResourceDescriptorImpl dynamicResourceDescriptor = new DynamicResourceDescriptorImpl();
		return dynamicResourceDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public GeneratedResourceDescriptor createGeneratedResourceDescriptor() {
		GeneratedResourceDescriptorImpl generatedResourceDescriptor = new GeneratedResourceDescriptorImpl();
		return generatedResourceDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public SerializationOption createSerializationOption() {
		SerializationOptionImpl serializationOption = new SerializationOptionImpl();
		return serializationOption;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public OptionKey createOptionKey() {
		OptionKeyImpl optionKey = new OptionKeyImpl();
		return optionKey;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public NamespaceURIFormatter createNamespaceURIFormatter() {
		NamespaceURIFormatterImpl namespaceURIFormatter = new NamespaceURIFormatterImpl();
		return namespaceURIFormatter;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public OptionDataType createOptionDataTypeFromString(EDataType eDataType, String initialValue) {
		OptionDataType result = OptionDataType.get(initialValue);
		if (result == null) throw new IllegalArgumentException("The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		return result;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertOptionDataTypeToString(EDataType eDataType, Object instanceValue) {
		return instanceValue == null ? null : instanceValue.toString();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public LoadOptionKeyType createLoadOptionKeyTypeFromString(EDataType eDataType, String initialValue) {
		LoadOptionKeyType result = LoadOptionKeyType.get(initialValue);
		if (result == null) throw new IllegalArgumentException("The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		return result;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertLoadOptionKeyTypeToString(EDataType eDataType, Object instanceValue) {
		return instanceValue == null ? null : instanceValue.toString();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public SaveOptionKeyType createSaveOptionKeyTypeFromString(EDataType eDataType, String initialValue) {
		SaveOptionKeyType result = SaveOptionKeyType.get(initialValue);
		if (result == null) throw new IllegalArgumentException("The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		return result;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertSaveOptionKeyTypeToString(EDataType eDataType, Object instanceValue) {
		return instanceValue == null ? null : instanceValue.toString();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EPackageDescriptorType createEPackageDescriptorTypeFromString(EDataType eDataType, String initialValue) {
		EPackageDescriptorType result = EPackageDescriptorType.get(initialValue);
		if (result == null) throw new IllegalArgumentException("The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		return result;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertEPackageDescriptorTypeToString(EDataType eDataType, Object instanceValue) {
		return instanceValue == null ? null : instanceValue.toString();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public ResourceType createResourceTypeFromString(EDataType eDataType, String initialValue) {
		ResourceType result = ResourceType.get(initialValue);
		if (result == null) throw new IllegalArgumentException("The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		return result;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertResourceTypeToString(EDataType eDataType, Object instanceValue) {
		return instanceValue == null ? null : instanceValue.toString();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public Object createObjectFromString(EDataType eDataType, String initialValue) {
		return super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertObjectToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public Pattern createPatternFromString(EDataType eDataType, String initialValue) {
		return Pattern.compile(initialValue);
		//return (Pattern)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertPatternToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public VersionIdentifier createVersionIdentifierFromString(EDataType eDataType, String initialValue) {
		try {
			return new VersionIdentifier(initialValue);
		} catch (VersionException e) {
			throw new IllegalArgumentException(e.getMessage());
		}
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertVersionIdentifierToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public URI createURIFromString(EDataType eDataType, String initialValue) {
		return URI.createURI(initialValue);
		//return (URI)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertURIToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public VersionedEPackageException createVersionedEPackageExceptionFromString(EDataType eDataType, String initialValue) {
		return (VersionedEPackageException)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertVersionedEPackageExceptionToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public ModelEvolutionException createModelEvolutionExceptionFromString(EDataType eDataType, String initialValue) {
		return (ModelEvolutionException)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertModelEvolutionExceptionToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public Descriptor createResourceFactoryDescriptorFromString(EDataType eDataType, String initialValue) {
		// An empty literal (the attribute's default) means "no persisted descriptor —
		// resolve it at runtime"; map it to null. Under EMF 2.35 super.createFromString
		// rejects "" outright, which would otherwise break ResourceDescriptorImpl init.
		if (initialValue == null || initialValue.isEmpty()) {
			return null;
		}
		return (Descriptor)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertResourceFactoryDescriptorToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@SuppressWarnings("unchecked")
	public Map<Object, Object> createMapFromString(EDataType eDataType, String initialValue) {
		return (Map<Object, Object>)super.createFromString(initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertMapToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public Monitor createMonitorFromString(EDataType eDataType, String initialValue) {
		return (Monitor)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertMonitorToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EPackageEvolutionFactoryException createEPackageEvolutionFactoryExceptionFromString(EDataType eDataType, String initialValue) {
		return (EPackageEvolutionFactoryException)super.createFromString(eDataType, initialValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String convertEPackageEvolutionFactoryExceptionToString(EDataType eDataType, Object instanceValue) {
		return super.convertToString(eDataType, instanceValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModelPackage getEModelPackage() {
		return (EModelPackage)getEPackage();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @deprecated
	 * @generated
	 */
	@Deprecated
	public static EModelPackage getPackage() {
		return EModelPackage.eINSTANCE;
	}

} //EModelFactoryImpl
