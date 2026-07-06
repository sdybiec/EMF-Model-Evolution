package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * Enumerates the standard EMF XML/XMI <em>load</em> option literals.
 */
public enum LoadOptionKeyType implements Enumerator {

	OPTION_DOM_USE_NAMESPACES_IN_SCOPE(0, "OPTION_DOM_USE_NAMESPACES_IN_SCOPE", "DOM_USE_NAMESPACES_IN_SCOPE"),
	OPTION_LAX_FEATURE_PROCESSING(1, "OPTION_LAX_FEATURE_PROCESSING", "LAX_FEATURE_PROCESSING"),
	OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS(2, "OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS",
			"RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS"),
	OPTION_RECORD_UNKNOWN_FEATURE(3, "OPTION_RECORD_UNKNOWN_FEATURE", "RECORD_UNKNOWN_FEATURE"),
	OPTION_USE_ENCODED_ATTRIBUTE_STYLE(4, "OPTION_USE_ENCODED_ATTRIBUTE_STYLE", "USE_ENCODED_ATTRIBUTE_STYLE"),
	OPTION_USE_LEXICAL_HANDLER(5, "OPTION_USE_LEXICAL_HANDLER", "USE_LEXICAL_HANDLER"),
	OPTION_DEFER_ATTACHMENT(6, "OPTION_DEFER_ATTACHMENT", "DEFER_ATTACHMENT"),
	OPTION_DEFER_IDREF_RESOLUTION(7, "OPTION_DEFER_IDREF_RESOLUTION", "DEFER_IDREF_RESOLUTION"),
	OPTION_USE_DEPRECATED_METHODS(8, "OPTION_USE_DEPRECATED_METHODS", "USE_DEPRECATED_METHODS"),
	OPTION_DISABLE_NOTIFY(9, "OPTION_DISABLE_NOTIFY", "DISABLE_NOTIFY");

	public static final int OPTION_DOM_USE_NAMESPACES_IN_SCOPE_VALUE = 0;
	public static final int OPTION_LAX_FEATURE_PROCESSING_VALUE = 1;
	public static final int OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS_VALUE = 2;
	public static final int OPTION_RECORD_UNKNOWN_FEATURE_VALUE = 3;
	public static final int OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE = 4;
	public static final int OPTION_USE_LEXICAL_HANDLER_VALUE = 5;
	public static final int OPTION_DEFER_ATTACHMENT_VALUE = 6;
	public static final int OPTION_DEFER_IDREF_RESOLUTION_VALUE = 7;
	public static final int OPTION_USE_DEPRECATED_METHODS_VALUE = 8;
	public static final int OPTION_DISABLE_NOTIFY_VALUE = 9;

	private static final LoadOptionKeyType[] VALUES_ARRAY = new LoadOptionKeyType[] {
			OPTION_DOM_USE_NAMESPACES_IN_SCOPE, OPTION_LAX_FEATURE_PROCESSING,
			OPTION_RECORD_ANY_TYPE_NAMESPACE_DECLARATIONS, OPTION_RECORD_UNKNOWN_FEATURE,
			OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OPTION_USE_LEXICAL_HANDLER, OPTION_DEFER_ATTACHMENT,
			OPTION_DEFER_IDREF_RESOLUTION, OPTION_USE_DEPRECATED_METHODS, OPTION_DISABLE_NOTIFY };

	public static final List<LoadOptionKeyType> VALUES = Collections.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	public static LoadOptionKeyType get(String literal) {
		for (LoadOptionKeyType e : VALUES_ARRAY) {
			if (e.toString().equals(literal)) {
				return e;
			}
		}
		return null;
	}

	public static LoadOptionKeyType getByName(String name) {
		for (LoadOptionKeyType e : VALUES_ARRAY) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		return null;
	}

	public static LoadOptionKeyType get(int value) {
		for (LoadOptionKeyType e : VALUES_ARRAY) {
			if (e.getValue() == value) {
				return e;
			}
		}
		return null;
	}

	private final int value;
	private final String name;
	private final String literal;

	private LoadOptionKeyType(int value, String name, String literal) {
		this.value = value;
		this.name = name;
		this.literal = literal;
	}

	public int getValue() {
		return value;
	}

	public String getName() {
		return name;
	}

	public String getLiteral() {
		return literal;
	}

	@Override
	public String toString() {
		return literal;
	}
}
