package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;

import com.humanfactor.emf.emodel.DynamicResourceDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.ResourceType;

/**
 * Implementation of {@link DynamicResourceDescriptor}.
 */
public class DynamicResourceDescriptorImpl extends ResourceDescriptorImpl implements DynamicResourceDescriptor {

	protected static final ResourceType TYPE_EDEFAULT = ResourceType.XML;
	protected ResourceType type = TYPE_EDEFAULT;

	protected DynamicResourceDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.DYNAMIC_RESOURCE_DESCRIPTOR;
	}

	public ResourceType getType() {
		return type;
	}

	public void setType(ResourceType newType) {
		ResourceType oldType = type;
		type = newType == null ? TYPE_EDEFAULT : newType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE,
					oldType, type));
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
			return getType();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
			setType((ResourceType) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
			setType(TYPE_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
			return type != TYPE_EDEFAULT;
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (type: ").append(type).append(')');
		return result.toString();
	}
}
