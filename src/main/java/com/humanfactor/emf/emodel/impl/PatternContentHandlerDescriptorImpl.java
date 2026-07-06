package com.humanfactor.emf.emodel.impl;

import java.util.regex.Pattern;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;

/**
 * Implementation of {@link PatternContentHandlerDescriptor}.
 */
public class PatternContentHandlerDescriptorImpl extends ContentHandlerDescriptorImpl
		implements PatternContentHandlerDescriptor {

	protected static final Pattern NS_URI_PATTERN_EDEFAULT = null;
	protected Pattern nsURIPattern = NS_URI_PATTERN_EDEFAULT;

	protected PatternContentHandlerDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.PATTERN_CONTENT_HANDLER_DESCRIPTOR;
	}

	public Pattern getNsURIPattern() {
		return nsURIPattern;
	}

	public void setNsURIPattern(Pattern newNsURIPattern) {
		Pattern oldNsURIPattern = nsURIPattern;
		nsURIPattern = newNsURIPattern;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET,
					EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN, oldNsURIPattern, nsURIPattern));
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
			return getNsURIPattern();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
			setNsURIPattern((Pattern) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
			setNsURIPattern(NS_URI_PATTERN_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
			return NS_URI_PATTERN_EDEFAULT == null ? nsURIPattern != null
					: !NS_URI_PATTERN_EDEFAULT.equals(nsURIPattern);
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (nsURIPattern: ").append(nsURIPattern).append(')');
		return result.toString();
	}
}
