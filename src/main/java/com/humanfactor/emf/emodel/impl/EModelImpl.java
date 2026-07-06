package com.humanfactor.emf.emodel.impl;

import java.util.Collection;
import java.util.Map;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;
import org.eclipse.emf.ecore.util.EObjectWithInverseResolvingEList;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Implementation of {@link EModel}.
 */
public class EModelImpl extends EObjectImpl implements EModel {

	protected static final VersionIdentifier VERSION_ID_EDEFAULT = null;
	protected VersionIdentifier versionId = VERSION_ID_EDEFAULT;

	protected EList<VersionedEPackageDescriptor> dependentEPackages;

	protected ResourceDescriptor resourceDescriptor;

	protected Migrator migrator;

	protected EModelImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.EMODEL;
	}

	public VersionIdentifier getVersionId() {
		return versionId;
	}

	public void setVersionId(VersionIdentifier newVersionId) {
		VersionIdentifier oldVersionId = versionId;
		versionId = newVersionId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__VERSION_ID, oldVersionId,
					versionId));
	}

	public EList<VersionedEPackageDescriptor> getDependentEPackages() {
		if (dependentEPackages == null) {
			dependentEPackages = new EObjectWithInverseResolvingEList.ManyInverse<VersionedEPackageDescriptor>(
					VersionedEPackageDescriptor.class, this, EModelPackage.EMODEL__DEPENDENT_EPACKAGES,
					EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL);
		}
		return dependentEPackages;
	}

	public ResourceDescriptor getResourceDescriptor() {
		if (resourceDescriptor != null && resourceDescriptor.eIsProxy()) {
			InternalEObject oldResourceDescriptor = (InternalEObject) resourceDescriptor;
			resourceDescriptor = (ResourceDescriptor) eResolveProxy(oldResourceDescriptor);
			if (resourceDescriptor != oldResourceDescriptor) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR,
							oldResourceDescriptor, resourceDescriptor));
			}
		}
		return resourceDescriptor;
	}

	public ResourceDescriptor basicGetResourceDescriptor() {
		return resourceDescriptor;
	}

	public NotificationChain basicSetResourceDescriptor(ResourceDescriptor newResourceDescriptor,
			NotificationChain msgs) {
		ResourceDescriptor oldResourceDescriptor = resourceDescriptor;
		resourceDescriptor = newResourceDescriptor;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET,
					EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, oldResourceDescriptor, newResourceDescriptor);
			if (msgs == null)
				msgs = notification;
			else
				msgs.add(notification);
		}
		return msgs;
	}

	public void setResourceDescriptor(ResourceDescriptor newResourceDescriptor) {
		if (newResourceDescriptor != resourceDescriptor) {
			NotificationChain msgs = null;
			if (resourceDescriptor != null)
				msgs = ((InternalEObject) resourceDescriptor).eInverseRemove(this,
						EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, ResourceDescriptor.class, msgs);
			if (newResourceDescriptor != null)
				msgs = ((InternalEObject) newResourceDescriptor).eInverseAdd(this,
						EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, ResourceDescriptor.class, msgs);
			msgs = basicSetResourceDescriptor(newResourceDescriptor, msgs);
			if (msgs != null)
				msgs.dispatch();
		} else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR,
					newResourceDescriptor, newResourceDescriptor));
	}

	public Migrator getMigrator() {
		return migrator;
	}

	public NotificationChain basicSetMigrator(Migrator newMigrator, NotificationChain msgs) {
		Migrator oldMigrator = migrator;
		migrator = newMigrator;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET,
					EModelPackage.EMODEL__MIGRATOR, oldMigrator, newMigrator);
			if (msgs == null)
				msgs = notification;
			else
				msgs.add(notification);
		}
		return msgs;
	}

	public void setMigrator(Migrator newMigrator) {
		if (newMigrator != migrator) {
			NotificationChain msgs = null;
			if (migrator != null)
				msgs = ((InternalEObject) migrator).eInverseRemove(this, EModelPackage.MIGRATOR__SOURCE_EMODEL,
						Migrator.class, msgs);
			if (newMigrator != null)
				msgs = ((InternalEObject) newMigrator).eInverseAdd(this, EModelPackage.MIGRATOR__SOURCE_EMODEL,
						Migrator.class, msgs);
			msgs = basicSetMigrator(newMigrator, msgs);
			if (msgs != null)
				msgs.dispatch();
		} else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__MIGRATOR, newMigrator,
					newMigrator));
	}

	/**
	 * @generated NOT — implemented in a later phase.
	 */
	public VersionedEPackageDescriptor getRootEPackage() {
		throw new UnsupportedOperationException("getRootEPackage() is implemented in a later phase.");
	}

	/**
	 * @generated NOT — implemented in a later phase (Phase 6: load options).
	 */
	public Map<String, Object> getLoadOptions() {
		throw new UnsupportedOperationException("getLoadOptions() is implemented in a later phase (Phase 6).");
	}

	@SuppressWarnings("unchecked")
	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
			return ((InternalEList<InternalEObject>) (InternalEList<?>) getDependentEPackages()).basicAdd(otherEnd,
					msgs);
		case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
			if (resourceDescriptor != null)
				msgs = ((InternalEObject) resourceDescriptor).eInverseRemove(this,
						EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, ResourceDescriptor.class, msgs);
			return basicSetResourceDescriptor((ResourceDescriptor) otherEnd, msgs);
		case EModelPackage.EMODEL__MIGRATOR:
			if (migrator != null)
				msgs = ((InternalEObject) migrator).eInverseRemove(this,
						EOPPOSITE_FEATURE_BASE - EModelPackage.EMODEL__MIGRATOR, null, msgs);
			return basicSetMigrator((Migrator) otherEnd, msgs);
		}
		return super.eInverseAdd(otherEnd, featureID, msgs);
	}

	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
			return ((InternalEList<?>) getDependentEPackages()).basicRemove(otherEnd, msgs);
		case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
			return basicSetResourceDescriptor(null, msgs);
		case EModelPackage.EMODEL__MIGRATOR:
			return basicSetMigrator(null, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.EMODEL__VERSION_ID:
			return getVersionId();
		case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
			return getDependentEPackages();
		case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
			if (resolve)
				return getResourceDescriptor();
			return basicGetResourceDescriptor();
		case EModelPackage.EMODEL__MIGRATOR:
			return getMigrator();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.EMODEL__VERSION_ID:
			setVersionId((VersionIdentifier) newValue);
			return;
		case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
			getDependentEPackages().clear();
			getDependentEPackages().addAll((Collection<? extends VersionedEPackageDescriptor>) newValue);
			return;
		case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
			setResourceDescriptor((ResourceDescriptor) newValue);
			return;
		case EModelPackage.EMODEL__MIGRATOR:
			setMigrator((Migrator) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.EMODEL__VERSION_ID:
			setVersionId(VERSION_ID_EDEFAULT);
			return;
		case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
			getDependentEPackages().clear();
			return;
		case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
			setResourceDescriptor((ResourceDescriptor) null);
			return;
		case EModelPackage.EMODEL__MIGRATOR:
			setMigrator((Migrator) null);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.EMODEL__VERSION_ID:
			return VERSION_ID_EDEFAULT == null ? versionId != null : !VERSION_ID_EDEFAULT.equals(versionId);
		case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
			return dependentEPackages != null && !dependentEPackages.isEmpty();
		case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
			return resourceDescriptor != null;
		case EModelPackage.EMODEL__MIGRATOR:
			return migrator != null;
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (versionId: ").append(versionId).append(')');
		return result.toString();
	}
}
