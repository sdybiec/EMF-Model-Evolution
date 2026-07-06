/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;

import org.eclipse.emf.common.notify.Notification;

import org.eclipse.emf.common.util.URI;

import org.eclipse.emf.ecore.EClass;

import org.eclipse.emf.ecore.impl.ENotificationImpl;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Generated EPackage Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl#getGenModelURI <em>Gen Model URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl#getPackageImplClassName <em>Package Impl Class Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.GeneratedEPackageDescriptorImpl#getResourceFactoryImplClassName <em>Resource Factory Impl Class Name</em>}</li>
 * </ul>
 *
 * @generated
 */
public class GeneratedEPackageDescriptorImpl extends VersionedEPackageDescriptorImpl implements GeneratedEPackageDescriptor {
	/**
	 * The default value of the '{@link #getGenModelURI() <em>Gen Model URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getGenModelURI()
	 * @generated
	 * @ordered
	 */
	protected static final URI GEN_MODEL_URI_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getGenModelURI() <em>Gen Model URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getGenModelURI()
	 * @generated
	 * @ordered
	 */
	protected URI genModelURI = GEN_MODEL_URI_EDEFAULT;

	/**
	 * The default value of the '{@link #getPackageImplClassName() <em>Package Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getPackageImplClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String PACKAGE_IMPL_CLASS_NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getPackageImplClassName() <em>Package Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getPackageImplClassName()
	 * @generated
	 * @ordered
	 */
	protected String packageImplClassName = PACKAGE_IMPL_CLASS_NAME_EDEFAULT;

	/**
	 * The default value of the '{@link #getResourceFactoryImplClassName() <em>Resource Factory Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getResourceFactoryImplClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getResourceFactoryImplClassName() <em>Resource Factory Impl Class Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getResourceFactoryImplClassName()
	 * @generated
	 * @ordered
	 */
	protected String resourceFactoryImplClassName = RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected GeneratedEPackageDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.GENERATED_EPACKAGE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public URI getGenModelURI() {
		return genModelURI;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setGenModelURI(URI newGenModelURI) {
		URI oldGenModelURI = genModelURI;
		genModelURI = newGenModelURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI, oldGenModelURI, genModelURI));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getPackageImplClassName() {
		return packageImplClassName;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setPackageImplClassName(String newPackageImplClassName) {
		String oldPackageImplClassName = packageImplClassName;
		packageImplClassName = newPackageImplClassName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME, oldPackageImplClassName, packageImplClassName));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getResourceFactoryImplClassName() {
		return resourceFactoryImplClassName;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setResourceFactoryImplClassName(String newResourceFactoryImplClassName) {
		String oldResourceFactoryImplClassName = resourceFactoryImplClassName;
		resourceFactoryImplClassName = newResourceFactoryImplClassName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME, oldResourceFactoryImplClassName, resourceFactoryImplClassName));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				setGenModelURI((URI)newValue);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				setPackageImplClassName((String)newValue);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				setResourceFactoryImplClassName((String)newValue);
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
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				setGenModelURI(GEN_MODEL_URI_EDEFAULT);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				setPackageImplClassName(PACKAGE_IMPL_CLASS_NAME_EDEFAULT);
				return;
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				setResourceFactoryImplClassName(RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT);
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
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__GEN_MODEL_URI:
				return GEN_MODEL_URI_EDEFAULT == null ? genModelURI != null : !GEN_MODEL_URI_EDEFAULT.equals(genModelURI);
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__PACKAGE_IMPL_CLASS_NAME:
				return PACKAGE_IMPL_CLASS_NAME_EDEFAULT == null ? packageImplClassName != null : !PACKAGE_IMPL_CLASS_NAME_EDEFAULT.equals(packageImplClassName);
			case EModelPackage.GENERATED_EPACKAGE_DESCRIPTOR__RESOURCE_FACTORY_IMPL_CLASS_NAME:
				return RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT == null ? resourceFactoryImplClassName != null : !RESOURCE_FACTORY_IMPL_CLASS_NAME_EDEFAULT.equals(resourceFactoryImplClassName);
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
		result.append(" (genModelURI: ");
		result.append(genModelURI);
		result.append(", packageImplClassName: ");
		result.append(packageImplClassName);
		result.append(", resourceFactoryImplClassName: ");
		result.append(resourceFactoryImplClassName);
		result.append(')');
		return result.toString();
	}

} //GeneratedEPackageDescriptorImpl
