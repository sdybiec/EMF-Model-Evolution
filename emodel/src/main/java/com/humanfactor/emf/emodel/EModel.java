/**
 */
package com.humanfactor.emf.emodel;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import java.util.Map;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>EModel</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.EModel#getVersionId <em>Version Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModel#getDependentEPackages <em>Dependent EPackages</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModel#getResourceDescriptor <em>Resource Descriptor</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.EModel#getMigrator <em>Migrator</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getEModel()
 * @model
 * @generated
 */
public interface EModel extends EObject {
	/**
	 * Returns the value of the '<em><b>Version Id</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Version Id</em>' attribute.
	 * @see #setVersionId(VersionIdentifier)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModel_VersionId()
	 * @model dataType="com.humanfactor.emf.emodel.VersionIdentifier"
	 * @generated
	 */
	VersionIdentifier getVersionId();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.EModel#getVersionId <em>Version Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Version Id</em>' attribute.
	 * @see #getVersionId()
	 * @generated
	 */
	void setVersionId(VersionIdentifier value);

	/**
	 * Returns the value of the '<em><b>Dependent EPackages</b></em>' reference list.
	 * The list contents are of type {@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor}.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEModel <em>EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Dependent EPackages</em>' reference list.
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModel_DependentEPackages()
	 * @see com.humanfactor.emf.emodel.VersionedEPackageDescriptor#getEModel
	 * @model opposite="eModel"
	 * @generated
	 */
	EList<VersionedEPackageDescriptor> getDependentEPackages();

	/**
	 * Returns the value of the '<em><b>Resource Descriptor</b></em>' reference.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.ResourceDescriptor#getEModel <em>EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Resource Descriptor</em>' reference.
	 * @see #setResourceDescriptor(ResourceDescriptor)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModel_ResourceDescriptor()
	 * @see com.humanfactor.emf.emodel.ResourceDescriptor#getEModel
	 * @model opposite="eModel"
	 * @generated
	 */
	ResourceDescriptor getResourceDescriptor();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.EModel#getResourceDescriptor <em>Resource Descriptor</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Resource Descriptor</em>' reference.
	 * @see #getResourceDescriptor()
	 * @generated
	 */
	void setResourceDescriptor(ResourceDescriptor value);

	/**
	 * Returns the value of the '<em><b>Migrator</b></em>' containment reference.
	 * It is bidirectional and its opposite is '{@link com.humanfactor.emf.emodel.Migrator#getSourceEModel <em>Source EModel</em>}'.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Migrator</em>' containment reference.
	 * @see #setMigrator(Migrator)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getEModel_Migrator()
	 * @see com.humanfactor.emf.emodel.Migrator#getSourceEModel
	 * @model opposite="sourceEModel" containment="true"
	 * @generated
	 */
	Migrator getMigrator();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.EModel#getMigrator <em>Migrator</em>}' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Migrator</em>' containment reference.
	 * @see #getMigrator()
	 * @generated
	 */
	void setMigrator(Migrator value);

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model kind="operation"
	 * @generated
	 */
	VersionedEPackageDescriptor getRootEPackage();

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model kind="operation" dataType="com.humanfactor.emf.emodel.Map"
	 * @generated
	 */
	Map<Object, Object> getLoadOptions();

} // EModel
