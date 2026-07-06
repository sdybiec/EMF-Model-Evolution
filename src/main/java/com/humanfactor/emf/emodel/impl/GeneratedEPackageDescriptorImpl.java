package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;

/**
 * Implementation of {@link GeneratedEPackageDescriptor}.
 */
public class GeneratedEPackageDescriptorImpl extends VersionedEPackageDescriptorImpl
		implements GeneratedEPackageDescriptor {

	protected static final URI GEN_MODEL_URI_EDEFAULT = null;
	protected URI genModelURI = GEN_MODEL_URI_EDEFAULT;

	protected static final String RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT = null;
	protected String resourceFactoryImplClassName = RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT;

	protected GeneratedEPackageDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.GENERATED_EPACKAGE_DESCRIPTOR;
	}

	public URI getGenModelURI() {
		return genModelURI;
	}

	public void setGenModelURI(URI newGenModelURI) {
		URI oldGenModelURI = genModelURI;
		genModelURI = newGenModelURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI,
					oldGenModelURI, genModelURI));
	}

	/**
	 * Derived. TODO Phase 2: derive from the generated package impl class.
	 */
	public String getPackageImplClassName() {
		return null;
	}

	public String getResourceFactoryImplClassName() {
		return resourceFactoryImplClassName;
	}

	public void setResourceFactoryImplClassName(String newResourceFactoryImplClassName) {
		String oldResourceFactoryImplClassName = resourceFactoryImplClassName;
		resourceFactoryImplClassName = newResourceFactoryImplClassName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET,
					EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME,
					oldResourceFactoryImplClassName, resourceFactoryImplClassName));
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
			return getGenModelURI();
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
			return getPackageImplClassName();
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
			return getResourceFactoryImplClassName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
			setGenModelURI((URI) newValue);
			return;
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
			setResourceFactoryImplClassName((String) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
			setGenModelURI(GEN_MODEL_URI_EDEFAULT);
			return;
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
			setResourceFactoryImplClassName(RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
			return GEN_MODEL_URI_EDEFAULT == null ? genModelURI != null : !GEN_MODEL_URI_EDEFAULT.equals(genModelURI);
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
			return getPackageImplClassName() != null;
		case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
			return RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT == null ? resourceFactoryImplClassName != null
					: !RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT.equals(resourceFactoryImplClassName);
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (genModelURI: ").append(genModelURI);
		result.append(", resourceFactoryImplClassName: ").append(resourceFactoryImplClassName).append(')');
		return result.toString();
	}
}
