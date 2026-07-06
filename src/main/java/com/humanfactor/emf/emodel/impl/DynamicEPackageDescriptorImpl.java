package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;

/**
 * Implementation of {@link DynamicEPackageDescriptor}.
 */
public class DynamicEPackageDescriptorImpl extends VersionedEPackageDescriptorImpl implements DynamicEPackageDescriptor {

	protected static final URI ECORE_FILE_URI_EDEFAULT = null;
	protected URI ecoreFileURI = ECORE_FILE_URI_EDEFAULT;

	protected DynamicEPackageDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.DYNAMIC_EPACKAGE_DESCRIPTOR;
	}

	public URI getEcoreFileURI() {
		return ecoreFileURI;
	}

	public void setEcoreFileURI(URI newEcoreFileURI) {
		URI oldEcoreFileURI = ecoreFileURI;
		ecoreFileURI = newEcoreFileURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI,
					oldEcoreFileURI, ecoreFileURI));
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
			return getEcoreFileURI();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
			setEcoreFileURI((URI) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
			setEcoreFileURI(ECORE_FILE_URI_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_EPACKAGE_DESCRIPTOR__ECORE_FILE_URI:
			return ECORE_FILE_URI_EDEFAULT == null ? ecoreFileURI != null : !ECORE_FILE_URI_EDEFAULT.equals(ecoreFileURI);
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (ecoreFileURI: ").append(ecoreFileURI).append(')');
		return result.toString();
	}
}
