/**
 */
package com.humanfactor.emf.emodel.impl;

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
 * An implementation of the model object '<em><b>Evolution</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getName <em>Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getModels <em>Models</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getPackageEvolutions <em>Package Evolutions</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getMostRecentEModelVersion <em>Most Recent EModel Version</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getResourceDescriptors <em>Resource Descriptors</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getOptionKeys <em>Option Keys</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.EModelEvolutionImpl#getContentHandlers <em>Content Handlers</em>}</li>
 * </ul>
 *
 * @generated
 */
public class EModelEvolutionImpl extends EObjectImpl implements EModelEvolution {
	/**
	 * The default value of the '{@link #getName() <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getName()
	 * @generated
	 * @ordered
	 */
	protected static final String NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getName() <em>Name</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getName()
	 * @generated
	 * @ordered
	 */
	protected String name = NAME_EDEFAULT;

	/**
	 * The cached value of the '{@link #getModels() <em>Models</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getModels()
	 * @generated
	 * @ordered
	 */
	protected EList<EModel> models;

	/**
	 * The cached value of the '{@link #getPackageEvolutions() <em>Package Evolutions</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getPackageEvolutions()
	 * @generated
	 * @ordered
	 */
	protected EList<EPackageEvolution> packageEvolutions;

	/**
	 * The cached value of the '{@link #getResourceDescriptors() <em>Resource Descriptors</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getResourceDescriptors()
	 * @generated
	 * @ordered
	 */
	protected EList<ResourceDescriptor> resourceDescriptors;

	/**
	 * The cached value of the '{@link #getOptionKeys() <em>Option Keys</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getOptionKeys()
	 * @generated
	 * @ordered
	 */
	protected EList<OptionKey> optionKeys;

	/**
	 * The cached value of the '{@link #getContentHandlers() <em>Content Handlers</em>}' containment reference list.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getContentHandlers()
	 * @generated
	 * @ordered
	 */
	protected EList<ContentHandlerDescriptor> contentHandlers;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected EModelEvolutionImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.EMODEL_EVOLUTION;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getName() {
		return name;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setName(String newName) {
		String oldName = name;
		name = newName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.EMODEL_EVOLUTION__NAME, oldName, name));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<EModel> getModels() {
		if (models == null) {
			models = new EObjectContainmentEList<EModel>(EModel.class, this, EModelPackage.EMODEL_EVOLUTION__MODELS);
		}
		return models;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<EPackageEvolution> getPackageEvolutions() {
		if (packageEvolutions == null) {
			packageEvolutions = new EObjectContainmentEList<EPackageEvolution>(EPackageEvolution.class, this, EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS);
		}
		return packageEvolutions;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<ResourceDescriptor> getResourceDescriptors() {
		if (resourceDescriptors == null) {
			resourceDescriptors = new EObjectContainmentEList<ResourceDescriptor>(ResourceDescriptor.class, this, EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS);
		}
		return resourceDescriptors;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<OptionKey> getOptionKeys() {
		if (optionKeys == null) {
			optionKeys = new EObjectContainmentEList<OptionKey>(OptionKey.class, this, EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS);
		}
		return optionKeys;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public EList<ContentHandlerDescriptor> getContentHandlers() {
		if (contentHandlers == null) {
			contentHandlers = new EObjectContainmentEList<ContentHandlerDescriptor>(ContentHandlerDescriptor.class, this, EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS);
		}
		return contentHandlers;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
	 */
	public VersionedEPackageDescriptor findEPackageDescriptor(String packageId, VersionIdentifier versionId, EPackageDescriptorType ePackageDescriptorType) throws VersionedEPackageException {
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
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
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
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated NOT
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.EMODEL_EVOLUTION__MODELS:
				return ((InternalEList<?>)getModels()).basicRemove(otherEnd, msgs);
			case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
				return ((InternalEList<?>)getPackageEvolutions()).basicRemove(otherEnd, msgs);
			case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
				return ((InternalEList<?>)getResourceDescriptors()).basicRemove(otherEnd, msgs);
			case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
				return ((InternalEList<?>)getOptionKeys()).basicRemove(otherEnd, msgs);
			case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
				return ((InternalEList<?>)getContentHandlers()).basicRemove(otherEnd, msgs);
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@SuppressWarnings("unchecked")
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.EMODEL_EVOLUTION__NAME:
				setName((String)newValue);
				return;
			case EModelPackage.EMODEL_EVOLUTION__MODELS:
				getModels().clear();
				getModels().addAll((Collection<? extends EModel>)newValue);
				return;
			case EModelPackage.EMODEL_EVOLUTION__PACKAGE_EVOLUTIONS:
				getPackageEvolutions().clear();
				getPackageEvolutions().addAll((Collection<? extends EPackageEvolution>)newValue);
				return;
			case EModelPackage.EMODEL_EVOLUTION__RESOURCE_DESCRIPTORS:
				getResourceDescriptors().clear();
				getResourceDescriptors().addAll((Collection<? extends ResourceDescriptor>)newValue);
				return;
			case EModelPackage.EMODEL_EVOLUTION__OPTION_KEYS:
				getOptionKeys().clear();
				getOptionKeys().addAll((Collection<? extends OptionKey>)newValue);
				return;
			case EModelPackage.EMODEL_EVOLUTION__CONTENT_HANDLERS:
				getContentHandlers().clear();
				getContentHandlers().addAll((Collection<? extends ContentHandlerDescriptor>)newValue);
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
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

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (name: ");
		result.append(name);
		result.append(')');
		return result.toString();
	}

} //EModelEvolutionImpl
