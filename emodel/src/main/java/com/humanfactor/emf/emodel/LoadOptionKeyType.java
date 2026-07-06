/**
 */
package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * <!-- begin-user-doc -->
 * A representation of the literals of the enumeration '<em><b>Load Option Key Type</b></em>',
 * and utility methods for working with them.
 * <!-- end-user-doc -->
 * @see com.humanfactor.emf.emodel.EModelPackage#getLoadOptionKeyType()
 * @model
 * @generated
 */
public enum LoadOptionKeyType implements Enumerator {
	/**
	 * The '<em><b>OPTION DOM USE NAMESPACES IN SCOPE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DOM_USE_NAMESPACES_IN_SCOPE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_DOM_USE_NAMESPACES_IN_SCOPE(0, "OPTION_DOM_USE_NAMESPACES_IN_SCOPE", "DOM_USE_NAMESPACES_IN_SCOPE"),

	/**
	 * The '<em><b>OPTION LAX FEATURE PROCESSING</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_LAX_FEATURE_PROCESSING_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_LAX_FEATURE_PROCESSING(1, "OPTION_LAX_FEATURE_PROCESSING", "LAX_FEATURE_PROCESSING"),

	/**
	 * The '<em><b>OPTION RECORD ANY TYPE NAMESPACE DECLARATIONS</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS(2, "OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS", "RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS"),

	/**
	 * The '<em><b>OPTION RECORD UNKNOWN FEATURE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_RECORD_UNKNOWN_FEATURE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_RECORD_UNKNOWN_FEATURE(3, "OPTION_RECORD_UNKNOWN_FEATURE", "RECORD_UNKNOWN_FEATURE"),

	/**
	 * The '<em><b>OPTION USE ENCODED ATTRIBUTE STYLE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_USE_ENCODED_ATTRIBUTE_STYLE(4, "OPTION_USE_ENCODED_ATTRIBUTE_STYLE", "USE_ENCODED_ATTRIBUTE_STYLE"),

	/**
	 * The '<em><b>OPTION USE LEXICAL HANDLER</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_LEXICAL_HANDLER_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_USE_LEXICAL_HANDLER(5, "OPTION_USE_LEXICAL_HANDLER", "USE_LEXICAL_HANDLER"),

	/**
	 * The '<em><b>OPTION DEFER ATTACHMENT</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DEFER_ATTACHMENT_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_DEFER_ATTACHMENT(6, "OPTION_DEFER_ATTACHMENT", "DEFER_ATTACHMENT"),

	/**
	 * The '<em><b>OPTION DEFER IDREF RESOLUTION</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DEFER_IDREF_RESOLUTION_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_DEFER_IDREF_RESOLUTION(7, "OPTION_DEFER_IDREF_RESOLUTION", "DEFER_IDREF_RESOLUTION"),

	/**
	 * The '<em><b>OPTION USE DEPRECATED METHODS</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_DEPRECATED_METHODS_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_USE_DEPRECATED_METHODS(8, "OPTION_USE_DEPRECATED_METHODS", "USE_DEPRECATED_METHODS"),

	/**
	 * The '<em><b>OPTION DISABLE NOTIFY</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DISABLE_NOTIFY_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_DISABLE_NOTIFY(9, "OPTION_DISABLE_NOTIFY", "DISABLE_NOTIFY");

	/**
	 * The '<em><b>OPTION DOM USE NAMESPACES IN SCOPE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DOM_USE_NAMESPACES_IN_SCOPE
	 * @model literal="DOM_USE_NAMESPACES_IN_SCOPE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_DOM_USE_NAMESPACES_IN_SCOPE_VALUE = 0;

	/**
	 * The '<em><b>OPTION LAX FEATURE PROCESSING</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_LAX_FEATURE_PROCESSING
	 * @model literal="LAX_FEATURE_PROCESSING"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_LAX_FEATURE_PROCESSING_VALUE = 1;

	/**
	 * The '<em><b>OPTION RECORD ANY TYPE NAMESPACE DECLARATIONS</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS
	 * @model literal="RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS_VALUE = 2;

	/**
	 * The '<em><b>OPTION RECORD UNKNOWN FEATURE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_RECORD_UNKNOWN_FEATURE
	 * @model literal="RECORD_UNKNOWN_FEATURE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_RECORD_UNKNOWN_FEATURE_VALUE = 3;

	/**
	 * The '<em><b>OPTION USE ENCODED ATTRIBUTE STYLE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_ENCODED_ATTRIBUTE_STYLE
	 * @model literal="USE_ENCODED_ATTRIBUTE_STYLE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE = 4;

	/**
	 * The '<em><b>OPTION USE LEXICAL HANDLER</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_LEXICAL_HANDLER
	 * @model literal="USE_LEXICAL_HANDLER"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_USE_LEXICAL_HANDLER_VALUE = 5;

	/**
	 * The '<em><b>OPTION DEFER ATTACHMENT</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DEFER_ATTACHMENT
	 * @model literal="DEFER_ATTACHMENT"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_DEFER_ATTACHMENT_VALUE = 6;

	/**
	 * The '<em><b>OPTION DEFER IDREF RESOLUTION</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DEFER_IDREF_RESOLUTION
	 * @model literal="DEFER_IDREF_RESOLUTION"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_DEFER_IDREF_RESOLUTION_VALUE = 7;

	/**
	 * The '<em><b>OPTION USE DEPRECATED METHODS</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_DEPRECATED_METHODS
	 * @model literal="USE_DEPRECATED_METHODS"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_USE_DEPRECATED_METHODS_VALUE = 8;

	/**
	 * The '<em><b>OPTION DISABLE NOTIFY</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DISABLE_NOTIFY
	 * @model literal="DISABLE_NOTIFY"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_DISABLE_NOTIFY_VALUE = 9;

	/**
	 * An array of all the '<em><b>Load Option Key Type</b></em>' enumerators.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private static final LoadOptionKeyType[] VALUES_ARRAY =
		new LoadOptionKeyType[] {
			OPTION_DOM_USE_NAMESPACES_IN_SCOPE,
			OPTION_LAX_FEATURE_PROCESSING,
			OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS,
			OPTION_RECORD_UNKNOWN_FEATURE,
			OPTION_USE_ENCODED_ATTRIBUTE_STYLE,
			OPTION_USE_LEXICAL_HANDLER,
			OPTION_DEFER_ATTACHMENT,
			OPTION_DEFER_IDREF_RESOLUTION,
			OPTION_USE_DEPRECATED_METHODS,
			OPTION_DISABLE_NOTIFY,
		};

	/**
	 * A public read-only list of all the '<em><b>Load Option Key Type</b></em>' enumerators.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public static final List<LoadOptionKeyType> VALUES = Collections.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	/**
	 * Returns the '<em><b>Load Option Key Type</b></em>' literal with the specified literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param literal the literal.
	 * @return the matching enumerator or <code>null</code>.
	 * @generated
	 */
	public static LoadOptionKeyType get(String literal) {
		for (int i = 0; i < VALUES_ARRAY.length; ++i) {
			LoadOptionKeyType result = VALUES_ARRAY[i];
			if (result.toString().equals(literal)) {
				return result;
			}
		}
		return null;
	}

