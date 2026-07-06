package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.FixedContentHandlerDescriptor;

/**
 * Implementation of {@link FixedContentHandlerDescriptor}.
 */
public class FixedContentHandlerDescriptorImpl extends ContentHandlerDescriptorImpl
		implements FixedContentHandlerDescriptor {

	protected static final String NS_URI_EDEFAULT = null;
	protected String nsURI = NS_URI_EDEFAULT;

	protected FixedContentHandlerDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.FIXED_CONTENT_HANDLER_DESCRIPTOR;
	}

	public String getNsURI() {
		return nsURI;
	}

	public void setNsURI(String newNsURI) {
		String oldNsURI = nsURI;
		nsURI = newNsURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI,
					oldNsURI, nsURI));
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI:
			return getNsURI();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI:
			setNsURI((String) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI:
			setNsURI(NS_URI_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.FIXED_CONTENT_HANDLER_DESCRIPTOR__NS_URI:
			return NS_URI_EDEFAULT == null ? nsURI != null : !NS_URI_EDEFAULT.equals(nsURI);
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (nsURI: ").append(nsURI).append(')');
		return result.toString();
	}
}
