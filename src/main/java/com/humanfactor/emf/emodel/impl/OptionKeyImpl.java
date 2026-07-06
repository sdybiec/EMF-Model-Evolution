package com.humanfactor.emf.emodel.impl;

import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.impl.ENotificationImpl;
import org.eclipse.emf.ecore.impl.EObjectImpl;

import com.humanfactor.emf.emodel.EModelPackage;
import com.humanfactor.emf.emodel.OptionDataType;
import com.humanfactor.emf.emodel.OptionKey;

/**
 * Implementation of {@link OptionKey}.
 */
public class OptionKeyImpl extends EObjectImpl implements OptionKey {

	protected static final String NAME_EDEFAULT = null;
	protected String name = NAME_EDEFAULT;

	protected static final String LITERAL_EDEFAULT = null;
	protected String literal = LITERAL_EDEFAULT;

	protected static final OptionDataType DATA_TYPE_EDEFAULT = OptionDataType.BOOLEAN;
	protected OptionDataType dataType = DATA_TYPE_EDEFAULT;

	protected static final boolean LOAD_OPTION_EDEFAULT = false;
	protected boolean loadOption = LOAD_OPTION_EDEFAULT;

	protected static final boolean SAVE_OPTION_EDEFAULT = false;
	protected boolean saveOption = SAVE_OPTION_EDEFAULT;

	protected OptionKeyImpl() {
		super();
	}

	@Override
	protected EClass eStaticClass() {
		return EModelPackage.Literals.OPTION_KEY;
	}

	public String getName() {
		return name;
	}

	public void setName(String newName) {
		String oldName = name;
		name = newName;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__NAME, oldName, name));
	}

	public String getLiteral() {
		return literal;
	}

	public void setLiteral(String newLiteral) {
		String oldLiteral = literal;
		literal = newLiteral;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__LITERAL, oldLiteral,
					literal));
	}

	public OptionDataType getDataType() {
		return dataType;
	}

	public void setDataType(OptionDataType newDataType) {
		OptionDataType oldDataType = dataType;
		dataType = newDataType == null ? DATA_TYPE_EDEFAULT : newDataType;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__DATA_TYPE, oldDataType,
					dataType));
	}

	public boolean isLoadOption() {
		return loadOption;
	}

	public void setLoadOption(boolean newLoadOption) {
		boolean oldLoadOption = loadOption;
		loadOption = newLoadOption;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__LOAD_OPTION, oldLoadOption,
					loadOption));
	}

	public boolean isSaveOption() {
		return saveOption;
	}

	public void setSaveOption(boolean newSaveOption) {
		boolean oldSaveOption = saveOption;
		saveOption = newSaveOption;
		if (eNotificationRequired())
			eNotify(new ENotificationImpl(this, Notification.SET, EModelPackage.OPTION_KEY__SAVE_OPTION, oldSaveOption,
					saveOption));
	}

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

	@Override
	public void eSet(int featureID, Object newValue) {
		switch (featureID) {
		case EModelPackage.OPTION_KEY__NAME:
			setName((String) newValue);
			return;
		case EModelPackage.OPTION_KEY__LITERAL:
			setLiteral((String) newValue);
			return;
		case EModelPackage.OPTION_KEY__DATA_TYPE:
			setDataType((OptionDataType) newValue);
			return;
		case EModelPackage.OPTION_KEY__LOAD_OPTION:
			setLoadOption((Boolean) newValue);
			return;
		case EModelPackage.OPTION_KEY__SAVE_OPTION:
			setSaveOption((Boolean) newValue);
			return;
		}
		super.eSet(featureID, newValue);
	}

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

	@Override
	public String toString() {
		if (eIsProxy())
			return super.toString();
		StringBuilder result = new StringBuilder(super.toString());
		result.append(" (name: ").append(name);
		result.append(", literal: ").append(literal);
		result.append(", dataType: ").append(dataType);
		result.append(", loadOption: ").append(loadOption);
		result.append(", saveOption: ").append(saveOption).append(')');
		return result.toString();
	}
}
