package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.ecore.EClass;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;

/**
 * Implementation of {@link GeneratedResourceDescriptor}.
 */
public class GeneratedResourceDescriptorImpl extends ResourceDescriptorImpl implements GeneratedResourceDescriptor {

	protected GeneratedResourceDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.GENERATED_RESOURCE_DESCRIPTOR;
	}

	/**
	 * Derived. TODO Phase 5: derive from the generated resource factory.
	 */
	public String getResourceFactoryClassName() {
		return null;
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME:
			return getResourceFactoryClassName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME:
			return getResourceFactoryClassName() != null;
		}
		return super.eIsSet(featureID);
	}
}
