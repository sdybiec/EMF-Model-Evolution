package com.humanfactor.emf.emodel.impl;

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

import com.humanfactor.emf.emodel.ContentHandlerDescriptor;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EPackageDescriptorType;
import com.humanfactor.emf.emodel.EPackageEvolution;
import com.humanfactor.emf.emodel.OptionKey;
import com.humanfactor.emf.emodel.ResourceDescriptor;
import com.humanfactor.emf.emodel.VersionedEPackageDescriptor;
import com.humanfactor.emf.emodel.epackage.util.VersionedEPackageException;
import com.humanfactor.emf.upgrade.ModelEvolutionException;
import com.humanfactor.emf.upgrade.VersionIdentifier;

/**
 * Implementation of {@link EModelEvolution}, including the Phase 1 lookup
 * operations that drive the upgrade pipeline.
 */
public class EModelEvolutionImpl extends EObjectImpl implements EModelEvolution {

	protected static final String NAME_EDEFAULT = null;
	protected String name = NAME_EDEFAULT;

	protected EList<EModel> models;

	protected EList<EPackageEvolution> packageEvolutions;

	protected EList<ResourceDescriptor> resourceDescriptors;

	protected EList<OptionKey> optionKeys;

	protected EList<ContentHandlerDescriptor> contentHandlers;

