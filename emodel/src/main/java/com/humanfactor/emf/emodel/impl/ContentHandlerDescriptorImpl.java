/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.ResourceType;

import java.util.Collection;

import org.eclipse.emf.common.notify.Notification;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EClass;

import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import org.eclipse.emf.ecore.util.EDataTypeUniqueEList;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Content Handler Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl#getId <em>Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl#getHandledFileExtensions <em>Handled File Extensions</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.ContentHandlerDescriptorImpl#getXmlResourceType <em>Xml Resource Type</em>}</li>
 * </ul>
 *
 * @generated
 */
public abstract class ContentHandlerDescriptorImpl extends EObjectImpl implements ContentHandlerDescriptor {
	/**
	 * The default value of the '{@link #getId() <em>Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getId()
	 * @generated
	 * @ordered
	 */
	protected static final String ID_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getId() <em>Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getId()
	 * @generated
	 * @ordered
	 */
	protected String id = ID_EDEFAULT;

	/**
	 * The cached value of the '{@link #getHandledFileExtensions() <em>Handled File Extensions</em>}' attribute list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getHandledFileExtensions()
	 * @generated
	 * @ordered
	 */
	protected EList<String> handledFileExtensions;

	/**
	 * The default value of the '{@link #getXmlResourceType() <em>Xml Resource Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getXmlResourceType()
	 * @generated
	 * @ordered
	 */
	protected static final ResourceType XML_RESOURCE_TYPE_EDEFAULT = ResourceType.XML;

	/**
	 * The cached value of the '{@link #getXmlResourceType() <em>Xml Resource Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getXmlResourceType()
	 * @generated
	 * @ordered
	 */
	protected ResourceType xmlResourceType = XML_RESOURCE_TYPE_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected ContentHandlerDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.CONTENT_HANDLER_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getId() {
		return id;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setId(String newId) {
		String oldId = id;
		id = newId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID, oldId, id));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<String> getHandledFileExtensions() {
		if (handledFileExtensions == null) {
			handledFileExtensions = new EDataTypeUniqueEList<String>(String.class, this, EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS);
		}
		return handledFileExtensions;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public ResourceType getXmlResourceType() {
		return xmlResourceType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setXmlResourceType(ResourceType newXmlResourceType) {
		ResourceType oldXmlResourceType = xmlResourceType;
		xmlResourceType = newXmlResourceType == null ? XML_RESOURCE_TYPE_EDEFAULT : newXmlResourceType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE, oldXmlResourceType, xmlResourceType));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID:
				return getId();
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS:
				return getHandledFileExtensions();
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE:
				return getXmlResourceType();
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
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID:
				setId((String)newValue);
				return;
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS:
				getHandledFileExtensions().clear();
				getHandledFileExtensions().addAll((Collection<? extends String>)newValue);
				return;
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE:
				setXmlResourceType((ResourceType)newValue);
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
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID:
				setId(ID_EDEFAULT);
				return;
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS:
				getHandledFileExtensions().clear();
				return;
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE:
				setXmlResourceType(XML_RESOURCE_TYPE_EDEFAULT);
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
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID:
				return ID_EDEFAULT == null ? id != null : !ID_EDEFAULT.equals(id);
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS:
				return handledFileExtensions != null && !handledFileExtensions.isEmpty();
			case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE:
				return xmlResourceType != XML_RESOURCE_TYPE_EDEFAULT;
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
		result.append(" (id: ");
		result.append(id);
		result.append(", handledFileExtensions: ");
		result.append(handledFileExtensions);
		result.append(", xmlResourceType: ");
		result.append(xmlResourceType);
		result.append(')');
		return result.toString();
	}

} //ContentHandlerDescriptorImpl
