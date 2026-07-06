/**
 * <copyright>
 * </copyright>
 *
 * $Id: EModelImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
package com.humanfactor.emf.emodel.impl;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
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
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.SerializationOption;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>EModel</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelImpl#getVersionId <em>Version Id</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelImpl#getDependentEPackages <em>Dependent EPackages</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelImpl#getResourceDescriptor <em>Resource Descriptor</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelImpl#getMigrator <em>Migrator</em>}</li>
 * </ul>
 *
 * @generated
 */
public class EModelImpl extends EObjectImpl implements EModel {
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
	 * The cached value of the '{@link #getDependentEPackages() <em>Dependent EPackages</em>}' reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getDependentEPackages()
	 * @generated
	 * @ordered
	 */
	protected EList<VersionedEPackageDescriptor> dependentEPackages;

	/**
	 * The cached value of the '{@link #getResourceDescriptor() <em>Resource Descriptor</em>}' reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getResourceDescriptor()
	 * @generated
	 * @ordered
	 */
	protected ResourceDescriptor resourceDescriptor;

	/**
	 * The cached value of the '{@link #getMigrator() <em>Migrator</em>}' containment reference.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getMigrator()
	 * @generated
	 * @ordered
	 */
	protected Migrator migrator;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected EModelImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.EMODEL;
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
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__VERSION_ID, oldVersionId, versionId));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<VersionedEPackageDescriptor> getDependentEPackages() {
		if (dependentEPackages == null) {
			dependentEPackages = new EObjectWithInverseResolvingEList.ManyInverse<VersionedEPackageDescriptor>(VersionedEPackageDescriptor.class, this, EModelPackage.EMODEL__DEPENDENT_EPACKAGES, EModelPackage.VERSIONED_EPACKAGE_DESCRIPTOR__EMODEL);
		}
		return dependentEPackages;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public ResourceDescriptor getResourceDescriptor() {
		if (resourceDescriptor != null && resourceDescriptor.eIsProxy()) {
			InternalEObject oldResourceDescriptor = (InternalEObject)resourceDescriptor;
			resourceDescriptor = (ResourceDescriptor)eResolveProxy(oldResourceDescriptor);
			if (resourceDescriptor != oldResourceDescriptor) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, oldResourceDescriptor, resourceDescriptor));
			}
		}
		return resourceDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public ResourceDescriptor basicGetResourceDescriptor() {
		return resourceDescriptor;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public NotificationChain basicSetResourceDescriptor(ResourceDescriptor newResourceDescriptor, NotificationChain msgs) {
		ResourceDescriptor oldResourceDescriptor = resourceDescriptor;
		resourceDescriptor = newResourceDescriptor;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, oldResourceDescriptor, newResourceDescriptor);
			if (msgs == null) msgs = notification; else msgs.add(notification);
		}
		return msgs;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setResourceDescriptor(ResourceDescriptor newResourceDescriptor) {
		if (newResourceDescriptor != resourceDescriptor) {
			NotificationChain msgs = null;
			if (resourceDescriptor != null)
				msgs = ((InternalEObject)resourceDescriptor).eInverseRemove(this, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, ResourceDescriptor.class, msgs);
			if (newResourceDescriptor != null)
				msgs = ((InternalEObject)newResourceDescriptor).eInverseAdd(this, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, ResourceDescriptor.class, msgs);
			msgs = basicSetResourceDescriptor(newResourceDescriptor, msgs);
			if (msgs != null) msgs.dispatch();
		}
		else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__RESOURCE_DESCRIPTOR, newResourceDescriptor, newResourceDescriptor));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public Migrator getMigrator() {
		return migrator;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public NotificationChain basicSetMigrator(Migrator newMigrator, NotificationChain msgs) {
		Migrator oldMigrator = migrator;
		migrator = newMigrator;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__MIGRATOR, oldMigrator, newMigrator);
			if (msgs == null) msgs = notification; else msgs.add(notification);
		}
		return msgs;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setMigrator(Migrator newMigrator) {
		if (newMigrator != migrator) {
			NotificationChain msgs = null;
			if (migrator != null)
				msgs = ((InternalEObject)migrator).eInverseRemove(this, EModelPackage.MIGRATOR__SOURCE_EMODEL, Migrator.class, msgs);
			if (newMigrator != null)
				msgs = ((InternalEObject)newMigrator).eInverseAdd(this, EModelPackage.MIGRATOR__SOURCE_EMODEL, Migrator.class, msgs);
			msgs = basicSetMigrator(newMigrator, msgs);
			if (msgs != null) msgs.dispatch();
		}
		else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL__MIGRATOR, newMigrator, newMigrator));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public VersionedEPackageDescriptor getRootEPackage() {
		VersionedEPackageDescriptor root;
		List<VersionedEPackageDescriptor> descriptors = getDependentEPackages();
		if (descriptors.size() > 0) {
			root = descriptors.get(0);
		} else {
			root = null;
		}
		return root;
	}

	/**
	 * <!-- begin-user-doc -->
	 * The load options for this version: each of the resource descriptor's
	 * serialization options whose key is a load option, keyed by the key's literal
	 * and typed via {@code valueObject}. (The upgrade pipeline layers its own
	 * evolution options on top of these.)
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public Map<Object, Object> getLoadOptions() {
		Map<Object, Object> loadOptions = new LinkedHashMap<Object, Object>();
		ResourceDescriptor resourceDescriptor = getResourceDescriptor();
		if (resourceDescriptor != null) {
			for (SerializationOption option : resourceDescriptor.getSerializationOptions()) {
				OptionKey key = option.getKey();
				if (key != null && key.isLoadOption()) {
					loadOptions.put(key.getLiteral(), option.getValueObject());
				}
			}
		}
		return loadOptions;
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
			case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
				return ((InternalEList<InternalEObject>)(InternalEList<?>)getDependentEPackages()).basicAdd(otherEnd, msgs);
			case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
				if (resourceDescriptor != null)
					msgs = ((InternalEObject)resourceDescriptor).eInverseRemove(this, EModelPackage.RESOURCE_DESCRIPTOR__EMODEL, ResourceDescriptor.class, msgs);
				return basicSetResourceDescriptor((ResourceDescriptor)otherEnd, msgs);
			case EModelPackage.EMODEL__MIGRATOR:
				if (migrator != null)
					msgs = ((InternalEObject)migrator).eInverseRemove(this, EOPPOSITE_FEATURE_BASE - EModelPackage.EMODEL__MIGRATOR, null, msgs);
				return basicSetMigrator((Migrator)otherEnd, msgs);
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
			case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
				return ((InternalEList<?>)getDependentEPackages()).basicRemove(otherEnd, msgs);
			case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
				return basicSetResourceDescriptor(null, msgs);
			case EModelPackage.EMODEL__MIGRATOR:
				return basicSetMigrator(null, msgs);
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
			case EModelPackage.EMODEL__VERSION_ID:
				return getVersionId();
			case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
				return getDependentEPackages();
			case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
				if (resolve) return getResourceDescriptor();
				return basicGetResourceDescriptor();
			case EModelPackage.EMODEL__MIGRATOR:
				return getMigrator();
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
			case EModelPackage.EMODEL__VERSION_ID:
				setVersionId((VersionIdentifier)newValue);
				return;
			case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
				getDependentEPackages().clear();
				getDependentEPackages().addAll((Collection<? extends VersionedEPackageDescriptor>)newValue);
				return;
			case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
				setResourceDescriptor((ResourceDescriptor)newValue);
				return;
			case EModelPackage.EMODEL__MIGRATOR:
				setMigrator((Migrator)newValue);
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
			case EModelPackage.EMODEL__VERSION_ID:
				setVersionId(VERSION_ID_EDEFAULT);
				return;
			case EModelPackage.EMODEL__DEPENDENT_EPACKAGES:
				getDependentEPackages().clear();
				return;
			case EModelPackage.EMODEL__RESOURCE_DESCRIPTOR:
				setResourceDescriptor((ResourceDescriptor)null);
				return;
			case EModelPackage.EMODEL__MIGRATOR:
				setMigrator((Migrator)null);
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
		result.append(')');
		return result.toString();
	}

} //EModelImpl
