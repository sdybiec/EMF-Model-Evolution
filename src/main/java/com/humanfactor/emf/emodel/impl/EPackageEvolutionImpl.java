package com.humanfactor.emf.emodel.impl;

import java.util.Collection;
import java.util.List;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;
import org.eclipse.emf.common.util.EList;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;
import org.eclipse.emf.ecore.util.EObjectContainmentEList;
import org.eclipse.emf.ecore.util.InternalEList;

import com.humanfactor.emf.emodel.DynamicEPackageDescriptor;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.GeneratedEPackageDescriptor;
import com.humanfactor.emf.emodel.NamespaceURIFormatter;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Implementation of {@link EPackageEvolution}.
 */
public class EPackageEvolutionImpl extends EObjectImpl implements EPackageEvolution {

	protected static final String PACKAGE_ID_EDEFAULT = null;
	protected String packageId = PACKAGE_ID_EDEFAULT;

	protected EList<DynamicEPackageDescriptor> dynamicEPackageDescriptors;

	protected EList<GeneratedEPackageDescriptor> generatedEPackageDescriptors;

	protected NamespaceURIFormatter nsURIFormatter;

	protected EPackageEvolutionImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.EPACKAGE_EVOLUTION;
	}

	public String getPackageId() {
		return packageId;
	}

	public void setPackageId(String newPackageId) {
		String oldPackageId = packageId;
		packageId = newPackageId;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID,
					oldPackageId, packageId));
	}

	public EList<DynamicEPackageDescriptor> getDynamicEPackageDescriptors() {
		if (dynamicEPackageDescriptors == null) {
			dynamicEPackageDescriptors = new EObjectContainmentEList<DynamicEPackageDescriptor>(
					DynamicEPackageDescriptor.class, this,
					EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS);
		}
		return dynamicEPackageDescriptors;
	}

	public EList<GeneratedEPackageDescriptor> getGeneratedEPackageDescriptors() {
		if (generatedEPackageDescriptors == null) {
			generatedEPackageDescriptors = new EObjectContainmentEList<GeneratedEPackageDescriptor>(
					GeneratedEPackageDescriptor.class, this,
					EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS);
		}
		return generatedEPackageDescriptors;
	}

	public NamespaceURIFormatter getNsURIFormatter() {
		return nsURIFormatter;
	}

	public NotificationChain basicSetNsURIFormatter(NamespaceURIFormatter newNsURIFormatter, NotificationChain msgs) {
		NamespaceURIFormatter oldNsURIFormatter = nsURIFormatter;
		nsURIFormatter = newNsURIFormatter;
		if (eNotificationRequired()) {
			ENotificationImpl notification = new ENotificationImpl(this, Notification.SET,
					EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, oldNsURIFormatter, newNsURIFormatter);
			if (msgs == null)
				msgs = notification;
			else
				msgs.add(notification);
		}
		return msgs;
	}

	public void setNsURIFormatter(NamespaceURIFormatter newNsURIFormatter) {
		if (newNsURIFormatter != nsURIFormatter) {
			NotificationChain msgs = null;
			if (nsURIFormatter != null)
				msgs = ((InternalEObject) nsURIFormatter).eInverseRemove(this,
						EOPPOSITE_FEATURE_BASE - EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, null, msgs);
			if (newNsURIFormatter != null)
				msgs = ((InternalEObject) newNsURIFormatter).eInverseAdd(this,
						EOPPOSITE_FEATURE_BASE - EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER, null, msgs);
			msgs = basicSetNsURIFormatter(newNsURIFormatter, msgs);
			if (msgs != null)
				msgs.dispatch();
		} else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER,
					newNsURIFormatter, newNsURIFormatter));
	}

	/**
	 * Finds the descriptor at {@code versionId} in the requested form. Phase 1
	 * lookup: scan the dynamic or generated list (per {@code type}) for a matching
	 * version.
	 */
	public VersionedEPackageDescriptor findEPackageDescriptor(VersionIdentifier versionId,
			EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException {
		List<? extends VersionedEPackageDescriptor> descriptors = (ePackageDescriptorType == EPackageDescriptorType.GENERATED)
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

	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
			return ((InternalEList<?>) getDynamicEPackageDescriptors()).basicRemove(otherEnd, msgs);
		case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
			return ((InternalEList<?>) getGeneratedEPackageDescriptors()).basicRemove(otherEnd, msgs);
		case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
			return basicSetNsURIFormatter(null, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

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

	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.EPACKAGE_EVOLUTION__PACKAGE_ID:
			setPackageId((String) newValue);
			return;
		case EModelPackage.EPACKAGE_EVOLUTION__DYNAMIC_EPACKAGE_DESCRIPTORS:
			getDynamicEPackageDescriptors().clear();
			getDynamicEPackageDescriptors().addAll((Collection<? extends DynamicEPackageDescriptor>) newValue);
			return;
		case EModelPackage.EPACKAGE_EVOLUTION__GENERATED_EPACKAGE_DESCRIPTORS:
			getGeneratedEPackageDescriptors().clear();
			getGeneratedEPackageDescriptors().addAll((Collection<? extends GeneratedEPackageDescriptor>) newValue);
			return;
		case EModelPackage.EPACKAGE_EVOLUTION__NS_URI_FORMATTER:
			setNsURIFormatter((NamespaceURIFormatter) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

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
			setNsURIFormatter((NamespaceURIFormatter) null);
			return;
		}
		super.eUnset(featureID);
	}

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

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (packageId: ").append(packageId).append(')');
		return result.toString();
	}
}
