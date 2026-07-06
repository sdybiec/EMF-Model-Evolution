package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;
import org.eclipse.emf.ecore.util.EDataTypeEList;

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.ResourceType;

/**
 * Abstract implementation of {@link ContentHandlerDescriptor}.
 */
public abstract class ContentHandlerDescriptorImpl extends EObjectImpl implements ContentHandlerDescriptor {

	protected static final String ID_EDEFAULT = null;
	protected String id = ID_EDEFAULT;

	protected EList<String> handledFileExtensions;

	protected static final ResourceType XML_RESOURCE_TYPE_EDEFAULT = ResourceType.XML;
	protected ResourceType xmlResourceType = XML_RESOURCE_TYPE_EDEFAULT;

	protected ContentHandlerDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.CONTENT_HANDLER_DESCRIPTOR;
	}

	public String getId() {
		return id;
	}

	public void setId(String newId) {
		String oldId = id;
		id = newId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID, oldId,
					id));
	}

	public EList<String> getHandledFileExtensions() {
		if (handledFileExtensions == null) {
			handledFileExtensions = new EDataTypeEList<String>(String.class, this,
					EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS);
		}
		return handledFileExtensions;
	}

	public ResourceType getXmlResourceType() {
		return xmlResourceType;
	}

	public void setXmlResourceType(ResourceType newXmlResourceType) {
		ResourceType oldXmlResourceType = xmlResourceType;
		xmlResourceType = newXmlResourceType == null ? XML_RESOURCE_TYPE_EDEFAULT : newXmlResourceType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET,
					EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE, oldXmlResourceType, xmlResourceType));
	}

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

	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__ID:
			setId((String) newValue);
			return;
		case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__HANDLED_FILE_EXTENSIONS:
			getHandledFileExtensions().clear();
			getHandledFileExtensions().addAll((java.util.Collection<? extends String>) newValue);
			return;
		case EModelPackage.CONTENT_HANDLER_DESCRIPTOR__XML_RESOURCE_TYPE:
			setXmlResourceType((ResourceType) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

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

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (id: ").append(id);
		result.append(", handledFileExtensions: ").append(handledFileExtensions);
		result.append(", xmlResourceType: ").append(xmlResourceType).append(')');
		return result.toString();
	}
}
