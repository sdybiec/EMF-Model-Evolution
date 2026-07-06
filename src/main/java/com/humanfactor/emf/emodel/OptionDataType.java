package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * The data type of an {@link OptionKey} value, used to coerce the string value
 * of a serialization option into a typed object.
 */
public enum OptionDataType implements Enumerator {

	BOOLEAN(0, "Boolean", "Boolean"),
	STRING(1, "String", "String"),
	INTEGER(2, "Integer", "Integer");

	public static final int BOOLEAN_VALUE = 0;
	public static final int STRING_VALUE = 1;
	public static final int INTEGER_VALUE = 2;

	private static final OptionDataType[] VALUES_ARRAY = new OptionDataType[] { BOOLEAN, STRING, INTEGER };

	public static final List<OptionDataType> VALUES = Collections.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	public static OptionDataType get(String literal) {
		for (OptionDataType e : VALUES_ARRAY) {
			if (e.toString().equals(literal)) {
				return e;
			}
		}
		return null;
	}

	public static OptionDataType getByName(String name) {
		for (OptionDataType e : VALUES_ARRAY) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		return null;
	}

	public static OptionDataType get(int value) {
		switch (value) {
		case BOOLEAN_VALUE:
			return BOOLEAN;
		case STRING_VALUE:
			return STRING;
		case INTEGER_VALUE:
			return INTEGER;
		}
		return null;
	}

	private final int value;
	private final String name;
	private final String literal;

	private OptionDataType(int value, String name, String literal) {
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
