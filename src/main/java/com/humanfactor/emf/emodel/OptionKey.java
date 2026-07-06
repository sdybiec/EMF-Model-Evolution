package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EObject;

/**
 * A typed, reusable EMF option definition: its name, EMF option literal, data
 * type, and whether it applies on load and/or save.
 */
public interface OptionKey extends EObject {

	String getName();

	void setName(String value);

	String getLiteral();

	void setLiteral(String value);

	OptionDataType getDataType();

	void setDataType(OptionDataType value);

	boolean isLoadOption();

	void setLoadOption(boolean value);

	boolean isSaveOption();

	void setSaveOption(boolean value);
}
