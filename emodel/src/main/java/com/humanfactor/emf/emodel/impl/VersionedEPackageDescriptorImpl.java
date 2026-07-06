/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;

import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;

import com.humanfactor.emf.upgrade.VersionIdentifier;

import java.util.Collection;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;

import org.eclipse.emf.common.util.EList;

import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EFactory;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.InternalEObject;

import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import org.eclipse.emf.ecore.util.EObjectWithInverseResolvingEList;
import org.eclipse.emf.ecore.util.InternalEList;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Versioned EPackage Descriptor</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl#getVersionId <em>Version Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl#getNsURI <em>Ns URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl#isDeclaredPackageExtension <em>Declared Package Extension</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl#getEPackage <em>EPackage</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl#getEModel <em>EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.VersionedEPackageDescriptorImpl#getProjectName <em>Project Name</em>}</li>
 * </ul>
 *
 * @generated
 */
public abstract class VersionedEPackageDescriptorImpl extends EObjectImpl implements VersionedEPackageDescriptor {
	/**
	 * The default value of the '{@link #getVersionId() <em>Version Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getVersionId()
	 * @generated
	 * @ordered
	 */
	protected static final VersionIdentifier VERSION_ID_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getVersionId() <em>Version Id</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getVersionId()
	 * @generated
	 * @ordered
	 */
	protected VersionIdentifier versionId = VERSION_ID_EDEFAULT;

	/**
	 * The default value of the '{@link #getNsURI() <em>Ns URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURI()
	 * @generated
	 * @ordered
	 */
	protected static final String NS_URI_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getNsURI() <em>Ns URI</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getNsURI()
	 * @generated
	 * @ordered
	 */
	protected String nsURI = NS_URI_EDEFAULT;

	/**
	 * The default value of the '{@link #isDeclaredPackageExtension() <em>Declared Package Extension</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isDeclaredPackageExtension()
	 * @generated
	 * @ordered
	 */
	protected static final boolean DECLARED_PACKAGE_EXTENSION_EDEFAULT = false;

	/**
	 * The cached value of the '{@link #isDeclaredPackageExtension() <em>Declared Package Extension</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isDeclaredPackageExtension()
	 * @generated
	 * @ordered
	 */
	protected boolean declaredPackageExtension = DECLARED_PACKAGE_EXTENSION_EDEFAULT;

	/**
	 * The cached value of the '{@link #getEPackage() <em>EPackage</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getEPackage()
	 * @generated
	 * @ordered
	 */
	protected EPackage ePackage;

	/**
	 * The cached value of the '{@link #getEModel() <em>EModel</em>}' reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getEModel()
	 * @generated
	 * @ordered
	 */
	protected EList<EModel> eModel;

