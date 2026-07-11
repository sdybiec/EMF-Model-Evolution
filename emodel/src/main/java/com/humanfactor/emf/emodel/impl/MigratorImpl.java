/**
 * <copyright>
 * </copyright>
 *
 * $Id: MigratorImpl.java,v 1.1 2010/11/21 21:15:46 sdybiec Exp $
 */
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

import com.humanfactor.emf.common.LoggingUtils;
import com.humanfactor.emf.emodel.EModel;
import com.humanfactor.emf.emodel.EModelEvolution;
import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.EModelPlugin;
import com.humanfactor.emf.emodel.Migrator;
import com.humanfactor.emf.emodel.registry.IMigrator;
import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * <!-- begin-user-doc --> An implementation of the model object
 * '<em><b>Migrator</b></em>'. <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.MigratorImpl#getNextEModel <em>Next EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.MigratorImpl#getSourceEModel <em>Source EModel</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.MigratorImpl#getSourceEModelPackageURI <em>Source EModel Package URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.MigratorImpl#getTargetEModelPackageURI <em>Target EModel Package URI</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.MigratorImpl#getMigratorClassName <em>Migrator Class Name</em>}</li>
 * </ul>
 *
 * @generated
 */
public class MigratorImpl extends EObjectImpl implements Migrator {
	/**
	 * The cached value of the '{@link #getNextEModel() <em>Next EModel</em>}' reference.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getNextEModel()
	 * @generated
	 * @ordered
	 */
	protected EModel nextEModel;

