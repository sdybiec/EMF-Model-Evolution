/**
 */
package com.humanfactor.emf.emodel;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>EPackage Evolution</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.EPackageEvolution#getPackageId <em>Package Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EPackageEvolution#getDynamicEPackageDescriptors <em>Dynamic EPackage Descriptors</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EPackageEvolution#getGeneratedEPackageDescriptors <em>Generated EPackage Descriptors</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EPackageEvolution#getNsURIFormatter <em>Ns URI Formatter</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getEPackageEvolution()
 * @model
 * @generated
 */
public interface EPackageEvolution extends EObject {
	/**
	 * Returns the value of the '<em><b>Package Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Package Id</em>' attribute.
	 * @see #setPackageId(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEPackageEvolution_PackageId()
	 * @model
	 * @generated
	 */
	String getPackageId();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.EPackageEvolution#getPackageId <em>Package Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Package Id</em>' attribute.
	 * @see #getPackageId()
	 * @generated
	 */
	void setPackageId(String value);

	/**
	 * Returns the value of the '<em><b>Dynamic EPackage Descriptors</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.DynamicEPackageDescriptor}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Dynamic EPackage Descriptors</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEPackageEvolution_DynamicEPackageDescriptors()
	 * @model containment="true"
	 * @generated
	 */
	EList<DynamicEPackageDescriptor> getDynamicEPackageDescriptors();

	/**
	 * Returns the value of the '<em><b>Generated EPackage Descriptors</b></em>' containment reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.GeneratedEPackageDescriptor}.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Generated EPackage Descriptors</em>' containment reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEPackageEvolution_GeneratedEPackageDescriptors()
	 * @model containment="true"
	 * @generated
	 */
	EList<GeneratedEPackageDescriptor> getGeneratedEPackageDescriptors();

	/**
	 * Returns the value of the '<em><b>Ns URI Formatter</b></em>' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Ns URI Formatter</em>' containment reference.
	 * @see #setNsURIFormatter(NamespaceURIFormatter)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEPackageEvolution_NsURIFormatter()
	 * @model containment="true"
	 * @generated
	 */
	NamespaceURIFormatter getNsURIFormatter();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.EPackageEvolution#getNsURIFormatter <em>Ns URI Formatter</em>}' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Ns URI Formatter</em>' containment reference.
	 * @see #getNsURIFormatter()
	 * @generated
	 */
	void setNsURIFormatter(NamespaceURIFormatter value);

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model exceptions="com.humanfactor.emf.emodel.VersionedEPackageException" versionIdDataType="com.humanfactor.emf.emodel.VersionIdentifier"
	 * @generated
	 */
	VersionedEPackageDescriptor findEPackageDescriptor(VersionIdentifier versionId, EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException;

} // EPackageEvolution
