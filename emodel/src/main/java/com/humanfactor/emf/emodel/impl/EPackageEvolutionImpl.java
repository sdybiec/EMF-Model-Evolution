/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.NamespaceURIFormatter;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import java.util.Collection;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;

import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import org.eclipse.emf.ecore.util.EObjectContainmentEList;
import org.eclipse.emf.ecore.util.InternalEList;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>EPackage Evolution</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl#getPackageId <em>Package Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl#getDynamicEPackageDescriptors <em>Dynamic EPackage Descriptors</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl#getGeneratedEPackageDescriptors <em>Generated EPackage Descriptors</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EPackageEvolutionImpl#getNsURIFormatter <em>Ns URI Formatter</em>}</li>
 * </ul>
 *
 * @generated
 */
public class EPackageEvolutionImpl extends EObjectImpl implements EPackageEvolution {
	/**
	 * The default value of the '{@link #getPackageId() <em>Package Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getPackageId()
	 * @generated
	 * @ordered
	 */
	protected static final String PACKAGE_ID_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getPackageId() <em>Package Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getPackageId()
	 * @generated
	 * @ordered
	 */
	protected String packageId = PACKAGE_ID_EDEFAULT;

	/**
	 * The cached value of the '{@link #getDynamicEPackageDescriptors() <em>Dynamic EPackage Descriptors</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getDynamicEPackageDescriptors()
	 * @generated
	 * @ordered
	 */
	protected EList<DynamicEPackageDescriptor> dynamicEPackageDescriptors;

	/**
	 * The cached value of the '{@link #getGeneratedEPackageDescriptors() <em>Generated EPackage Descriptors</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getGeneratedEPackageDescriptors()
	 * @generated
	 * @ordered
	 */
	protected EList<GeneratedEPackageDescriptor> generatedEPackageDescriptors;

	/**
	 * The cached value of the '{@link #getNsURIFormatter() <em>Ns URI Formatter</em>}' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURIFormatter()
	 * @generated
	 * @ordered
	 */
	protected NamespaceURIFormatter nsURIFormatter;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected EPackageEvolutionImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.EPACKAGE_EVOLUTION;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getPackageId() {
		return packageId;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setPackageId(String newPackageId) {
		String oldPackageId = packageId;
		packageId = newPackageId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID, oldPackageId, packageId));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<DynamicEPackageDescriptor> getDynamicEPackageDescriptors() {
		if (dynamicEPackageDescriptors == null) {
			dynamicEPackageDescriptors = new EObjectContainmentEList<DynamicEPackageDescriptor>(DynamicEPackageDescriptor.class, this, EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS);
		}
		return dynamicEPackageDescriptors;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<GeneratedEPackageDescriptor> getGeneratedEPackageDescriptors() {
		if (generatedEPackageDescriptors == null) {
			generatedEPackageDescriptors = new EObjectContainmentEList<GeneratedEPackageDescriptor>(GeneratedEPackageDescriptor.class, this, EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS);
		}
		return generatedEPackageDescriptors;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public NamespaceURIFormatter getNsURIFormatter() {
		return nsURIFormatter;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public NotificationChain basicSetNsURIFormatter(NamespaceURIFormatter newNsURIFormatter, NotificationChain msgs) {
		NamespaceURIFormatter oldNsURIFormatter = nsURIFormatter;
		nsURIFormatter = newNsURIFormatter;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET, EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, oldNsURIFormatter, newNsURIFormatter);
			if (msgs == null) msgs = notification; else msgs.add(notification);
		}
		return msgs;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setNsURIFormatter(NamespaceURIFormatter newNsURIFormatter) {
		if (newNsURIFormatter != nsURIFormatter) {
			NotificationChain msgs = null;
			if (nsURIFormatter != null)
				msgs = ((InternalEObject)nsURIFormatter).eInverseRemove(this, EOPPOSITE_FEATURE_BASE - EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, null, msgs);
			if (newNsURIFormatter != null)
				msgs = ((InternalEObject)newNsURIFormatter).eInverseAdd(this, EOPPOSITE_FEATURE_BASE - EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, null, msgs);
			msgs = basicSetNsURIFormatter(newNsURIFormatter, msgs);
			if (msgs != null) msgs.dispatch();
		}
		else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, newNsURIFormatter, newNsURIFormatter));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public VersionedEPackageDescriptor findEPackageDescriptor(VersionIdentifier versionId, EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException {
		java.util.List<? extends VersionedEPackageDescriptor> descriptors =
			(ePackageDescriptorType == EPackageDescriptorType.GENERATED)
				? getGeneratedEPackageDescriptors()
				: getDynamicEPackageDescriptors();
		for (VersionedEPackageDescriptor descriptor : descriptors) {
			VersionIdentifier descriptorVersionId = descriptor.getVersionId();
			if (versionId == null ? descriptorVersionId == null : versionId.equals(descriptorVersionId)) {
				return descriptor;
			}
		}
		return null;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
				return ((InternalEList<?>)getDynamicEPackageDescriptors()).basicRemove(otherEnd, msgs);
			case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
				return ((InternalEList<?>)getGeneratedEPackageDescriptors()).basicRemove(otherEnd, msgs);
			case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
				return basicSetNsURIFormatter(null, msgs);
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
			case EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID:
				return getPackageId();
			case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
				return getDynamicEPackageDescriptors();
			case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
				return getGeneratedEPackageDescriptors();
			case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
				return getNsURIFormatter();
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
			case EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID:
				setPackageId((String)newValue);
				return;
			case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
				getDynamicEPackageDescriptors().clear();
				getDynamicEPackageDescriptors().addAll((Collection<? extends DynamicEPackageDescriptor>)newValue);
				return;
			case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
				getGeneratedEPackageDescriptors().clear();
				getGeneratedEPackageDescriptors().addAll((Collection<? extends GeneratedEPackageDescriptor>)newValue);
				return;
			case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
				setNsURIFormatter((NamespaceURIFormatter)newValue);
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
			case EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID:
				setPackageId(PACKAGE_ID_EDEFAULT);
				return;
			case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
				getDynamicEPackageDescriptors().clear();
				return;
			case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
				getGeneratedEPackageDescriptors().clear();
				return;
			case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
				setNsURIFormatter((NamespaceURIFormatter)null);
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
			case EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID:
				return PACKAGE_ID_EDEFAULT == null ? packageId != null : !PACKAGE_ID_EDEFAULT.equals(packageId);
			case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
				return dynamicEPackageDescriptors != null && !dynamicEPackageDescriptors.isEmpty();
			case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
				return generatedEPackageDescriptors != null && !generatedEPackageDescriptors.isEmpty();
			case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
				return nsURIFormatter != null;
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
		result.append(" (packageId: ");
		result.append(packageId);
		result.append(')');
		return result.toString();
	}

} //EPackageEvolutionImpl
