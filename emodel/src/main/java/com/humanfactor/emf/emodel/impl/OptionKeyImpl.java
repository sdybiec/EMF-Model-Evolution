/**
 */
package com.humanfactor.emf.emodel.impl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;

import org.eclipse.emf.common.notify.Notification;

import org.eclipse.emf.ecore.EClass;

import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

/**
 * <!-- begin-user-doc -->
 * An implementation of the model object '<em><b>Option Key</b></em>'.
 * <!-- end-user-doc -->
 * <p>
 * The following features are implemented:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl#getName <em>Name</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl#getLiteral <em>Literal</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl#getDataType <em>Data Type</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl#isLoadOption <em>Load Option</em>}</li>
 *   <li>{@link com.humanfactor.emf.emodel.impl.OptionKeyImpl#isSaveOption <em>Save Option</em>}</li>
 * </ul>
 *
 * @generated
 */
public class OptionKeyImpl extends EObjectImpl implements OptionKey {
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
	 * The default value of the '{@link #getLiteral() <em>Literal</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getLiteral()
	 * @generated
	 * @ordered
	 */
	protected static final String LITERAL_EDEFAULT = null;

	/**
	 * The cached value of the '{@link #getLiteral() <em>Literal</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getLiteral()
	 * @generated
	 * @ordered
	 */
	protected String literal = LITERAL_EDEFAULT;

	/**
	 * The default value of the '{@link #getDataType() <em>Data Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getDataType()
	 * @generated
	 * @ordered
	 */
	protected static final OptionDataType DATA_TYPE_EDEFAULT = OptionDataType.BOOLEAN;

	/**
	 * The cached value of the '{@link #getDataType() <em>Data Type</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #getDataType()
	 * @generated
	 * @ordered
	 */
	protected OptionDataType dataType = DATA_TYPE_EDEFAULT;

	/**
	 * The default value of the '{@link #isLoadOption() <em>Load Option</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isLoadOption()
	 * @generated
	 * @ordered
	 */
	protected static final boolean LOAD_OPTION_EDEFAULT = false;

	/**
	 * The cached value of the '{@link #isLoadOption() <em>Load Option</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isLoadOption()
	 * @generated
	 * @ordered
	 */
	protected boolean loadOption = LOAD_OPTION_EDEFAULT;

	/**
	 * The default value of the '{@link #isSaveOption() <em>Save Option</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isSaveOption()
	 * @generated
	 * @ordered
	 */
	protected static final boolean SAVE_OPTION_EDEFAULT = false;

	/**
	 * The cached value of the '{@link #isSaveOption() <em>Save Option</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #isSaveOption()
	 * @generated
	 * @ordered
	 */
	protected boolean saveOption = SAVE_OPTION_EDEFAULT;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	protected OptionKeyImpl() {
		super();
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.OPTION_KEY;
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
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__NAME, oldName, name));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public String getLiteral() {
		return literal;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setLiteral(String newLiteral) {
		String oldLiteral = literal;
		literal = newLiteral;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__LITERAL, oldLiteral, literal));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public OptionDataType getDataType() {
		return dataType;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setDataType(OptionDataType newDataType) {
		OptionDataType oldDataType = dataType;
		dataType = newDataType == null ? DATA_TYPE_EDEFAULT : newDataType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__DATA_TYPE, oldDataType, dataType));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public boolean isLoadOption() {
		return loadOption;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setLoadOption(boolean newLoadOption) {
		boolean oldLoadOption = loadOption;
		loadOption = newLoadOption;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__LOAD_OPTION, oldLoadOption, loadOption));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public boolean isSaveOption() {
		return saveOption;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public void setSaveOption(boolean newSaveOption) {
		boolean oldSaveOption = saveOption;
		saveOption = newSaveOption;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__SAVE_OPTION, oldSaveOption, saveOption));
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public Object eGet(int featureID, boolean resolve, boolean coreType) {
		switch (featureID) {
			case EModelPackage.OPTION_KEY__NAME:
				return getName();
			case EModelPackage.OPTION_KEY__LITERAL:
				return getLiteral();
			case EModelPackage.OPTION_KEY__DATA_TYPE:
				return getDataType();
			case EModelPackage.OPTION_KEY__LOAD_OPTION:
				return isLoadOption();
			case EModelPackage.OPTION_KEY__SAVE_OPTION:
				return isSaveOption();
		}
		return super.eGet(featureID, resolve, coreType);
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
			case EModelPackage.OPTION_KEY__NAME:
				setName((String)newValue);
				return;
			case EModelPackage.OPTION_KEY__LITERAL:
				setLiteral((String)newValue);
				return;
			case EModelPackage.OPTION_KEY__DATA_TYPE:
				setDataType((OptionDataType)newValue);
				return;
			case EModelPackage.OPTION_KEY__LOAD_OPTION:
				setLoadOption((Boolean)newValue);
				return;
			case EModelPackage.OPTION_KEY__SAVE_OPTION:
				setSaveOption((Boolean)newValue);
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
			case EModelPackage.OPTION_KEY__NAME:
				setName(NAME_EDEFAULT);
				return;
			case EModelPackage.OPTION_KEY__LITERAL:
				setLiteral(LITERAL_EDEFAULT);
				return;
			case EModelPackage.OPTION_KEY__DATA_TYPE:
				setDataType(DATA_TYPE_EDEFAULT);
				return;
			case EModelPackage.OPTION_KEY__LOAD_OPTION:
				setLoadOption(LOAD_OPTION_EDEFAULT);
				return;
			case EModelPackage.OPTION_KEY__SAVE_OPTION:
				setSaveOption(SAVE_OPTION_EDEFAULT);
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
			case EModelPackage.OPTION_KEY__NAME:
				return NAME_EDEFAULT == null ? name != null : !NAME_EDEFAULT.equals(name);
			case EModelPackage.OPTION_KEY__LITERAL:
				return LITERAL_EDEFAULT == null ? literal != null : !LITERAL_EDEFAULT.equals(literal);
			case EModelPackage.OPTION_KEY__DATA_TYPE:
				return dataType != DATA_TYPE_EDEFAULT;
			case EModelPackage.OPTION_KEY__LOAD_OPTION:
				return loadOption != LOAD_OPTION_EDEFAULT;
			case EModelPackage.OPTION_KEY__SAVE_OPTION:
				return saveOption != SAVE_OPTION_EDEFAULT;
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
		result.append(", literal: ");
		result.append(literal);
		result.append(", dataType: ");
		result.append(dataType);
		result.append(", loadOption: ");
		result.append(loadOption);
		result.append(", saveOption: ");
		result.append(saveOption);
		result.append(')');
		return result.toString();
	}

} //OptionKeyImpl
