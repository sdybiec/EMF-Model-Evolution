/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.GeneratedResourceDescriptor;

import org.eclipse.emf.ecore.EClass;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Generated Resource Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedResourceDescriptorImpl#getResourceFactoryClassName <em>Resource Factory Class Name</em>}</li>
 * </ul>
 *
 * @generated
 */
public class GeneratedResourceDescriptorImpl extends ResourceDescriptorImpl implements GeneratedResourceDescriptor {
	/**
	 * The default value of the '{@link #getResourceFactoryClassName() <em>Resource Factory Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getResourceFactoryClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String RESOURCE_FACTORY_CLASS_NAME_EDEFAULT = null;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected GeneratedResourceDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.GENERATED_RESOURCE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getResourceFactoryClassName() {
		// TODO: implement this method to return the 'Resource Factory Class Name' attribute
		// Ensure that you remove @generated or mark it @generated NOT
		throw new UnsupportedOperationException();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME:
				return getResourceFactoryClassName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case EModelPackage.GENERATED_RESOURCE_DESCRIPTOR__RESOURCE_FACTORY_CLASS_NAME:
				return RESOURCE_FACTORY_CLASS_NAME_EDEFAULT == null ? getResourceFactoryClassName() != null : !RESOURCE_FACTORY_CLASS_NAME_EDEFAULT.equals(getResourceFactoryClassName());
		}
		return super.eIsSet(featureID);
	}

} //GeneratedResourceDescriptorImpl
