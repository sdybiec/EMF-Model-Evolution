/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelFactory;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.SerializationOption;

import java.util.Collection;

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

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Resource Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl#getContentType <em>Content Type</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl#getExtension <em>Extension</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl#getFactoryDescriptor <em>Factory Descriptor</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl#getEModel <em>EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ResourceDescriptorImpl#getSerializationOptions <em>Serialization Options</em>}</li>
 * </ul>
 *
 * @generated
 */
public abstract class ResourceDescriptorImpl extends EObjectImpl implements ResourceDescriptor {
	/**
	 * The default value of the '{@link #getContentType() <em>Content Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getContentType()
	 * @generated
	 * @ordered
	 */
	protected static final String CONTENT_TYPE_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getContentType() <em>Content Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getContentType()
	 * @generated
	 * @ordered
	 */
	protected String contentType = CONTENT_TYPE_EDEFAULT;

	/**
	 * The default value of the '{@link #getExtension() <em>Extension</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getExtension()
	 * @generated
	 * @ordered
	 */
	protected static final String EXTENSION_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getExtension() <em>Extension</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getExtension()
	 * @generated
	 * @ordered
	 */
	protected String extension = EXTENSION_EDEFAULT;

	/**
	 * The default value of the '{@link #getFactoryDescriptor() <em>Factory Descriptor</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getFactoryDescriptor()
	 * @generated
	 * @ordered
	 */
	protected static final Resource.Factory.Descriptor FACTORY_DESCRIPTOR_EDEFAULT = (Resource.Factory.Descriptor)EModelFactory.eINSTANCE.createFromString(EModelPackage.eINSTANCE.getResourceFactoryDescriptor(), "");

	/**
	 * The cached value of the '{@link #getFactoryDescriptor() <em>Factory Descriptor</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getFactoryDescriptor()
	 * @generated
	 * @ordered
	 */
	protected Resource.Factory.Descriptor factoryDescriptor = FACTORY_DESCRIPTOR_EDEFAULT;

	/**
	 * This is true if the Factory Descriptor attribute has been set.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 * @ordered
	 */
	protected boolean factoryDescriptorESet;

	/**
	 * The cached value of the '{@link #getEModel() <em>EModel</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getEModel()
	 * @generated
	 * @ordered
	 */
	protected EModel eModel;

	/**
	 * The cached value of the '{@link #getSerializationOptions() <em>Serialization Options</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getSerializationOptions()
	 * @generated
	 * @ordered
	 */
	protected EList<SerializationOption> serializationOptions;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected ResourceDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.RESOURCE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getContentType() {
		return contentType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setContentType(String newContentType) {
		String oldContentType = contentType;
		contentType = newContentType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE, oldContentType, contentType));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getExtension() {
		return extension;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setExtension(String newExtension) {
		String oldExtension = extension;
		extension = newExtension;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION, oldExtension, extension));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public Resource.Factory.Descriptor getFactoryDescriptor() {
		return factoryDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setFactoryDescriptor(Resource.Factory.Descriptor newFactoryDescriptor) {
		Resource.Factory.Descriptor oldFactoryDescriptor = factoryDescriptor;
		factoryDescriptor = newFactoryDescriptor;
		boolean oldFactoryDescriptorESet = factoryDescriptorESet;
		factoryDescriptorESet = true;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR, oldFactoryDescriptor, factoryDescriptor, !oldFactoryDescriptorESet));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void unsetFactoryDescriptor() {
		Resource.Factory.Descriptor oldFactoryDescriptor = factoryDescriptor;
		boolean oldFactoryDescriptorESet = factoryDescriptorESet;
		factoryDescriptor = FACTORY_DESCRIPTOR_EDEFAULT;
		factoryDescriptorESet = false;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.UNSET, EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR, oldFactoryDescriptor, FACTORY_DESCRIPTOR_EDEFAULT, oldFactoryDescriptorESet));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public boolean isSetFactoryDescriptor() {
		return factoryDescriptorESet;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModel getEModel() {
		if (eModel != null && eModel.eIsProxy()) {
			InternalEObject oldEModel = (InternalEObject)eModel;
			eModel = (EModel)eResolveProxy(oldEModel);
			if (eModel != oldEModel) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, oldEModel, eModel));
			}
		}
		return eModel;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EModel basicGetEModel() {
		return eModel;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public NotificationChain basicSetEModel(EModel newEModel, NotificationChain msgs) {
		EModel oldEModel = eModel;
		eModel = newEModel;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, oldEModel, newEModel);
			if (msgs == null) msgs = notification; else msgs.add(notification);
		}
		return msgs;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setEModel(EModel newEModel) {
		if (newEModel != eModel) {
			NotificationChain msgs = null;
			if (eModel != null)
				msgs = ((InternalEObject)eModel).eInverseRemove(this, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, EModel.class, msgs);
			if (newEModel != null)
				msgs = ((InternalEObject)newEModel).eInverseAdd(this, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, EModel.class, msgs);
			msgs = basicSetEModel(newEModel, msgs);
			if (msgs != null) msgs.dispatch();
		}
		else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, newEModel, newEModel));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<SerializationOption> getSerializationOptions() {
		if (serializationOptions == null) {
			serializationOptions = new EObjectContainmentEList<SerializationOption>(SerializationOption.class, this, EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS);
		}
		return serializationOptions;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
				if (eModel != null)
					msgs = ((InternalEObject)eModel).eInverseRemove(this, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, EModel.class, msgs);
				return basicSetEModel((EModel)otherEnd, msgs);
		}
		return super.eInverseAdd(otherEnd, featureID, msgs);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
				return basicSetEModel(null, msgs);
			case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
				return ((InternalEList<?>)getSerializationOptions()).basicRemove(otherEnd, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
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
				if (resolve) return getEModel();
				return basicGetEModel();
			case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
				return getSerializationOptions();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.RESOURCE_DESCRIPTOR__CONTENT_TYPE:
				setContentType((String)newValue);
				return;
			case EModelPackage.RESOURCE_DESCRIPTOR__EXTENSION:
				setExtension((String)newValue);
				return;
			case EModelPackage.RESOURCE_DESCRIPTOR__FACTORY_DESCRIPTOR:
				setFactoryDescriptor((Resource.Factory.Descriptor)newValue);
				return;
			case EModelPackage.RESOURCE_DESCRIPTOR__EMODEL:
				setEModel((EModel)newValue);
				return;
			case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
				getSerializationOptions().clear();
				getSerializationOptions().addAll((Collection<? extends SerializationOption>)newValue);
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
				setEModel((EModel)null);
				return;
			case EModelPackage.RESOURCE_DESCRIPTOR__SERIALIZATION_OPTIONS:
				getSerializationOptions().clear();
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (contentType: ");
		result.append(contentType);
		result.append(", extension: ");
		result.append(extension);
		result.append(", factoryDescriptor: ");
		if (factoryDescriptorESet) result.append(factoryDescriptor); else result.append("<unset>");
		result.append(')');
		return result.toString();
	}

} //ResourceDescriptorImpl
