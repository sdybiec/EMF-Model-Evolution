package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.util.EObjectContainmentEList;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.SerializationOption;

/**
 * Abstract implementation of {@link ResourceDescriptor}.
 */
public abstract class ResourceDescriptorImpl extends EObjectImpl implements ResourceDescriptor {

	protected static final String CONTENT_TYPE_EDEFAULT = null;
	protected String contentType = CONTENT_TYPE_EDEFAULT;

	protected static final String EXTENSION_EDEFAULT = null;
	protected String extension = EXTENSION_EDEFAULT;

	protected static final Resource.Factory.Descriptor FACTORY_DESCRIPTOR_EDEFAULT = null;
	protected Resource.Factory.Descriptor factoryDescriptor = FACTORY_DESCRIPTOR_EDEFAULT;
	protected boolean factoryDescriptorESet;

	protected EModel eModel;

	protected EList<SerializationOption> serializationOptions;

	protected ResourceDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.RESOURCE_DESCRIPTOR;
	}

	public String getContentType() {
		return contentType;
	}

	public void setContentType(String newContentType) {
		String oldContentType = contentType;
		contentType = newContentType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE,
					oldContentType, contentType));
	}

	public String getExtension() {
		return extension;
	}

	public void setExtension(String newExtension) {
		String oldExtension = extension;
		extension = newExtension;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION,
					oldExtension, extension));
	}

	public Resource.Factory.Descriptor getFactoryDescriptor() {
		return factoryDescriptor;
	}

	public void setFactoryDescriptor(Resource.Factory.Descriptor newFactoryDescriptor) {
		Resource.Factory.Descriptor oldFactoryDescriptor = factoryDescriptor;
		factoryDescriptor = newFactoryDescriptor;
		boolean oldFactoryDescriptorESet = factoryDescriptorESet;
		factoryDescriptorESet = true;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR,
					oldFactoryDescriptor, factoryDescriptor, !oldFactoryDescriptorESet));
	}

	public void unsetFactoryDescriptor() {
		Resource.Factory.Descriptor oldFactoryDescriptor = factoryDescriptor;
		boolean oldFactoryDescriptorESet = factoryDescriptorESet;
		factoryDescriptor = FACTORY_DESCRIPTOR_EDEFAULT;
		factoryDescriptorESet = false;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.UNSET,
					EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR, oldFactoryDescriptor,
					FACTORY_DESCRIPTOR_EDEFAULT, oldFactoryDescriptorESet));
	}

	public boolean isSetFactoryDescriptor() {
		return factoryDescriptorESet;
	}

	public EModel getEModel() {
		if (eModel != null && eModel.eIsProxy()) {
			InternalEObject oldEModel = (InternalEObject) eModel;
			eModel = (EModel) eResolveProxy(oldEModel);
			if (eModel != oldEModel) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL,
							oldEModel, eModel));
			}
		}
		return eModel;
	}

	public EModel basicGetEModel() {
		return eModel;
	}

	public NotificationChain basicSetEModel(EModel newEModel, NotificationChain msgs) {
		EModel oldEModel = eModel;
		eModel = newEModel;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET,
					EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, oldEModel, newEModel);
			if (msgs == null)
				msgs = notification;
			else
				msgs.add(notification);
		}
		return msgs;
	}

	public void setEModel(EModel newEModel) {
		if (newEModel != eModel) {
			NotificationChain msgs = null;
			if (eModel != null)
				msgs = ((InternalEObject) eModel).eInverseRemove(this, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR,
						EModel.class, msgs);
			if (newEModel != null)
				msgs = ((InternalEObject) newEModel).eInverseAdd(this, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR,
						EModel.class, msgs);
			msgs = basicSetEModel(newEModel, msgs);
			if (msgs != null)
				msgs.dispatch();
		} else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, newEModel,
					newEModel));
	}

	public EList<SerializationOption> getSerializationOptions() {
		if (serializationOptions == null) {
			serializationOptions = new EObjectContainmentEList<SerializationOption>(SerializationOption.class, this,
					EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS);
		}
		return serializationOptions;
	}

	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
			if (eModel != null)
				msgs = ((InternalEObject) eModel).eInverseRemove(this, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR,
						EModel.class, msgs);
			return basicSetEModel((EModel) otherEnd, msgs);
		}
		return super.eInverseAdd(otherEnd, featureID, msgs);
	}

	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
			return basicSetEModel(null, msgs);
		case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
			return ((InternalEList<?>) getSerializationOptions()).basicRemove(otherEnd, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE:
			return getContentType();
		case EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION:
			return getExtension();
		case EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR:
			return getFactoryDescriptor();
		case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
			if (resolve)
				return getEModel();
			return basicGetEModel();
		case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
			return getSerializationOptions();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE:
			setContentType((String) newValue);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION:
			setExtension((String) newValue);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR:
			setFactoryDescriptor((Resource.Factory.Descriptor) newValue);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
			setEModel((EModel) newValue);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
			getSerializationOptions().clear();
			getSerializationOptions().addAll((java.util.Collection<? extends SerializationOption>) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE:
			setContentType(CONTENT_TYPE_EDEFAULT);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION:
			setExtension(EXTENSION_EDEFAULT);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR:
			unsetFactoryDescriptor();
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
			setEModel((EModel) null);
			return;
		case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
			getSerializationOptions().clear();
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE:
			return CONTENT_TYPE_EDEFAULT == null ? contentType != null : !CONTENT_TYPE_EDEFAULT.equals(contentType);
		case EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION:
			return EXTENSION_EDEFAULT == null ? extension != null : !EXTENSION_EDEFAULT.equals(extension);
		case EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR:
			return isSetFactoryDescriptor();
		case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
			return eModel != null;
		case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
			return serializationOptions != null && !serializationOptions.isEmpty();
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (contentType: ").append(contentType);
		result.append(", extension: ").append(extension);
		result.append(", factoryDescriptor: ");
		if (factoryDescriptorESet)
			result.append(factoryDescriptor);
		else
			result.append("<unset>");
		result.append(')');
		return result.toString();
	}
}
