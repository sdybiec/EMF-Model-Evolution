/**
 */
package com.humanfactor.emf.emodel.util;

import com.humanfactor.emf.emodel.*;

import org.eclipse.emf.common.notify.Adapter;
import org.eclipse.emf.common.notify.Notifier;

import org.eclipse.emf.common.notify.impl.AdapterFactoryImpl;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * The <b>Adapter Factory</b> for the model.
 * It provides an adapter <code>createXXX</code> method for each class of the model.
 * <!-- end-user-doc -->
 * @see com.humanfactor.emf.emodel.EModelPackage
 * @generated
 */
public class EModelAdapterFactory extends AdapterFactoryImpl {
	/**
	 * The cached model package.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected static EModelPackage modelPackage;

	/**
	 * Creates an instance of the adapter factory.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModelAdapterFactory() {
		if (modelPackage == null) {
			modelPackage = EModelPackage.eINSTANCE;
		}
	}

	/**
	 * Returns whether this factory is applicable for the type of the object.
	 * <!-- begin-user-doc -->
	 * This implementation returns <code>true</code> if the object is either the model's package or is an instance object of the model.
	 * <!-- end-user-doc -->
	 * @return whether this factory is applicable for the type of the object.
	 * @generated
	 */
	@Override
	public boolean isFactoryForType(Object object) {
		if (object == modelPackage) {
			return true;
		}
		if (object instanceof EObject) {
			return ((EObject)object).eClass().getEPackage() == modelPackage;
		}
		return false;
	}

	/**
	 * The switch that delegates to the <code>createXXX</code> methods.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected EModelSwitch<Adapter> modelSwitch =
		new EModelSwitch<Adapter>() {
			@Override
			public Adapter caseEModelEvolution(EModelEvolution object) {
				return createEModelEvolutionAdapter();
			}
			@Override
			public Adapter caseEModel(EModel object) {
				return createEModelAdapter();
			}
			@Override
			public Adapter caseEPackageEvolution(EPackageEvolution object) {
				return createEPackageEvolutionAdapter();
			}
			@Override
			public Adapter caseVersionedEPackageDescriptor(VersionedEPackageDescriptor object) {
				return createVersionedEPackageDescriptorAdapter();
			}
			@Override
			public Adapter caseDynamicEPackageDescriptor(DynamicEPackageDescriptor object) {
				return createDynamicEPackageDescriptorAdapter();
			}
			@Override
			public Adapter caseGeneratedEPackageDescriptor(GeneratedEPackageDescriptor object) {
				return createGeneratedEPackageDescriptorAdapter();
			}
			@Override
			public Adapter caseMigrator(Migrator object) {
				return createMigratorAdapter();
			}
			@Override
			public Adapter caseContentHandlerDescriptor(ContentHandlerDescriptor object) {
				return createContentHandlerDescriptorAdapter();
			}
			@Override
			public Adapter caseFixedContentHandlerDescriptor(FixedContentHandlerDescriptor object) {
				return createFixedContentHandlerDescriptorAdapter();
			}
			@Override
			public Adapter casePatternContentHandlerDescriptor(PatternContentHandlerDescriptor object) {
				return createPatternContentHandlerDescriptorAdapter();
			}
			@Override
			public Adapter caseResourceDescriptor(ResourceDescriptor object) {
				return createResourceDescriptorAdapter();
			}
			@Override
			public Adapter caseDynamicResourceDescriptor(DynamicResourceDescriptor object) {
				return createDynamicResourceDescriptorAdapter();
			}
			@Override
			public Adapter caseGeneratedResourceDescriptor(GeneratedResourceDescriptor object) {
				return createGeneratedResourceDescriptorAdapter();
			}
			@Override
			public Adapter caseSerializationOption(SerializationOption object) {
				return createSerializationOptionAdapter();
			}
			@Override
			public Adapter caseOptionKey(OptionKey object) {
				return createOptionKeyAdapter();
			}
			@Override
			public Adapter caseNamespaceURIFormatter(NamespaceURIFormatter object) {
				return createNamespaceURIFormatterAdapter();
			}
			@Override
			public Adapter defaultCase(EObject object) {
				return createEObjectAdapter();
			}
		};

	/**
	 * Creates an adapter for the <code>target</code>.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param target the object to adapt.
	 * @return the adapter for the <code>target</code>.
	 * @generated
	 */
	@Override
	public Adapter createAdapter(Notifier target) {
		return modelSwitch.doSwitch((EObject)target);
	}


	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.EModelEvolution <em>Evolution</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.EModelEvolution
	 * @generated
	 */
	public Adapter createEModelEvolutionAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.EModel <em>EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.EModel
	 * @generated
	 */
	public Adapter createEModelAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.EPackageEvolution <em>EPackage Evolution</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.EPackageEvolution
	 * @generated
	 */
	public Adapter createEPackageEvolutionAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor <em>Versioned EPackage Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor
	 * @generated
	 */
	public Adapter createVersionedEPackageDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.DynamicEPackageDescriptor <em>Dynamic EPackage Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.DynamicEPackageDescriptor
	 * @generated
	 */
	public Adapter createDynamicEPackageDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor <em>Generated EPackage Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.GeneratedEPackageDescriptor
	 * @generated
	 */
	public Adapter createGeneratedEPackageDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.Migrator <em>Migrator</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.Migrator
	 * @generated
	 */
	public Adapter createMigratorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.ContentHandlerDescriptor <em>Content Handler Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.ContentHandlerDescriptor
	 * @generated
	 */
	public Adapter createContentHandlerDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.FixedContentHandlerDescriptor <em>Fixed Content Handler Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.FixedContentHandlerDescriptor
	 * @generated
	 */
	public Adapter createFixedContentHandlerDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.PatternContentHandlerDescriptor <em>Pattern Content Handler Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.PatternContentHandlerDescriptor
	 * @generated
	 */
	public Adapter createPatternContentHandlerDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.ResourceDescriptor <em>Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor
	 * @generated
	 */
	public Adapter createResourceDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.DynamicResourceDescriptor <em>Dynamic Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.DynamicResourceDescriptor
	 * @generated
	 */
	public Adapter createDynamicResourceDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.GeneratedResourceDescriptor <em>Generated Resource Descriptor</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.GeneratedResourceDescriptor
	 * @generated
	 */
	public Adapter createGeneratedResourceDescriptorAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.SerializationOption <em>Serialization Option</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.SerializationOption
	 * @generated
	 */
	public Adapter createSerializationOptionAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.OptionKey <em>Option Key</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.OptionKey
	 * @generated
	 */
	public Adapter createOptionKeyAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for an object of class '{@link com.humanfactor.emf.emodel.NamespaceURIFormatter <em>Namespace URI Formatter</em>}'.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null so that we can easily ignore cases;
	 * it's useful to ignore a case when inheritance will catch all the cases anyway.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @see com.humanfactor.emf.emodel.NamespaceURIFormatter
	 * @generated
	 */
	public Adapter createNamespaceURIFormatterAdapter() {
		return null;
	}

	/**
	 * Creates a new adapter for the default case.
	 * <!-- begin-user-doc -->
	 * This default implementation returns null.
	 * <!-- end-user-doc -->
	 * @return the new adapter.
	 * @generated
	 */
	public Adapter createEObjectAdapter() {
		return null;
	}

} //EModelAdapterFactory
