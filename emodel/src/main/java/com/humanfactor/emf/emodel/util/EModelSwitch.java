/**
 */
package com.humanfactor.emf.emodel.util;

import com.humanfactor.emf.emodel.*;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

import org.eclipse.emf.ecore.util.Switch;

/**
 * <!-- begin-user-doc -->
 * The <b>Switch</b> for the model's inheritance hierarchy.
 * It supports the call {@link #doSwitch(EObject) doSwitch(object)}
 * to invoke the <code>caseXXX</code> method for each class of the model,
 * starting with the actual class of the object
 * and proceeding up the inheritance hierarchy
 * until a non-null result is returned,
 * which is the result of the switch.
 * <!-- end-user-doc -->
 * @see com.humanfactor.emf.emodel.EModelPackage
 * @generated
 */
public class EModelSwitch<T> extends Switch<T> {
	/**
	 * The cached model package
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected static EModelPackage modelPackage;

	/**
	 * Creates an instance of the switch.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModelSwitch() {
		if (modelPackage == null) {
			modelPackage = EModelPackage.eINSTANCE;
		}
	}

	/**
	 * Checks whether this is a switch for the given package.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param ePackage the package in question.
	 * @return whether this is a switch for the given package.
	 * @generated
	 */
	@Override
	protected boolean isSwitchFor(EPackage ePackage) {
		return ePackage == modelPackage;
	}

	/**
	 * Calls <code>caseXXX</code> for each class of the model until one returns a non null result; it yields that result.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the first non-null result returned by a <code>caseXXX</code> call.
	 * @generated
	 */
	@Override
	protected T doSwitch(int classifierID, EObject theEObject) {
		switch (classifierID) {
			case EModelPackage.EMODEL_EVOLUTION: {
				EModelEvolution eModelEvolution = (EModelEvolution)theEObject;
				T result = caseEModelEvolution(eModelEvolution);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.EMODEL: {
				EModel eModel = (EModel)theEObject;
				T result = caseEModel(eModel);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.EPACKAGE_EVOLUTION: {
				EPackageEvolution ePackageEvolution = (EPackageEvolution)theEObject;
				T result = caseEPackageEvolution(ePackageEvolution);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR: {
				VersionedEPackageDescriptor versionedEPackageDescriptor = (VersionedEPackageDescriptor)theEObject;
				T result = caseVersionedEPackageDescriptor(versionedEPackageDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR: {
				DynamicEPackageDescriptor dynamicEPackageDescriptor = (DynamicEPackageDescriptor)theEObject;
				T result = caseDynamicEPackageDescriptor(dynamicEPackageDescriptor);
				if (result == null) result = caseVersionedEPackageDescriptor(dynamicEPackageDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR: {
				GeneratedEPackageDescriptor generatedEPackageDescriptor = (GeneratedEPackageDescriptor)theEObject;
				T result = caseGeneratedEPackageDescriptor(generatedEPackageDescriptor);
				if (result == null) result = caseVersionedEPackageDescriptor(generatedEPackageDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.MIGRATOR: {
				Migrator migrator = (Migrator)theEObject;
				T result = caseMigrator(migrator);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR: {
				ContentHandlerDescriptor contentHandlerDescriptor = (ContentHandlerDescriptor)theEObject;
				T result = caseContentHandlerDescriptor(contentHandlerDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR: {
				FixedContentHandlerDescriptor fixedContentHandlerDescriptor = (FixedContentHandlerDescriptor)theEObject;
				T result = caseFixedContentHandlerDescriptor(fixedContentHandlerDescriptor);
				if (result == null) result = caseContentHandlerDescriptor(fixedContentHandlerDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR: {
				PatternContentHandlerDescriptor patternContentHandlerDescriptor = (PatternContentHandlerDescriptor)theEObject;
				T result = casePatternContentHandlerDescriptor(patternContentHandlerDescriptor);
				if (result == null) result = caseContentHandlerDescriptor(patternContentHandlerDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.RESOURCE_DESCRIPTOR: {
				ResourceDescriptor resourceDescriptor = (ResourceDescriptor)theEObject;
				T result = caseResourceDescriptor(resourceDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR: {
				DynamicResourceDescriptor dynamicResourceDescriptor = (DynamicResourceDescriptor)theEObject;
				T result = caseDynamicResourceDescriptor(dynamicResourceDescriptor);
				if (result == null) result = caseResourceDescriptor(dynamicResourceDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR: {
				GeneratedResourceDescriptor generatedResourceDescriptor = (GeneratedResourceDescriptor)theEObject;
				T result = caseGeneratedResourceDescriptor(generatedResourceDescriptor);
				if (result == null) result = caseResourceDescriptor(generatedResourceDescriptor);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.SERIALIZATION_OPTION: {
				SerializationOption serializationOption = (SerializationOption)theEObject;
				T result = caseSerializationOption(serializationOption);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.OPTION_KEY: {
				OptionKey optionKey = (OptionKey)theEObject;
				T result = caseOptionKey(optionKey);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			case EModelPackage.NAMESPACE_URI_FORMATTER: {
				NamespaceURIFormatter namespaceURIFormatter = (NamespaceURIFormatter)theEObject;
				T result = caseNamespaceURIFormatter(namespaceURIFormatter);
				if (result == null) result = defaultCase(theEObject);
				return result;
			}
			default: return defaultCase(theEObject);
		}
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Evolution</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Evolution</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseEModelEvolution(EModelEvolution object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>EModel</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>EModel</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseEModel(EModel object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>EPackage Evolution</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>EPackage Evolution</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseEPackageEvolution(EPackageEvolution object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Versioned EPackage Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Versioned EPackage Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseVersionedEPackageDescriptor(VersionedEPackageDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Dynamic EPackage Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Dynamic EPackage Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseDynamicEPackageDescriptor(DynamicEPackageDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Generated EPackage Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Generated EPackage Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseGeneratedEPackageDescriptor(GeneratedEPackageDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Migrator</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Migrator</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseMigrator(Migrator object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Content Handler Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Content Handler Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseContentHandlerDescriptor(ContentHandlerDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Fixed Content Handler Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Fixed Content Handler Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseFixedContentHandlerDescriptor(FixedContentHandlerDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Pattern Content Handler Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Pattern Content Handler Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T casePatternContentHandlerDescriptor(PatternContentHandlerDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Resource Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Resource Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseResourceDescriptor(ResourceDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Dynamic Resource Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Dynamic Resource Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseDynamicResourceDescriptor(DynamicResourceDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Generated Resource Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Generated Resource Descriptor</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseGeneratedResourceDescriptor(GeneratedResourceDescriptor object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Serialization Option</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Serialization Option</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseSerializationOption(SerializationOption object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Option Key</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Option Key</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseOptionKey(OptionKey object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>Namespace URI Formatter</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>Namespace URI Formatter</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject) doSwitch(EObject)
	 * @generated
	 */
	public T caseNamespaceURIFormatter(NamespaceURIFormatter object) {
		return null;
	}

	/**
	 * Returns the result of interpreting the object as an instance of '<em>EObject</em>'.
	 * <!-- begin-user-doc -->
	 * This implementation returns null;
	 * returning a non-null result will terminate the switch, but this is the last case anyway.
	 * <!-- end-user-doc -->
	 * @param object the target of the switch.
	 * @return the result of interpreting the object as an instance of '<em>EObject</em>'.
	 * @see #doSwitch(org.eclipse.emf.ecore.EObject)
	 * @generated
	 */
	@Override
	public T defaultCase(EObject object) {
		return null;
	}

} //EModelSwitch