	/**
	 * Returns the '<em><b>Load Option Key Type</b></em>' literal with the specified name.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param name the name.
	 * @return the matching enumerator or <code>null</code>.
	 * @generated
	 */
	public static LoadOptionKeyType getByName(String name) {
		for (int i = 0; i < VALUES_ARRAY.length; ++i) {
			LoadOptionKeyType result = VALUES_ARRAY[i];
			if (result.getName().equals(name)) {
				return result;
			}
		}
		return null;
	}

	/**
	 * Returns the '<em><b>Load Option Key Type</b></em>' literal with the specified integer value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the integer value.
	 * @return the matching enumerator or <code>null</code>.
	 * @generated
	 */
	public static LoadOptionKeyType get(int value) {
		switch (value) {
			case OPTION_DOM_USE_NAMESPACES_IN_SCOPE_VALUE: return OPTION_DOM_USE_NAMESPACES_IN_SCOPE;
			case OPTION_LAX_FEATURE_PROCESSING_VALUE: return OPTION_LAX_FEATURE_PROCESSING;
			case OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS_VALUE: return OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS;
			case OPTION_RECORD_UNKNOWN_FEATURE_VALUE: return OPTION_RECORD_UNKNOWN_FEATURE;
			case OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE: return OPTION_USE_ENCODED_ATTRIBUTE_STYLE;
			case OPTION_USE_LEXICAL_HANDLER_VALUE: return OPTION_USE_LEXICAL_HANDLER;
			case OPTION_DEFER_ATTACHMENT_VALUE: return OPTION_DEFER_ATTACHMENT;
			case OPTION_DEFER_IDREF_RESOLUTION_VALUE: return OPTION_DEFER_IDREF_RESOLUTION;
			case OPTION_USE_DEPRECATED_METHODS_VALUE: return OPTION_USE_DEPRECATED_METHODS;
			case OPTION_DISABLE_NOTIFY_VALUE: return OPTION_DISABLE_NOTIFY;
		}
		return null;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private final int value;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private final String name;

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private final String literal;

	/**
	 * Only this class can construct instances.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private LoadOptionKeyType(int value, String name, String literal) {
		this.value = value;
		this.name = name;
		this.literal = literal;
	}

	/**
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public int getValue() {
	  return value;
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
	public String getLiteral() {
	  return literal;
	}

	/**
	 * Returns the literal value of the enumerator, which is its string representation.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	@Override
	public String toString() {
		return literal;
	}
	
} //LoadOptionKeyType