	/**
	 * The default value of the '{@link #getSourceEModelPackageURI() <em>Source EModel Package URI</em>}' attribute.
	 * <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * @see #getSourceEModelPackageURI()
	 * @generated
	 * @ordered
	 */
	protected static final String SOURCE_EMODEL_PACKAGE_URI_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getSourceEModelPackageURI() <em>Source EModel Package URI</em>}' attribute.
	 * <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * @see #getSourceEModelPackageURI()
	 * @generated
	 * @ordered
	 */
	protected String sourceEModelPackageURI = SOURCE_EMODEL_PACKAGE_URI_EDEFAULT;

	/**
	 * The default value of the '{@link #getTargetEModelPackageURI() <em>Target EModel Package URI</em>}' attribute.
	 * <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * @see #getTargetEModelPackageURI()
	 * @generated
	 * @ordered
	 */
	protected static final String TARGET_EMODEL_PACKAGE_URI_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getTargetEModelPackageURI() <em>Target EModel Package URI</em>}' attribute.
	 * <!-- begin-user-doc --> <!--
	 * end-user-doc -->
	 * @see #getTargetEModelPackageURI()
	 * @generated
	 * @ordered
	 */
	protected String targetEModelPackageURI = TARGET_EMODEL_PACKAGE_URI_EDEFAULT;

	/**
	 * The default value of the '{@link #getMigratorClassName() <em>Migrator Class Name</em>}' attribute.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getMigratorClassName()
	 * @generated
	 * @ordered
	 */
	protected static final String MIGRATOR_CLASS_NAME_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getMigratorClassName() <em>Migrator Class Name</em>}' attribute.
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @see #getMigratorClassName()
	 * @generated
	 * @ordered
	 */
	protected String migratorClassName = MIGRATOR_CLASS_NAME_EDEFAULT;

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	protected MigratorImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.MIGRATOR;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public EModel getNextEModel() {
		if (nextEModel != null && nextEModel.eIsProxy()) {
			InternalEObject oldNextEModel = (InternalEObject)nextEModel;
			nextEModel = (EModel)eResolveProxy(oldNextEModel);
			if (nextEModel != oldNextEModel) {
				if (eNotificationRequired())
					eNotify(new ENotificationImpl(this, Notification.RESOLVE, EModelPackage.MIGRATOR__NEXT_EMODEL, oldNextEModel, nextEModel));
			}
		}
		return nextEModel;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public EModel basicGetNextEModel() {
		return nextEModel;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setNextEModel(EModel newNextEModel) {
		EModel oldNextEModel = nextEModel;
		nextEModel = newNextEModel;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__NEXT_EMODEL, oldNextEModel, nextEModel));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public EModel getSourceEModel() {
		if (eContainerFeatureID() != EModelPackage.MIGRATOR__SOURCE_EMODEL) return null;
		return (EModel)eInternalContainer();
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public NotificationChain basicSetSourceEModel(EModel newSourceEModel, NotificationChain msgs) {
		msgs = eBasicSetContainer((InternalEObject)newSourceEModel, EModelPackage.MIGRATOR__SOURCE_EMODEL, msgs);
		return msgs;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setSourceEModel(EModel newSourceEModel) {
		if (newSourceEModel != eInternalContainer() || (eContainerFeatureID() != EModelPackage.MIGRATOR__SOURCE_EMODEL && newSourceEModel != null)) {
			if (EcoreUtil.isAncestor(this, newSourceEModel))
				throw new IllegalArgumentException("Recursive containment not allowed for " + toString());
			NotificationChain msgs = null;
			if (eInternalContainer() != null)
				msgs = eBasicRemoveFromContainer(msgs);
			if (newSourceEModel != null)
				msgs = ((InternalEObject)newSourceEModel).eInverseAdd(this, EModelPackage.EMODEL__MIGRATOR, EModel.class, msgs);
			msgs = basicSetSourceEModel(newSourceEModel, msgs);
			if (msgs != null) msgs.dispatch();
		}
		else if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__SOURCE_EMODEL, newSourceEModel, newSourceEModel));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public String getSourceEModelPackageURI() {
		return sourceEModelPackageURI;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setSourceEModelPackageURI(String newSourceEModelPackageURI) {
		String oldSourceEModelPackageURI = sourceEModelPackageURI;
		sourceEModelPackageURI = newSourceEModelPackageURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI, oldSourceEModelPackageURI, sourceEModelPackageURI));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public String getTargetEModelPackageURI() {
		return targetEModelPackageURI;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setTargetEModelPackageURI(String newTargetEModelPackageURI) {
		String oldTargetEModelPackageURI = targetEModelPackageURI;
		targetEModelPackageURI = newTargetEModelPackageURI;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI, oldTargetEModelPackageURI, targetEModelPackageURI));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public String getMigratorClassName() {
		return migratorClassName;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	public void setMigratorClassName(String newMigratorClassName) {
		String oldMigratorClassName = migratorClassName;
		migratorClassName = newMigratorClassName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.MIGRATOR__MIGRATOR_CLASS_NAME, oldMigratorClassName, migratorClassName));
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * 
	 * @generated NOT
	 */
	public EObject migrate(EObject sourceEObject, Monitor monitor) throws ModelEvolutionException {
		IMigrator migrator = getMigrator();
		try {
			return migrator.migrate(sourceEObject, monitor);
		} catch (ModelEvolutionException e) {
			throw new ModelEvolutionException(e);
		}
	}

	private IMigrator getMigrator() throws ModelEvolutionException {
		EModel eModel = (EModel) eContainer();
		String nsURI = eModel.getRootEPackage().getNsURI();
		IMigrator migrator = findMigrator(nsURI);
		if (migrator != null) {
			String targetPackageURI = migrator.getTargetEModelPackageURI();
			EModelEvolution evolution = (EModelEvolution) eModel.eContainer();
			EModel targetEModel = evolution.findEModel(targetPackageURI);
			if (targetEModel != null) {
				setNextEModel(targetEModel);
				migrator.setNextEModel(targetEModel);
			} else {
				LoggingUtils.logError(EModelPlugin.getPlugin(), "Can't find target EModel with nsURI '"
						+ targetPackageURI + "' specified in evolution migrator.");
			}
		} else {
			throw new ModelEvolutionException("No migrator found for model with nsURI '" + nsURI + "'");
		}
		return migrator;
	}

	private IMigrator findMigrator(String nsURI) {
		IMigrator migrator = IMigrator.Registry.INSTANCE.getMigrator(nsURI);
		return migrator;
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseAdd(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				if (eInternalContainer() != null)
					msgs = eBasicRemoveFromContainer(msgs);
				return basicSetSourceEModel((EModel)otherEnd, msgs);
		}
		return super.eInverseAdd(otherEnd, featureID, msgs);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eInverseRemove(InternalEObject otherEnd, int featureID, NotificationChain msgs) {
		switch (featureID) {
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				return basicSetSourceEModel(null, msgs);
		}
		return super.eInverseRemove(otherEnd, featureID, msgs);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public NotificationChain eBasicRemoveFromContainerFeature(NotificationChain msgs) {
		switch (eContainerFeatureID()) {
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				return eInternalContainer().eInverseRemove(this, EModelPackage.EMODEL__MIGRATOR, EModel.class, msgs);
		}
		return super.eBasicRemoveFromContainerFeature(msgs);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.MIGRATOR__NEXT_EMODEL:
				if (resolve) return getNextEModel();
				return basicGetNextEModel();
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				return getSourceEModel();
			case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
				return getSourceEModelPackageURI();
			case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
				return getTargetEModelPackageURI();
			case EModelPackage.MIGRATOR__MIGRATOR_CLASS_NAME:
				return getMigratorClassName();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.MIGRATOR__NEXT_EMODEL:
				setNextEModel((EModel)newValue);
				return;
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				setSourceEModel((EModel)newValue);
				return;
			case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
				setSourceEModelPackageURI((String)newValue);
				return;
			case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
				setTargetEModelPackageURI((String)newValue);
				return;
			case EModelPackage.MIGRATOR__MIGRATOR_CLASS_NAME:
				setMigratorClassName((String)newValue);
				return;
		}
		super.eSet(featureID, newValue);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eUnset(int featureID) {
		switch (featureID) {
			case EModelPackage.MIGRATOR__NEXT_EMODEL:
				setNextEModel((EModel)null);
				return;
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				setSourceEModel((EModel)null);
				return;
			case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
				setSourceEModelPackageURI(SOURCE_EMODEL_PACKAGE_URI_EDEFAULT);
				return;
			case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
				setTargetEModelPackageURI(TARGET_EMODEL_PACKAGE_URI_EDEFAULT);
				return;
			case EModelPackage.MIGRATOR__MIGRATOR_CLASS_NAME:
				setMigratorClassName(MIGRATOR_CLASS_NAME_EDEFAULT);
				return;
		}
		super.eUnset(featureID);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public boolean eIsSet(int featureID) {
		switch (featureID) {
			case EModelPackage.MIGRATOR__NEXT_EMODEL:
				return nextEModel != null;
			case EModelPackage.MIGRATOR__SOURCE_EMODEL:
				return getSourceEModel() != null;
			case EModelPackage.MIGRATOR__SOURCE_EMODEL_PACKAGE_URI:
				return SOURCE_EMODEL_PACKAGE_URI_EDEFAULT == null ? sourceEModelPackageURI != null : !SOURCE_EMODEL_PACKAGE_URI_EDEFAULT.equals(sourceEModelPackageURI);
			case EModelPackage.MIGRATOR__TARGET_EMODEL_PACKAGE_URI:
				return TARGET_EMODEL_PACKAGE_URI_EDEFAULT == null ? targetEModelPackageURI != null : !TARGET_EMODEL_PACKAGE_URI_EDEFAULT.equals(targetEModelPackageURI);
			case EModelPackage.MIGRATOR__MIGRATOR_CLASS_NAME:
				return MIGRATOR_CLASS_NAME_EDEFAULT == null ? migratorClassName != null : !MIGRATOR_CLASS_NAME_EDEFAULT.equals(migratorClassName);
		}
		return super.eIsSet(featureID);
	}

	/**
	 * <!-- begin-user-doc --> <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		if (eIsProxy()) return super.toString();

		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (sourceEModelPackageURI: ");
		result.append(sourceEModelPackageURI);
		result.append(", targetEModelPackageURI: ");
		result.append(targetEModelPackageURI);
		result.append(", migratorClassName: ");
		result.append(migratorClassName);
		result.append(')');
		return result.toString();
	}

} // MigratorImpl
