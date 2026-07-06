/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.PatternContentHandlerDescriptor;

import java.util.regex.Pattern;

import org.eclipse.emf.common.notify.Notification;

import org.eclipse.emf.ecore.EClass;

import org.eclipse.emf.ecore.impl.ENotificationImpl;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Pattern Content Handler Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.PatternContentHandlerDescriptorImpl#getNsURIPattern <em>Ns URI Pattern</em>}</li>
 * </ul>
 *
 * @generated
 */
public class PatternContentHandlerDescriptorImpl extends ContentHandlerDescriptorImpl implements PatternContentHandlerDescriptor {
	/**
	 * The default value of the '{@link #getNsURIPattern() <em>Ns URI Pattern</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURIPattern()
	 * @generated
	 * @ordered
	 */
	protected static final Pattern NS_URI_PATTERN_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getNsURIPattern() <em>Ns URI Pattern</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURIPattern()
	 * @generated
	 * @ordered
	 */
	protected Pattern nsURIPattern = NS_URI_PATTERN_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected PatternContentHandlerDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.PATTERN_CONTENT_HANDLER_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public Pattern getNsURIPattern() {
		return nsURIPattern;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setNsURIPattern(Pattern newNsURIPattern) {
		Pattern oldNsURIPattern = nsURIPattern;
		nsURIPattern = newNsURIPattern;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN, oldNsURIPattern, nsURIPattern));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
				return getNsURIPattern();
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
			case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
				setNsURIPattern((Pattern)newValue);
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
			case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
				setNsURIPattern(NS_URI_PATTERN_EDEFAULT);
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
			case EModelPackage.PATTERN_CONTENT_HANDLER_DESCRIPTOR__NS_URI_PATTERN:
				return NS_URI_PATTERN_EDEFAULT == null ? nsURIPattern != null : !NS_URI_PATTERN_EDEFAULT.equals(nsURIPattern);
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
		result.append(" (nsURIPattern: ");
		result.append(nsURIPattern);
		result.append(')');
		return result.toString();
	}

} //PatternContentHandlerDescriptorImpl
