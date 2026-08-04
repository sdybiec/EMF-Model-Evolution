/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.epackage.util.EPackageUtil;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.eclipse.emf.common.notify.Notification;

import org.eclipse.emf.common.util.URI;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EPackage;

import org.eclipse.emf.ecore.impl.ENotificationImpl;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Dynamic EPackage Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.DynamicEPackageDescriptorImpl#getEcoreFileURI <em>Ecore File URI</em>}</li>
 * </ul>
 *
 * @generated
 */
public class DynamicEPackageDescriptorImpl extends VersionedEPackageDescriptorImpl implements DynamicEPackageDescriptor {
	/**
	 * The default value of the '{@link #getEcoreFileURI() <em>Ecore File URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getEcoreFileURI()
	 * @generated
	 * @ordered
	 */
	protected static final URI ECORE_FILE_URI_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getEcoreFileURI() <em>Ecore File URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getEcoreFileURI()
	 * @generated
	 * @ordered
	 */
	protected URI ecoreFileURI = ECORE_FILE_URI_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected DynamicEPackageDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.DYNAMIC_EPACKAGE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public URI getEcoreFileURI() {
		return ecoreFileURI;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setEcoreFileURI(URI newEcoreFileURI) {
		URI oldEcoreFileURI = ecoreFileURI;
		ecoreFileURI = newEcoreFileURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI, oldEcoreFileURI, ecoreFileURI));
	}

	private static Logger logger = LoggerFactory.getLogger(DynamicEPackageDescriptorImpl.class);

	/**
	 * <!-- begin-user-doc -->
	 * Lazily resolves the dynamic {@link EPackage} from the descriptor's
	 * {@link #getEcoreFileURI() ecore file} the first time it is requested, so a
	 * scanned descriptor (which records only the ecore URI) yields a live package
	 * without an enclosing resource set having to load it first. Falls back to the
	 * stored/proxy reference if there is nothing to load.
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	@Override
	public EPackage getEPackage() {
		if (basicGetEPackage() == null && getEcoreFileURI() != null) {
			try {
				EPackage loaded = loadEPackage();
				if (loaded != null) {
					setEPackage(loaded);
				}
			} catch (VersionedEPackageException e) {
				// Handled: a scanned descriptor whose ecore cannot be resolved in the current context falls
				// back to the stored/proxy reference below. This is a degraded-but-recovered outcome (common
				// and expected during a broad standalone registry scan), so it is a warning, not an error.
				logger.warn("Could not eagerly load dynamic EPackage from '" + getEcoreFileURI()
						+ "'; using the stored reference. Cause: " + e.getMessage());
			}
		}
		return super.getEPackage();
	}

	/**
	 * <!-- begin-user-doc -->
	 * Loads (but does not cache) the dynamic {@link EPackage} from the descriptor's
	 * ecore file.
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	@Override
	public EPackage loadEPackage() throws VersionedEPackageException {
		URI ecoreURI = getEcoreFileURI();
		if (ecoreURI == null) {
			return null;
		}
		try {
			return EPackageUtil.loadEcoreFile(ecoreURI);
		} catch (IOException e) {
			throw new VersionedEPackageException("Unable to load ecore file '" + ecoreURI + "'", e);
		}
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
				return getEcoreFileURI();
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
			case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
				setEcoreFileURI((URI)newValue);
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
			case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
				setEcoreFileURI(ECORE_FILE_URI_EDEFAULT);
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
			case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
				return ECORE_FILE_URI_EDEFAULT == null ? ecoreFileURI != null : !ECORE_FILE_URI_EDEFAULT.equals(ecoreFileURI);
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
		result.append(" (ecoreFileURI: ");
		result.append(ecoreFileURI);
		result.append(')');
		return result.toString();
	}

} //DynamicEPackageDescriptorImpl
