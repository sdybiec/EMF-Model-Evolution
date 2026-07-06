/**
 */
package com.humanfactor.emf.emodel;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import org.eclipse.emf.common.util.URI;

import org.eclipse.emf.ecore.EObject;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Namespace URI Formatter</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.NamespaceURIFormatter#getNsURIFormat <em>Ns URI Format</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getNamespaceURIFormatter()
 * @model
 * @generated
 */
public interface NamespaceURIFormatter extends EObject {
	/**
	 * Returns the value of the '<em><b>Ns URI Format</b></em>' attribute.
	 * The default value is <code>"{0}/{1}/{2}"</code>.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Ns URI Format</em>' attribute.
	 * @see #setNsURIFormat(String)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getNamespaceURIFormatter_NsURIFormat()
	 * @model default="{0}/{1}/{2}"
	 * @generated
	 */
	String getNsURIFormat();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.NamespaceURIFormatter#getNsURIFormat <em>Ns URI Format</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Ns URI Format</em>' attribute.
	 * @see #getNsURIFormat()
	 * @generated
	 */
	void setNsURIFormat(String value);

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @model dataType="com.humanfactor.emf.emodel.URI" exceptions="com.humanfactor.emf.emodel.VersionedEPackageException" versionIdDataType="com.humanfactor.emf.emodel.VersionIdentifier"
	 * @generated
	 */
	URI formatURI(String schemeAndHost, VersionIdentifier versionId, String packageId) throws VersionedEPackageException;

} // NamespaceURIFormatter
