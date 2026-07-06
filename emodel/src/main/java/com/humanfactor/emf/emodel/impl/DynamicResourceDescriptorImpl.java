/**
 * <copyright>
 * </copyright>
 *
 * $Id: DynamicResourceDescriptorImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.impl;

import org.apache.log4j.Logger;
import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.Resource.Factory;
import org.eclipse.emf.ecore.xmi.XMIResource;
import org.eclipse.emf.ecore.xmi.XMLResource;
import org.eclipse.emf.ecore.xmi.impl.XMIResourceFactoryImpl;
import org.eclipse.emf.ecore.xmi.impl.XMLResourceFactoryImpl;

import com.humanfactor.emf.emodel.DynamicResourceDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.ResourceType;
import com.humanfactor.emf.emodel.SerializationOption;

/**
 * <!-- begin-user-doc --> An implementation of the model object ' <em><b>Dynamic Resource Descriptor</b></em>'. <!--
 * end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.DynamicResourceDescriptorImpl#getType <em>Type</em>}</li>
 * </ul>
 *
 * @generated
 */
public class DynamicResourceDescriptorImpl extends ResourceDescriptorImpl implements DynamicResourceDescriptor {

	private static Logger logger = Logger.getLogger(DynamicResourceDescriptorImpl.class);
	/**
	 * The default value of the '{@link #getType() <em>Type</em>}' attribute. <!-- begin-user-doc --> <!-- end-user-doc
	 * -->
	 * 
	 * @see #getType()
	 * @generated
	 * @ordered
	 */
	protected static final ResourceType TYPE_EDEFAULT = ResourceType.XML;

	/**
	 * The cached value of the '{@link #getType() <em>Type</em>}' attribute. <!-- begin-user-doc --> <!-- end-user-doc
	 * -->
	 * 
	 * @see #getType()
	 * @generated
	 * @ordered
	 */
	protected ResourceType type = TYPE_EDEFAULT;

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	protected DynamicResourceDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.DYNAMIC_RESOURCE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public ResourceType getType() {
		return type;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setType(ResourceType newType) {
		ResourceType oldType = type;
		type = newType == null ? TYPE_EDEFAULT : newType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE, oldType, type));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
				return getType();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
				setType((ResourceType)newValue);
				return;
		}
		super.eSet(featureID, newValue);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
			case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
				setType(TYPE_EDEFAULT);
				return;
		}
		super.eUnset(featureID);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case EModelPackage.DYNAMIC_RESOURCE_DESCRIPTOR__TYPE:
				return type != TYPE_EDEFAULT;
		}
		return super.eIsSet(featureID);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (type: ");
		result.append(type);
		result.append(')');
		return result.toString();
	}

	@Override
	public Factory.Descriptor getFactoryDescriptor() {
		if (!isSetFactoryDescriptor()) {
			Resource.Factory.Descriptor factoryDescriptor;
			switch (getType().getValue()) {
			case ResourceType.XMI_VALUE:
				factoryDescriptor = new Resource.Factory.Descriptor() {
					public Factory createFactory() {
						return new XMIResourceFactoryImpl() {
							@Override
							public Resource createResource(URI uri) {
								XMIResource resource = (XMIResource) super.createResource(uri);
								setSaveAndLoadOptions(resource);
								return resource;
							}
						};
					}
				};
				break;
			case ResourceType.XML_VALUE:
				factoryDescriptor = new Resource.Factory.Descriptor() {
					public Factory createFactory() {
						return new XMLResourceFactoryImpl() {
							@Override
							public Resource createResource(URI uri) {
								XMLResource resource = (XMLResource) super.createResource(uri);
								setSaveAndLoadOptions(resource);
								return resource;
							}
						};
					}
				};
				break;
			default:
				logger.error("Don't know how to handle ResourceType '" + getType().getName() + "'");
				factoryDescriptor = new Resource.Factory.Descriptor() {
					public Factory createFactory() {
						return new XMIResourceFactoryImpl() {
							@Override
							public Resource createResource(URI uri) {
								XMIResource resource = (XMIResource) super.createResource(uri);
								setSaveAndLoadOptions(resource);
								return resource;
							}
						};
					}
				};

			}

			setFactoryDescriptor(factoryDescriptor);
		}

		return factoryDescriptor;
	}

	/**
	 * Applies this descriptor's serialization options to a resource the factory has
	 * just created: each {@link SerializationOption} is placed into the resource's
	 * default load and/or save options — keyed by the option key's literal and typed
	 * via {@code valueObject} — according to the key's load/save flags. Mirrors the
	 * option partitioning in {@code UpgradingResourceSet} so a resource built by this
	 * factory honours the same options.
	 */
	protected void setSaveAndLoadOptions(XMLResource resource) {
		for (SerializationOption option : getSerializationOptions()) {
			OptionKey key = option.getKey();
			if (key == null) {
				continue;
			}
			if (key.isLoadOption()) {
				resource.getDefaultLoadOptions().put(key.getLiteral(), option.getValueObject());
			}
			if (key.isSaveOption()) {
				resource.getDefaultSaveOptions().put(key.getLiteral(), option.getValueObject());
			}
		}
	}

} // DynamicResourceDescriptorImpl
