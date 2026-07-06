package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * The kind of EMF XML resource used to (de)serialize a model instance.
 */
public enum ResourceType implements Enumerator {

	XML(0, "XML", "XML"),
	XMI(1, "XMI", "XMI");

	public static final int XML_VALUE = 0;
	public static final int XMI_VALUE = 1;

	private static final ResourceType[] VALUES_ARRAY = new ResourceType[] { XML, XMI };

	public static final List<ResourceType> VALUES = Collections.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	public static ResourceType get(String literal) {
		for (ResourceType e : VALUES_ARRAY) {
			if (e.toString().equals(literal)) {
				return e;
			}
		}
		return null;
	}

	public static ResourceType getByName(String name) {
		for (ResourceType e : VALUES_ARRAY) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		return null;
	}

	public static ResourceType get(int value) {
		switch (value) {
		case XML_VALUE:
			return XML;
		case XMI_VALUE:
			return XMI;
		}
		return null;
	}

	private final int value;
	private final String name;
	private final String literal;

	private ResourceType(int value, String name, String literal) {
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
