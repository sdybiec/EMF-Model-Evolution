/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.URI;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Generated EPackage Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getGenModelURI <em>Gen Model URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getPackageImplClassName <em>Package Impl Class Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getResourceFactoryImplClassName <em>Resource Factory Impl Class Name</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getGeneratedEPackageDescriptor()
 * @model
 * @generated
 */
public interface GeneratedEPackageDescriptor extends VersionedEPackageDescriptor {
	/**
	 * Returns the value of the '<em><b>Gen Model URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Gen Model URI</em>' attribute.
	 * @see #setGenModelURI(URI)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getGeneratedEPackageDescriptor_GenModelURI()
	 * @model dataType="com.humanfactor.emf.emodel.URI"
	 * @generated
	 */
	URI getGenModelURI();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getGenModelURI <em>Gen Model URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Gen Model URI</em>' attribute.
	 * @see #getGenModelURI()
	 * @generated
	 */
	void setGenModelURI(URI value);

	/**
	 * Returns the value of the '<em><b>Package Impl Class Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Package Impl Class Name</em>' attribute.
	 * @see #setPackageImplClassName(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getGeneratedEPackageDescriptor_PackageImplClassName()
	 * @model derived="true"
	 * @generated
	 */
	String getPackageImplClassName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getPackageImplClassName <em>Package Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Package Impl Class Name</em>' attribute.
	 * @see #getPackageImplClassName()
	 * @generated
	 */
	void setPackageImplClassName(String value);

	/**
	 * Returns the value of the '<em><b>Resource Factory Impl Class Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Resource Factory Impl Class Name</em>' attribute.
	 * @see #setResourceFactoryImplClassName(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getGeneratedEPackageDescriptor_ResourceFactoryImplClassName()
	 * @model
	 * @generated
	 */
	String getResourceFactoryImplClassName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor#getResourceFactoryImplClassName <em>Resource Factory Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Resource Factory Impl Class Name</em>' attribute.
	 * @see #getResourceFactoryImplClassName()
	 * @generated
	 */
	void setResourceFactoryImplClassName(String value);

} // GeneratedEPackageDescriptor