	/**
	 * The default value of the '{@link #getProjectName() <em>Project Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getProjectName()
	 * @generated
	 * @ordered
	 */
	protected static final String PROJECT_NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getProjectName() <em>Project Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getProjectName()
	 * @generated
	 * @ordered
	 */
	protected String projectName = PROJECT_NAME_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected VersionedEPackageDescriptorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.VERSIONED_EPACKAGE_DESCRIPTOR;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public VersionIdentifier getVersionId() {
		return versionId;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setVersionId(VersionIdentifier newVersionId) {
		VersionIdentifier oldVersionId = versionId;
		versionId = newVersionId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID, oldVersionId, versionId));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getNsURI() {
		return nsURI;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setNsURI(String newNsURI) {
		String oldNsURI = nsURI;
		nsURI = newNsURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI, oldNsURI, nsURI));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public boolean isDeclaredPackageExtension() {
		return declaredPackageExtension;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setDeclaredPackageExtension(boolean newDeclaredPackageExtension) {
		boolean oldDeclaredPackageExtension = declaredPackageExtension;
		declaredPackageExtension = newDeclaredPackageExtension;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION, oldDeclaredPackageExtension, declaredPackageExtension));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EPackage getEPackage() {
		if (ePackage != null && ePackage.eIsProxy()) {
			InternalEObject oldEPackage = (InternalEObject)ePackage;
			ePackage = (EPackage)eResolveProxy(oldEPackage);
			if (ePackage != oldEPackage) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE, oldEPackage, ePackage));
			}
		}
		return ePackage;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EPackage basicGetEPackage() {
		return ePackage;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setEPackage(EPackage newEPackage) {
		EPackage oldEPackage = ePackage;
		ePackage = newEPackage;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE, oldEPackage, ePackage));
	}

	/**
	 * <!-- begin-user-doc --> Satisfies {@link EPackage.Descriptor}: when a
	 * descriptor is registered in an {@link EPackage.Registry}, EMF resolves the
	 * factory lazily through this. Derived from the (lazily loaded) EPackage;
	 * {@code GeneratedEPackageDescriptorImpl} overrides it. <!-- end-user-doc -->
	 *
	 * @generated NOT
	 */
	public EFactory getEFactory() {
		EPackage resolved = getEPackage();
		return resolved == null ? null : resolved.getEFactoryInstance();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<EModel> getEModel() {
		if (eModel == null) {
			eModel = new EObjectWithInverseResolvingEList.ManyInverse<EModel>(EModel.class, this, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL, EModelPackage.EMODEL__DEPENDENT_EPACKAGES);
		}
		return eModel;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getProjectName() {
		return projectName;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setProjectName(String newProjectName) {
		String oldProjectName = projectName;
		projectName = newProjectName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME, oldProjectName, projectName));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EPackage loadEPackage() throws VersionedEPackageException {
		// TODO: implement this method
		// Ensure that you remove @generated or mark it @generated NOT
		throw new UnsupportedOperationException();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@SuppressWarnings("unchecked")
	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
				return ((InternalEList<InternalEObject>)(InternalEList<?>)getEModel()).basicAdd(otherEnd, msgs);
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
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
				return ((InternalEList<?>)getEModel()).basicRemove(otherEnd, msgs);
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
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID:
				return getVersionId();
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI:
				return getNsURI();
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION:
				return isDeclaredPackageExtension();
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE:
				if (resolve) return getEPackage();
				return basicGetEPackage();
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
				return getEModel();
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME:
				return getProjectName();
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
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID:
				setVersionId((VersionIdentifier)newValue);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI:
				setNsURI((String)newValue);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION:
				setDeclaredPackageExtension((Boolean)newValue);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE:
				setEPackage((EPackage)newValue);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
				getEModel().clear();
				getEModel().addAll((Collection<? extends EModel>)newValue);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME:
				setProjectName((String)newValue);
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
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID:
				setVersionId(VERSION_ID_EDEFAULT);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI:
				setNsURI(NS_URI_EDEFAULT);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION:
				setDeclaredPackageExtension(DECLARED_PACKAGE_EXTENSION_EDEFAULT);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE:
				setEPackage((EPackage)null);
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
				getEModel().clear();
				return;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME:
				setProjectName(PROJECT_NAME_EDEFAULT);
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
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID:
				return VERSION_ID_EDEFAULT == null ? versionId != null : !VERSION_ID_EDEFAULT.equals(versionId);
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI:
				return NS_URI_EDEFAULT == null ? nsURI != null : !NS_URI_EDEFAULT.equals(nsURI);
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION:
				return declaredPackageExtension != DECLARED_PACKAGE_EXTENSION_EDEFAULT;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE:
				return ePackage != null;
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
				return eModel != null && !eModel.isEmpty();
			case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME:
				return PROJECT_NAME_EDEFAULT == null ? projectName != null : !PROJECT_NAME_EDEFAULT.equals(projectName);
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
		result.append(" (versionId: ");
		result.append(versionId);
		result.append(", nsURI: ");
		result.append(nsURI);
		result.append(", declaredPackageExtension: ");
		result.append(declaredPackageExtension);
		result.append(", projectName: ");
		result.append(projectName);
		result.append(')');
		return result.toString();
	}

} //VersionedEPackageDescriptorImpl
