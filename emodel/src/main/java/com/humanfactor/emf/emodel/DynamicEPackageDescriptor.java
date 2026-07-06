/**
 */
package com.humanfactor.emf.emodel;

import org.eclipse.emf.common.util.URI;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Dynamic EPackage Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.DynamicEPackageDescriptor#getEcoreFileURI <em>Ecore File URI</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getDynamicEPackageDescriptor()
 * @model
 * @generated
 */
public interface DynamicEPackageDescriptor extends VersionedEPackageDescriptor {
	/**
	 * Returns the value of the '<em><b>Ecore File URI</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Ecore File URI</em>' attribute.
	 * @see #setEcoreFileURI(URI)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getDynamicEPackageDescriptor_EcoreFileURI()
	 * @model dataType="com.humanfactor.emf.emodel.URI"
	 * @generated
	 */
	URI getEcoreFileURI();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.DynamicEPackageDescriptor#getEcoreFileURI <em>Ecore File URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Ecore File URI</em>' attribute.
	 * @see #getEcoreFileURI()
	 * @generated
	 */
	void setEcoreFileURI(URI value);

} // DynamicEPackageDescriptor
