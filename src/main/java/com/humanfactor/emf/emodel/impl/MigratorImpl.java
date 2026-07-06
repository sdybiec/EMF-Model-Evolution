package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.NotificationChain;
import org.eclipse.emf.common.util.Monitor;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;
import org.eclipse.emf.ecore.util.EcoreUtil;

import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * Implementation of {@link Migrator}.
 */
public class MigratorImpl extends EObjectImpl implements Migrator {

	protected EModel nextEModel;

	protected static final String SOURCE_EMODEL_PACKAGE_URI_EDEFAULT = null;
	protected String sourceEModelPackageURI = SOURCE_EMODEL_PACKAGE_URI_EDEFAULT;

	protected static final String TARGET_EMODEL_PACKAGE_URI_EDEFAULT = null;
	protected String targetEModelPackageURI = TARGET_EMODEL_PACKAGE_URI_EDEFAULT;

	protected MigratorImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.MIGRATOR;
	}

	public EModel getNextEModel() {
		if (nextEModel != null && nextEModel.eIsProxy()) {
			InternalEObject oldNextEModel = (InternalEObject) nextEModel;
			nextEModel = (EModel) eResolveProxy(oldNextEModel);
			if (nextEModel != oldNextEModel) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.MIGRATOR__NEXT_EMODEL,
							oldNextEModel, nextEModel));
			}
		}
		return nextEModel;
	}

	public EModel basicGetNextEModel() {
		return nextEModel;
	}

	public void setNextEModel(EModel newNextEModel) {
		EModel oldNextEModel = nextEModel;
		nextEModel = newNextEModel;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__NEXT_EMODEL, oldNextEModel,
					nextEModel));
	}

	public EModel getSourceEModel() {
		if (eContainerFeatureID() != EModelPackage.MIGRATOR__SOURCE_EMODEL)
			return null;
		return (EModel) eInternalContainer();
	}

	public NotificationChain basicSetSourceEModel(EModel newSourceEModel, NotificationChain msgs) {
		msgs = eBasicSetContainer((InternalEObject) newSourceEModel, EModelPackage.MIGRATOR__SOURCE_EMODEL, msgs);
		return msgs;
	}

	public void setSourceEModel(EModel newSourceEModel) {
		if (newSourceEModel != eInternalContainer()
				|| (eContainerFeatureID() != EModelPackage.MIGRATOR__SOURCE_EMODEL && newSourceEModel != null)) {
			if (EcoreUtil.isAncestor(this, newSourceEModel))
				throw new IllegalArgumentException("Recursive containment not allowed for " + toString());
			NotificationChain msgs = null;
			if (eInternalContainer() != null)
				msgs = eBasicRemoveFromContainer(msgs);
			if (newSourceEModel != null)
				msgs = ((InternalEObject) newSourceEModel).eInverseAdd(this, EModelPackage.EMODEL__MIGRATOR,
						EModel.class, msgs);
			msgs = basicSetSourceEModel(newSourceEModel, msgs);
			if (msgs != null)
				msgs.dispatch();
		} else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__SOURCE_EMODEL, newSourceEModel,
					newSourceEModel));
	}

	public String getSourceEModelPackageURI() {
		return sourceEModelPackageURI;
	}

	public void setSourceEModelPackageURI(String newSourceEModelPackageURI) {
		String oldSourceEModelPackageURI = sourceEModelPackageURI;
		sourceEModelPackageURI = newSourceEModelPackageURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI,
					oldSourceEModelPackageURI, sourceEModelPackageURI));
	}

	public String getTargetEModelPackageURI() {
		return targetEModelPackageURI;
	}

	public void setTargetEModelPackageURI(String newTargetEModelPackageURI) {
		String oldTargetEModelPackageURI = targetEModelPackageURI;
		targetEModelPackageURI = newTargetEModelPackageURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI,
					oldTargetEModelPackageURI, targetEModelPackageURI));
	}

	/**
	 * @generated NOT — implemented in a later phase (Phase 4: migration engine).
	 */
	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		throw new UnsupportedOperationException("migrate() is implemented in a later phase (Phase 4).");
	}

	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			if (eInternalContainer() != null)
				msgs = eBasicRemoveFromContainer(msgs);
			return basicSetSourceEModel((EModel) otherEnd, msgs);
		}
		return super.eInverseAdd(otherEnd, featureID, msgs);
	}

	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			return basicSetSourceEModel(null, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	@Override
	public NotificationChain eBasicRemoveFromContainerFeature(NotificationChain msgs) {
		switch (eContainerFeatureID()) {
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			return eInternalContainer().eInverseRemove(this, EModelPackage.EMODEL__MIGRATOR, EModel.class, msgs);
		}
		return super.eBasicRemoveFromContainerFeature(msgs);
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.MIGRATOR__NEXT_EMODEL:
			if (resolve)
				return getNextEModel();
			return basicGetNextEModel();
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			return getSourceEModel();
		case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
			return getSourceEModelPackageURI();
		case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
			return getTargetEModelPackageURI();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.MIGRATOR__NEXT_EMODEL:
			setNextEModel((EModel) newValue);
			return;
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			setSourceEModel((EModel) newValue);
			return;
		case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
			setSourceEModelPackageURI((String) newValue);
			return;
		case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
			setTargetEModelPackageURI((String) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.MIGRATOR__NEXT_EMODEL:
			setNextEModel((EModel) null);
			return;
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			setSourceEModel((EModel) null);
			return;
		case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
			setSourceEModelPackageURI(SOURCE_EMODEL_PACKAGE_URI_EDEFAULT);
			return;
		case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
			setTargetEModelPackageURI(TARGET_EMODEL_PACKAGE_URI_EDEFAULT);
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.MIGRATOR__NEXT_EMODEL:
			return nextEModel != null;
		case EModelPackage.MIGRATOR__SOURCE_EMODEL:
			return getSourceEModel() != null;
		case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
			return SOURCE_EMODEL_PACKAGE_URI_EDEFAULT == null ? sourceEModelPackageURI != null
					: !SOURCE_EMODEL_PACKAGE_URI_EDEFAULT.equals(sourceEModelPackageURI);
		case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
			return TARGET_EMODEL_PACKAGE_URI_EDEFAULT == null ? targetEModelPackageURI != null
					: !TARGET_EMODEL_PACKAGE_URI_EDEFAULT.equals(targetEModelPackageURI);
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (sourceEModelPackageURI: ").append(sourceEModelPackageURI);
		result.append(", targetEModelPackageURI: ").append(targetEModelPackageURI).append(')');
		return result.toString();
	}
}
