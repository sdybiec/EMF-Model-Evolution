/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EFactory;

/**
 * <!-- begin-user-doc -->
 * The <b>Factory</b> for the model.
 * It provides a create method for each non-abstract class of the model.
 * <!-- end-user-doc -->
 * @see com.humanfactor.emf.emodel.EModelPackage
 * @generated
 */
public interface EModelFactory extends EFactory {
	/**
	 * The singleton instance of the factory.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	EModelFactory eINSTANCE = com.humanfactor.emf.emodel.impl.EModelFactoryImpl.init();

	/**
	 * Returns a new object of class '<em>Evolution</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Evolution</em>'.
	 * @generated
	 */
	EModelEvolution createEModelEvolution();

	/**
	 * Returns a new object of class '<em>EModel</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>EModel</em>'.
	 * @generated
	 */
	EModel createEModel();

	/**
	 * Returns a new object of class '<em>EPackage Evolution</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>EPackage Evolution</em>'.
	 * @generated
	 */
	EPackageEvolution createEPackageEvolution();

	/**
	 * Returns a new object of class '<em>Dynamic EPackage Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Dynamic EPackage Descriptor</em>'.
	 * @generated
	 */
	DynamicEPackageDescriptor createDynamicEPackageDescriptor();

	/**
	 * Returns a new object of class '<em>Generated EPackage Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Generated EPackage Descriptor</em>'.
	 * @generated
	 */
	GeneratedEPackageDescriptor createGeneratedEPackageDescriptor();

	/**
	 * Returns a new object of class '<em>Migrator</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Migrator</em>'.
	 * @generated
	 */
	Migrator createMigrator();

	/**
	 * Returns a new object of class '<em>Fixed Content Handler Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Fixed Content Handler Descriptor</em>'.
	 * @generated
	 */
	FixedContentHandlerDescriptor createFixedContentHandlerDescriptor();

	/**
	 * Returns a new object of class '<em>Pattern Content Handler Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Pattern Content Handler Descriptor</em>'.
	 * @generated
	 */
	PatternContentHandlerDescriptor createPatternContentHandlerDescriptor();

	/**
	 * Returns a new object of class '<em>Dynamic Resource Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Dynamic Resource Descriptor</em>'.
	 * @generated
	 */
	DynamicResourceDescriptor createDynamicResourceDescriptor();

	/**
	 * Returns a new object of class '<em>Generated Resource Descriptor</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Generated Resource Descriptor</em>'.
	 * @generated
	 */
	GeneratedResourceDescriptor createGeneratedResourceDescriptor();

	/**
	 * Returns a new object of class '<em>Serialization Option</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Serialization Option</em>'.
	 * @generated
	 */
	SerializationOption createSerializationOption();

	/**
	 * Returns a new object of class '<em>Option Key</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Option Key</em>'.
	 * @generated
	 */
	OptionKey createOptionKey();

	/**
	 * Returns a new object of class '<em>Namespace URI Formatter</em>'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return a new object of class '<em>Namespace URI Formatter</em>'.
	 * @generated
	 */
	NamespaceURIFormatter createNamespaceURIFormatter();

	/**
	 * Returns the package supported by this factory.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the package supported by this factory.
	 * @generated
	 */
	EModelPackage getEModelPackage();

} //EModelFactory
