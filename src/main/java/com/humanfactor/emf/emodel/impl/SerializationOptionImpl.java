package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.SerializationOption;

/**
 * Implementation of {@link SerializationOption}.
 */
public class SerializationOptionImpl extends EObjectImpl implements SerializationOption {

	protected OptionKey key;

	protected static final String VALUE_EDEFAULT = null;
	protected String value = VALUE_EDEFAULT;

	protected SerializationOptionImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.SERIALIZATION_OPTION;
	}

	public OptionKey getKey() {
		if (key != null && key.eIsProxy()) {
			InternalEObject oldKey = (InternalEObject) key;
			key = (OptionKey) eResolveProxy(oldKey);
			if (key != oldKey) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.SERIALIZATION_OPTION__KEY,
							oldKey, key));
			}
		}
		return key;
	}

	public OptionKey basicGetKey() {
		return key;
	}

	public void setKey(OptionKey newKey) {
		OptionKey oldKey = key;
		key = newKey;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.SERIALIZATION_OPTION__KEY, oldKey, key));
	}

	public String getValue() {
		return value;
	}

	public void setValue(String newValue) {
		String oldValue = value;
		value = newValue;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.SERIALIZATION_OPTION__VALUE, oldValue,
					value));
	}

	/**
	 * Derived. TODO Phase 6: coerce {@link #getValue()} to the key's data type.
	 */
	public Object getValueObject() {
		return null;
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.SERIALIZATION_OPTION__KEY:
			if (resolve)
				return getKey();
			return basicGetKey();
		case EModelPackage.SERIALIZATION_OPTION__VALUE:
			return getValue();
		case EModelPackage.SERIALIZATION_OPTION__VALUE_OBJECT:
			return getValueObject();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.SERIALIZATION_OPTION__KEY:
			setKey((OptionKey) newValue);
			return;
		case EModelPackage.SERIALIZATION_OPTION__VALUE:
			setValue((String) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.SERIALIZATION_OPTION__KEY:
			setKey((OptionKey) null);
			return;
		case EModelPackage.SERIALIZATION_OPTION__VALUE:
			setValue(VALUE_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.SERIALIZATION_OPTION__KEY:
			return key != null;
		case EModelPackage.SERIALIZATION_OPTION__VALUE:
			return VALUE_EDEFAULT == null ? value != null : !VALUE_EDEFAULT.equals(value);
		case EModelPackage.SERIALIZATION_OPTION__VALUE_OBJECT:
			return getValueObject() != null;
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (value: ").append(value).append(')');
		return result.toString();
	}
}