	protected EModelEvolutionImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.EMODEL_EVOLUTION;
	}

	public String getName() {
		return name;
	}

	public void setName(String newName) {
		String oldName = name;
		name = newName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL_EVOLUTION__NAME, oldName, name));
	}

	public EList<EModel> getModels() {
		if (models == null) {
			models = new EObjectContainmentEList<EModel>(EModel.class, this, EModelPackage.EMODEL_EVOLUTION__MODELS);
		}
		return models;
	}

	public EList<EPackageEvolution> getPackageEvolutions() {
		if (packageEvolutions == null) {
			packageEvolutions = new EObjectContainmentEList<EPackageEvolution>(EPackageEvolution.class, this,
					EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS);
		}
		return packageEvolutions;
	}

	/**
	 * Derived: the {@link EModel} with the greatest {@code versionId}; the default
	 * upgrade target.
	 */
	public EModel getMostRecentEModelVersion() {
		EModel mostRecent = null;
		for (EModel model : getModels()) {
			if (mostRecent == null) {
				mostRecent = model;
				continue;
			}
			VersionIdentifier candidate = model.getVersionId();
			VersionIdentifier best = mostRecent.getVersionId();
			if (candidate != null && (best == null || candidate.isGreaterThan(best))) {
				mostRecent = model;
			}
		}
		return mostRecent;
	}

	public EList<ResourceDescriptor> getResourceDescriptors() {
		if (resourceDescriptors == null) {
			resourceDescriptors = new EObjectContainmentEList<ResourceDescriptor>(ResourceDescriptor.class, this,
					EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS);
		}
		return resourceDescriptors;
	}

	public EList<OptionKey> getOptionKeys() {
		if (optionKeys == null) {
			optionKeys = new EObjectContainmentEList<OptionKey>(OptionKey.class, this,
					EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS);
		}
		return optionKeys;
	}

	public EList<ContentHandlerDescriptor> getContentHandlers() {
		if (contentHandlers == null) {
			contentHandlers = new EObjectContainmentEList<ContentHandlerDescriptor>(ContentHandlerDescriptor.class, this,
					EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS);
		}
		return contentHandlers;
	}

	/**
	 * Finds the descriptor for the given package ID / version / form by delegating
	 * to the matching {@link EPackageEvolution}.
	 */
	public VersionedEPackageDescriptor findEPackageDescriptor(String packageId, VersionIdentifier versionId,
			EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException {
		VersionedEPackageDescriptor ePackageDescriptor = null;
		for (EPackageEvolution ePackageEvolution : getPackageEvolutions()) {
			if (packageId != null && packageId.equals(ePackageEvolution.getPackageId())) {
				ePackageDescriptor = ePackageEvolution.findEPackageDescriptor(versionId, ePackageDescriptorType);
				if (ePackageDescriptor != null) {
					break;
				}
			}
		}
		return ePackageDescriptor;
	}

	/**
	 * @return the {@link EModel} whose {@code versionId} equals {@code versionId},
	 *         or {@code null}.
	 */
	public EModel findEModel(VersionIdentifier versionId) throws ModelEvolutionException {
		for (EModel model : getModels()) {
			VersionIdentifier modelVersionId = model.getVersionId();
			if (versionId == null ? modelVersionId == null : versionId.equals(modelVersionId)) {
				return model;
			}
		}
		return null;
	}

	/**
	 * @return the {@link EModel} whose resource descriptor declares
	 *         {@code contentType}, or {@code null}.
	 */
	public EModel findEModel(String contentType) throws ModelEvolutionException {
		for (EModel model : getModels()) {
			ResourceDescriptor resourceDescriptor = model.getResourceDescriptor();
			if (resourceDescriptor != null) {
				String modelContentType = resourceDescriptor.getContentType();
				if (contentType == null ? modelContentType == null : contentType.equals(modelContentType)) {
					return model;
				}
			}
		}
		return null;
	}

	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
		case EModelPackage.EMODEL_EVOLUTION__MODELS:
			return ((InternalEList<?>) getModels()).basicRemove(otherEnd, msgs);
		case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
			return ((InternalEList<?>) getPackageEvolutions()).basicRemove(otherEnd, msgs);
		case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
			return ((InternalEList<?>) getResourceDescriptors()).basicRemove(otherEnd, msgs);
		case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
			return ((InternalEList<?>) getOptionKeys()).basicRemove(otherEnd, msgs);
		case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
			return ((InternalEList<?>) getContentHandlers()).basicRemove(otherEnd, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
		case EModelPackage.EMODEL_EVOLUTION__NAME:
			return getName();
		case EModelPackage.EMODEL_EVOLUTION__MODELS:
			return getModels();
		case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
			return getPackageEvolutions();
		case EModelPackage.EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION:
			return getMostRecentEModelVersion();
		case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
			return getResourceDescriptors();
		case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
			return getOptionKeys();
		case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
			return getContentHandlers();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.EMODEL_EVOLUTION__NAME:
			setName((String) newValue);
			return;
		case EModelPackage.EMODEL_EVOLUTION__MODELS:
			getModels().clear();
			getModels().addAll((Collection<? extends EModel>) newValue);
			return;
		case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
			getPackageEvolutions().clear();
			getPackageEvolutions().addAll((Collection<? extends EPackageEvolution>) newValue);
			return;
		case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
			getResourceDescriptors().clear();
			getResourceDescriptors().addAll((Collection<? extends ResourceDescriptor>) newValue);
			return;
		case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
			getOptionKeys().clear();
			getOptionKeys().addAll((Collection<? extends OptionKey>) newValue);
			return;
		case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
			getContentHandlers().clear();
			getContentHandlers().addAll((Collection<? extends ContentHandlerDescriptor>) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
		case EModelPackage.EMODEL_EVOLUTION__NAME:
			setName(NAME_EDEFAULT);
			return;
		case EModelPackage.EMODEL_EVOLUTION__MODELS:
			getModels().clear();
			return;
		case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
			getPackageEvolutions().clear();
			return;
		case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
			getResourceDescriptors().clear();
			return;
		case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
			getOptionKeys().clear();
			return;
		case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
			getContentHandlers().clear();
			return;
		}
		super.eUnset(featureID);
	}

	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
		case EModelPackage.EMODEL_EVOLUTION__NAME:
			return NAME_EDEFAULT == null ? name != null : !NAME_EDEFAULT.equals(name);
		case EModelPackage.EMODEL_EVOLUTION__MODELS:
			return models != null && !models.isEmpty();
		case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
			return packageEvolutions != null && !packageEvolutions.isEmpty();
		case EModelPackage.EMODEL_EVOLUTION__MOST_RECENT_EMODEL_VERSION:
			return getMostRecentEModelVersion() != null;
		case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
			return resourceDescriptors != null && !resourceDescriptors.isEmpty();
		case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
			return optionKeys != null && !optionKeys.isEmpty();
		case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
			return contentHandlers != null && !contentHandlers.isEmpty();
		}
		return super.eIsSet(featureID);
	}

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (name: ").append(name).append(')');
		return result.toString();
	}
}
