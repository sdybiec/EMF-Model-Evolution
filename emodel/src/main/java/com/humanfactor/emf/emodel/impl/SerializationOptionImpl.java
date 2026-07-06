/**
 * <copyright>
 * </copyright>
 *
 * $Id: SerializationOptionImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.SerializationOption;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Serialization Option</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.SerializationOptionImpl#getKey <em>Key</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.SerializationOptionImpl#getValue <em>Value</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.SerializationOptionImpl#getValueObject <em>Value Object</em>}</li>
 * </ul>
 *
 * @generated
 */
public class SerializationOptionImpl extends EObjectImpl implements SerializationOption {
	/**
	 * The cached value of the '{@link #getKey() <em>Key</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getKey()
	 * @generated
	 * @ordered
	 */
	protected OptionKey key;

	/**
	 * The default value of the '{@link #getValue() <em>Value</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getValue()
	 * @generated
	 * @ordered
	 */
	protected static final String VALUE_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getValue() <em>Value</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getValue()
	 * @generated
	 * @ordered
	 */
	protected String value = VALUE_EDEFAULT;

	/**
	 * The default value of the '{@link #getValueObject() <em>Value Object</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getValueObject()
	 * @generated
	 * @ordered
	 */
	protected static final Object VALUE_OBJECT_EDEFAULT = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected SerializationOptionImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.SERIALIZATION_OPTION;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public OptionKey getKey() {
		if (key != null && key.eIsProxy()) {
			InternalEObject oldKey = (InternalEObject)key;
			key = (OptionKey)eResolveProxy(oldKey);
			if (key != oldKey) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.SERIALIZATION_OPTION__KEY, oldKey, key));
			}
		}
		return key;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public OptionKey basicGetKey() {
		return key;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setKey(OptionKey newKey) {
		OptionKey oldKey = key;
		key = newKey;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.SERIALIZATION_OPTION__KEY, oldKey, key));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getValue() {
		return value;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setValue(String newValue) {
		String oldValue = value;
		value = newValue;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.SERIALIZATION_OPTION__VALUE, oldValue, value));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public Object getValueObject() {
		Object optionValue;
		String stringValue = getValue();
		OptionDataType dataType = getKey().getDataType();
		switch (dataType.getValue()) {
		case OptionDataType.BOOLEAN_VALUE:
			optionValue = Boolean.valueOf(stringValue);
			break;
		case OptionDataType.INTEGER_VALUE:
			optionValue = Integer.valueOf(stringValue);
			break;
		case OptionDataType.STRING_VALUE:
			optionValue = stringValue;
			break;
		default:
			optionValue = stringValue;
		}
		return optionValue;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.SERIALIZATION_OPTION__KEY:
				if (resolve) return getKey();
				return basicGetKey();
			case EModelPackage.SERIALIZATION_OPTION__VALUE:
				return getValue();
			case EModelPackage.SERIALIZATION_OPTION__VALUE_OBJECT:
				return getValueObject();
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
			case EModelPackage.SERIALIZATION_OPTION__KEY:
				setKey((OptionKey)newValue);
				return;
			case EModelPackage.SERIALIZATION_OPTION__VALUE:
				setValue((String)newValue);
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
			case EModelPackage.SERIALIZATION_OPTION__KEY:
				setKey((OptionKey)null);
				return;
			case EModelPackage.SERIALIZATION_OPTION__VALUE:
				setValue(VALUE_EDEFAULT);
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
			case EModelPackage.SERIALIZATION_OPTION__KEY:
				return key != null;
			case EModelPackage.SERIALIZATION_OPTION__VALUE:
				return VALUE_EDEFAULT == null ? value != null : !VALUE_EDEFAULT.equals(value);
			case EModelPackage.SERIALIZATION_OPTION__VALUE_OBJECT:
				return VALUE_OBJECT_EDEFAULT == null ? getValueObject() != null : !VALUE_OBJECT_EDEFAULT.equals(getValueObject());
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
		result.append(" (value: ");
		result.append(value);
		result.append(')');
		return result.toString();
	}

} //SerializationOptionImpl
