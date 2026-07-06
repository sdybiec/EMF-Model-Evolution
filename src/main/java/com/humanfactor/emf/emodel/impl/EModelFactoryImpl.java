package com.humanfactor.emf.emodel.impl;

import java.util.regex.Pattern;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.impl.EFactoryImpl;
import org.eclipse.emf.ecore.plugin.EcorePlugin;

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
import com.humanfactor.emf.upgrade.VersionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * The factory implementation for the EModel metamodel.
 */
public class EModelFactoryImpl extends EFactoryImpl implements EModelFactory {

	public static EModelFactory init() {
		try {
			EModelFactory theEModelFactory = (EModelFactory) EPackage.Registry.INSTANCE
					.getEFactory(EModelPackage.eNS_URI);
			if (theEModelFactory != null) {
				return theEModelFactory;
			}
		} catch (Exception exception) {
			EcorePlugin.INSTANCE.log(exception);
		}
		return new EModelFactoryImpl();
	}

	public EModelFactoryImpl() {
		super();
	}

	@Override
	public EObject create(EClass eClass) {
		switch (eClass.getClassifierID()) {
		case EModelPackage.EMODEL_EVOLUTION:
			return createEModelEvolution();
		case EModelPackage.EMODEL:
			return createEModel();
		case EModelPackage.EPACKAGE_EVOLUTION:
			return createEPackageEvolution();
		case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR:
			return createDynamicEPackageDescriptor();
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR:
			return createGeneratedEPackageDescriptor();
		case EModelPackage.MIGRATOR:
			return createMigrator();
		case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR:
			return createFixedContentHandlerDescriptor();
		case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR:
			return createPatternContentHandlerDescriptor();
		case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR:
			return createDynamicResourceDescriptor();
		case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR:
			return createGeneratedResourceDescriptor();
		case EModelPackage.SERIALIZATION_OPTION:
			return createSerializationOption();
		case EModelPackage.OPTION_KEY:
			return createOptionKey();
		case EModelPackage.NAMESPACE_URI_FORMATTER:
			return createNamespaceURIFormatter();
		default:
			throw new IllegalArgumentException("The class '" + eClass.getName() + "' is not a valid classifier");
		}
	}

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
		case EModelPackage.PATTERN:
			return createPatternFromString(eDataType, initialValue);
		case EModelPackage.VERSION_IDENTIFIER:
			return createVersionIdentifierFromString(eDataType, initialValue);
		case EModelPackage.URI:
			return createURIFromString(eDataType, initialValue);
		case EModelPackage.OBJECT:
		case EModelPackage.VERSIONED_EPACKAGE_EXCEPTION:
		case EModelPackage.MODEL_EVOLUTION_EXCEPTION:
		case EModelPackage.RESOURCE_FACTORY_DESCRIPTOR:
		case EModelPackage.MAP:
		case EModelPackage.MONITOR:
		case EModelPackage.EPACKAGE_EVOLUTION_FACTORY_EXCEPTION:
			return super.createFromString(eDataType, initialValue);
		default:
			throw new IllegalArgumentException("The datatype '" + eDataType.getName() + "' is not a valid classifier");
		}
	}

	@Override
	public String convertToString(EDataType eDataType, Object instanceValue) {
		switch (eDataType.getClassifierID()) {
		case EModelPackage.OPTION_DATA_TYPE:
		case EModelPackage.LOAD_OPTION_KEY_TYPE:
		case EModelPackage.SAVE_OPTION_KEY_TYPE:
		case EModelPackage.EPACKAGE_DESCRIPTOR_TYPE:
		case EModelPackage.RESOURCE_TYPE:
			return instanceValue == null ? null : instanceValue.toString();
		case EModelPackage.PATTERN:
			return convertPatternToString(eDataType, instanceValue);
		case EModelPackage.VERSION_IDENTIFIER:
		case EModelPackage.URI:
			return instanceValue == null ? null : instanceValue.toString();
		case EModelPackage.OBJECT:
		case EModelPackage.VERSIONED_EPACKAGE_EXCEPTION:
		case EModelPackage.MODEL_EVOLUTION_EXCEPTION:
		case EModelPackage.RESOURCE_FACTORY_DESCRIPTOR:
		case EModelPackage.MAP:
		case EModelPackage.MONITOR:
		case EModelPackage.EPACKAGE_EVOLUTION_FACTORY_EXCEPTION:
			return super.convertToString(eDataType, instanceValue);
		default:
			throw new IllegalArgumentException("The datatype '" + eDataType.getName() + "' is not a valid classifier");
		}
	}

	public EModelEvolution createEModelEvolution() {
		return new EModelEvolutionImpl();
	}

	public EModel createEModel() {
		return new EModelImpl();
	}

	public EPackageEvolution createEPackageEvolution() {
		return new EPackageEvolutionImpl();
	}

	public DynamicEPackageDescriptor createDynamicEPackageDescriptor() {
		return new DynamicEPackageDescriptorImpl();
	}

	public GeneratedEPackageDescriptor createGeneratedEPackageDescriptor() {
		return new GeneratedEPackageDescriptorImpl();
	}

	public Migrator createMigrator() {
		return new MigratorImpl();
	}

	public FixedContentHandlerDescriptor createFixedContentHandlerDescriptor() {
		return new FixedContentHandlerDescriptorImpl();
	}

	public PatternContentHandlerDescriptor createPatternContentHandlerDescriptor() {
		return new PatternContentHandlerDescriptorImpl();
	}

	public DynamicResourceDescriptor createDynamicResourceDescriptor() {
		return new DynamicResourceDescriptorImpl();
	}

	public GeneratedResourceDescriptor createGeneratedResourceDescriptor() {
		return new GeneratedResourceDescriptorImpl();
	}

	public SerializationOption createSerializationOption() {
		return new SerializationOptionImpl();
	}

	public OptionKey createOptionKey() {
		return new OptionKeyImpl();
	}

	public NamespaceURIFormatter createNamespaceURIFormatter() {
		return new NamespaceURIFormatterImpl();
	}

	public OptionDataType createOptionDataTypeFromString(EDataType eDataType, String initialValue) {
		OptionDataType result = OptionDataType.get(initialValue);
		if (result == null) {
			throw new IllegalArgumentException(
					"The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		}
		return result;
	}

	public LoadOptionKeyType createLoadOptionKeyTypeFromString(EDataType eDataType, String initialValue) {
		LoadOptionKeyType result = LoadOptionKeyType.get(initialValue);
		if (result == null) {
			throw new IllegalArgumentException(
					"The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		}
		return result;
	}

	public SaveOptionKeyType createSaveOptionKeyTypeFromString(EDataType eDataType, String initialValue) {
		SaveOptionKeyType result = SaveOptionKeyType.get(initialValue);
		if (result == null) {
			throw new IllegalArgumentException(
					"The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		}
		return result;
	}

	public EPackageDescriptorType createEPackageDescriptorTypeFromString(EDataType eDataType, String initialValue) {
		EPackageDescriptorType result = EPackageDescriptorType.get(initialValue);
		if (result == null) {
			throw new IllegalArgumentException(
					"The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		}
		return result;
	}

	public ResourceType createResourceTypeFromString(EDataType eDataType, String initialValue) {
		ResourceType result = ResourceType.get(initialValue);
		if (result == null) {
			throw new IllegalArgumentException(
					"The value '" + initialValue + "' is not a valid enumerator of '" + eDataType.getName() + "'");
		}
		return result;
	}

	public Pattern createPatternFromString(EDataType eDataType, String initialValue) {
		return initialValue == null ? null : Pattern.compile(initialValue);
	}

	public String convertPatternToString(EDataType eDataType, Object instanceValue) {
		return instanceValue == null ? null : ((Pattern) instanceValue).pattern();
	}

	public VersionIdentifier createVersionIdentifierFromString(EDataType eDataType, String initialValue) {
		if (initialValue == null) {
			return null;
		}
		try {
			return new VersionIdentifier(initialValue);
		} catch (VersionException e) {
			throw new IllegalArgumentException(e.getMessage(), e);
		}
	}

	public URI createURIFromString(EDataType eDataType, String initialValue) {
		return initialValue == null ? null : URI.createURI(initialValue);
	}

	@Override
	public EModelPackage getEModelPackage() {
		return (EModelPackage) getEPackage();
	}
}
