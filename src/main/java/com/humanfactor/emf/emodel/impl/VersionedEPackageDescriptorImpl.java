package com.humanfactor.emf.emodel.impl;

import java.util.Collection;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;
import org.eclipse.emf.ecore.util.EObjectWithInverseResolvingEList;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Abstract implementation of {@link VersionedEPackageDescriptor}.
 */
public abstract class VersionedEPackageDescriptorImpl extends EObjectImpl implements VersionedEPackageDescriptor {

	protected static final VersionIdentifier VERSION_ID_EDEFAULT = null;
	protected VersionIdentifier versionId = VERSION_ID_EDEFAULT;

	protected static final String NS_URI_EDEFAULT = null;
	protected String nsURI = NS_URI_EDEFAULT;

	protected static final boolean DECLARED_PACKAGE_EXTENSION_EDEFAULT = false;
	protected boolean declaredPackageExtension = DECLARED_PACKAGE_EXTENSION_EDEFAULT;

	protected EPackage ePackage;

	protected EList<EModel> eModel;

	protected static final String PROJECT_NAME_EDEFAULT = null;
	protected String projectName = PROJECT_NAME_EDEFAULT;

	protected VersionedEPackageDescriptorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.VERSIONED_EPACKAGE_DESCRIPTOR;
	}

	public VersionIdentifier getVersionId() {
		return versionId;
	}

	public void setVersionId(VersionIdentifier newVersionId) {
		VersionIdentifier oldVersionId = versionId;
		versionId = newVersionId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET,
					EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID, oldVersionId, versionId));
	}

	public String getNsURI() {
		return nsURI;
	}

	public void setNsURI(String newNsURI) {
		String oldNsURI = nsURI;
		nsURI = newNsURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI,
					oldNsURI, nsURI));
	}

	public boolean isDeclaredPackageExtension() {
		return declaredPackageExtension;
	}

	public void setDeclaredPackageExtension(boolean newDeclaredPackageExtension) {
		boolean oldDeclaredPackageExtension = declaredPackageExtension;
		declaredPackageExtension = newDeclaredPackageExtension;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET,
					EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION, oldDeclaredPackageExtension,
					declaredPackageExtension));
	}

	public EPackage getEPackage() {
		if (ePackage != null && ePackage.eIsProxy()) {
			InternalEObject oldEPackage = (InternalEObject) ePackage;
			ePackage = (EPackage) eResolveProxy(oldEPackage);
			if (ePackage != oldEPackage) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE,
							EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE, oldEPackage, ePackage));
			}
		}
		return ePackage;
	}

	public EPackage basicGetEPackage() {
		return ePackage;
	}

	public void setEPackage(EPackage newEPackage) {
		EPackage oldEPackage = ePackage;
		ePackage = newEPackage;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE,
					oldEPackage, ePackage));
	}

	public EList<EModel> getEModel() {
		if (eModel == null) {
			eModel = new EObjectWithInverseResolvingEList.ManyInverse<EModel>(EModel.class, this,
					EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL, EModelPackage.EMODEL__DEPENDENT_EPACKAGES);
		}
		return eModel;
	}

	public String getProjectName() {
		return projectName;
	}

	public void setProjectName(String newProjectName) {
		String oldProjectName = projectName;
		projectName = newProjectName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET,
					EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME, oldProjectName, projectName));
	}

	/**
	 * @generated NOT — implemented in a later phase (Phase 2: EPackage resolution).
	 */
	public EPackage loadEPackage() throws VersionedEPackageException {
		throw new UnsupportedOperationException("loadEPackage() is implemented in a later phase (Phase 2).");
	}

	@SuppressWarnings("unchecked")
	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
			return ((InternalEList<InternalEObject>) (InternalEList<?>) getEModel()).basicAdd(otherEnd, msgs);
		}
		return super.eInverseAdd(otherEnd, featureID, msgs);
	}

	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
			return ((InternalEList<?>) getEModel()).basicRemove(otherEnd, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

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
			if (resolve)
				return getEPackage();
			return basicGetEPackage();
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
			return getEModel();
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME:
			return getProjectName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__VERSION_ID:
			setVersionId((VersionIdentifier) newValue);
			return;
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__NS_URI:
			setNsURI((String) newValue);
			return;
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__DECLARED_PACKAGE_EXTENSION:
			setDeclaredPackageExtension((Boolean) newValue);
			return;
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EPACKAGE:
			setEPackage((EPackage) newValue);
			return;
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL:
			getEModel().clear();
			getEModel().addAll((Collection<? extends EModel>) newValue);
			return;
		case EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__PROJECT_NAME:
			setProjectName((String) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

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
			setEPackage((EPackage) null);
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

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (versionId: ").append(versionId);
		result.append(", nsURI: ").append(nsURI);
		result.append(", declaredPackageExtension: ").append(declaredPackageExtension);
		result.append(", projectName: ").append(projectName).append(')');
		return result.toString();
	}
}
