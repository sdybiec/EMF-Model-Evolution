package com.humanfactor.emf.emodel;

import org.eclipse.emf.ecore.EObject;

/**
 * Binds an {@link OptionKey} to a value, forming one EMF load/save option on a
 * {@link ResourceDescriptor}.
 */
public interface SerializationOption extends EObject {

	OptionKey getKey();

	void setKey(OptionKey value);

	String getValue();

	void setValue(String value);

	/**
	 * @return the string value coerced to the key's data type. Derived
	 *         (implemented in a later phase).
	 */
	Object getValueObject();
}
