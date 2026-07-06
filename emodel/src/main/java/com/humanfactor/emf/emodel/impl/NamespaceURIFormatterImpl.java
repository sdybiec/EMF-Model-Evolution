/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.NamespaceURIFormatter;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import org.eclipse.emf.common.notify.Notification;

import org.eclipse.emf.common.util.URI;

import org.eclipse.emf.ecore.EClass;

import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Namespace URI Formatter</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.NamespaceURIFormatterImpl#getNsURIFormat <em>Ns URI Format</em>}</li>
 * </ul>
 *
 * @generated
 */
public class NamespaceURIFormatterImpl extends EObjectImpl implements NamespaceURIFormatter {
	/**
	 * The default value of the '{@link #getNsURIFormat() <em>Ns URI Format</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURIFormat()
	 * @generated
	 * @ordered
	 */
	protected static final String NS_URI_FORMAT_EDEFAULT = "{0}/{1}/{2}";

	/**
	 * The cached value of the '{@link #getNsURIFormat() <em>Ns URI Format</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURIFormat()
	 * @generated
	 * @ordered
	 */
	protected String nsURIFormat = NS_URI_FORMAT_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected NamespaceURIFormatterImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.NAMESPACE_URI_FORMATTER;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getNsURIFormat() {
		return nsURIFormat;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setNsURIFormat(String newNsURIFormat) {
		String oldNsURIFormat = nsURIFormat;
		nsURIFormat = newNsURIFormat;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT, oldNsURIFormat, nsURIFormat));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public URI formatURI(String schemeAndHost, VersionIdentifier versionId, String packageId) throws VersionedEPackageException {
		String uriString = java.text.MessageFormat.format(getNsURIFormat(),
			new Object[] { schemeAndHost, packageId, versionId });
		return URI.createURI(uriString);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
				return getNsURIFormat();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
				setNsURIFormat((String)newValue);
				return;
		}
		super.eSet(featureID, newValue);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
			case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
				setNsURIFormat(NS_URI_FORMAT_EDEFAULT);
				return;
		}
		super.eUnset(featureID);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case EModelPackage.NAMESPACE_URI_FORMATTER__NS_URI_FORMAT:
				return NS_URI_FORMAT_EDEFAULT == null ? nsURIFormat != null : !NS_URI_FORMAT_EDEFAULT.equals(nsURIFormat);
		}
		return super.eIsSet(featureID);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (nsURIFormat: ");
		result.append(nsURIFormat);
		result.append(')');
		return result.toString();
	}

} //NamespaceURIFormatterImpl
