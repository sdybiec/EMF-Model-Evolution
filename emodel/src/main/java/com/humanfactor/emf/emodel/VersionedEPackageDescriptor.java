/**
 */
package com.humanfactor.emf.emodel;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Versioned EPackage Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getVersionId <em>Version Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getNsURI <em>Ns URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#isDeclaredPackageExtension <em>Declared Package Extension</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEPackage <em>EPackage</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEModel <em>EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getProjectName <em>Project Name</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor()
 * @model abstract="true"
 * @generated NOT
 */
public interface VersionedEPackageDescriptor extends EObject, EPackage.Descriptor {
	/**
	 * Returns the value of the '<em><b>Version Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Version Id</em>' attribute.
	 * @see #setVersionId(VersionIdentifier)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor_VersionId()
	 * @model dataType="com.humanfactor.emf.emodel.VersionIdentifier"
	 * @generated
	 */
	VersionIdentifier getVersionId();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getVersionId <em>Version Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Version Id</em>' attribute.
	 * @see #getVersionId()
	 * @generated
	 */
	void setVersionId(VersionIdentifier value);

	/**
	 * Returns the value of the '<em><b>Ns URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Ns URI</em>' attribute.
	 * @see #setNsURI(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor_NsURI()
	 * @model
	 * @generated
	 */
	String getNsURI();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getNsURI <em>Ns URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Ns URI</em>' attribute.
	 * @see #getNsURI()
	 * @generated
	 */
	void setNsURI(String value);

	/**
	 * Returns the value of the '<em><b>Declared Package Extension</b></em>' attribute.
	 * The default value is <code>"false"</code>.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Declared Package Extension</em>' attribute.
	 * @see #setDeclaredPackageExtension(boolean)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor_DeclaredPackageExtension()
	 * @model default="false"
	 * @generated
	 */
	boolean isDeclaredPackageExtension();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#isDeclaredPackageExtension <em>Declared Package Extension</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Declared Package Extension</em>' attribute.
	 * @see #isDeclaredPackageExtension()
	 * @generated
	 */
	void setDeclaredPackageExtension(boolean value);

	/**
	 * Returns the value of the '<em><b>EPackage</b></em>' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>EPackage</em>' reference.
	 * @see #setEPackage(EPackage)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor_EPackage()
	 * @model required="true" transient="true"
	 * @generated
	 */
	EPackage getEPackage();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEPackage <em>EPackage</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>EPackage</em>' reference.
	 * @see #getEPackage()
	 * @generated
	 */
	void setEPackage(EPackage value);

	/**
	 * Returns the value of the '<em><b>EModel</b></em>' reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.EModel}.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.EModel#getDependentEPackages <em>Dependent EPackages</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>EModel</em>' reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor_EModel()
	 * @see com.humanfactor.emf.emodel.EModel#getDependentEPackages
	 * @model opposite="dependentEPackages"
	 * @generated
	 */
	EList<EModel> getEModel();

	/**
	 * Returns the value of the '<em><b>Project Name</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Project Name</em>' attribute.
	 * @see #setProjectName(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getVersionedEPackageDescriptor_ProjectName()
	 * @model
	 * @generated
	 */
	String getProjectName();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getProjectName <em>Project Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Project Name</em>' attribute.
	 * @see #getProjectName()
	 * @generated
	 */
	void setProjectName(String value);

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model exceptions="com.humanfactor.emf.emodel.VersionedEPackageException"
	 * @generated
	 */
	EPackage loadEPackage() throws VersionedEPackageException;

} // VersionedEPackageDescriptor
