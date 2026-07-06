package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * Selects the form of a versioned EPackage: a dynamic EPackage (loaded from an
 * {@code .ecore} file) or a generated EPackage (the generated Java singleton).
 */
public enum EPackageDescriptorType implements Enumerator {

	DYNAMIC(0, "dynamic", "dynamic"),
	GENERATED(1, "generated", "generated");

	public static final int DYNAMIC_VALUE = 0;
	public static final int GENERATED_VALUE = 1;

	private static final EPackageDescriptorType[] VALUES_ARRAY = new EPackageDescriptorType[] { DYNAMIC, GENERATED };

	public static final List<EPackageDescriptorType> VALUES = Collections
			.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	public static EPackageDescriptorType get(String literal) {
		for (EPackageDescriptorType e : VALUES_ARRAY) {
			if (e.toString().equals(literal)) {
				return e;
			}
		}
		return null;
	}

	public static EPackageDescriptorType getByName(String name) {
		for (EPackageDescriptorType e : VALUES_ARRAY) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		return null;
	}

	public static EPackageDescriptorType get(int value) {
		switch (value) {
		case DYNAMIC_VALUE:
			return DYNAMIC;
		case GENERATED_VALUE:
			return GENERATED;
		}
		return null;
	}

	private final int value;
	private final String name;
	private final String literal;

	private EPackageDescriptorType(int value, String name, String literal) {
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
