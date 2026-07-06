package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * Enumerates the standard EMF XML/XMI <em>save</em> option literals.
 */
public enum SaveOptionKeyType implements Enumerator {

	OPTION_KEEP_DEFAULT_CONTENT(1, "OPTION_KEEP_DEFAULT_CONTENT", "KEEP_DEFAULT_CONTENT"),
	OPTION_SAVE_TYPE_INFORMATION(2, "OPTION_SAVE_TYPE_INFORMATION", "SAVE_TYPE_INFORMATION"),
	OPTION_USE_ENCODED_ATTRIBUTE_STYLE(3, "OPTION_USE_ENCODED_ATTRIBUTE_STYLE", "USE_ENCODED_ATTRIBUTE_STYLE"),
	OPTION_DECLARE_XML(4, "OPTION_DECLARE_XML", "DECLARE_XML"),
	OPTION_FORMATTED(5, "OPTION_FORMATTED", "FORMATTED"),
	OPTION_SAVE_DOCTYPE(6, "OPTION_SAVE_DOCTYPE", "SAVE_DOCTYPE"),
	OPTION_SCHEMA_LOCATION(7, "OPTION_SCHEMA_LOCATION", "SCHEMA_LOCATION"),
	OPTION_SCHEMA_LOCATION_IMPLEMENTATION(8, "OPTION_SCHEMA_LOCATION_IMPLEMENTATION", "SCHEMA_LOCATION_IMPLEMENTATION"),
	OPTION_SKIP_ESCAPE(9, "OPTION_SKIP_ESCAPE", "SKIP_ESCAPE"),
	OPTION_SKIP_ESCAPE_URI(10, "OPTION_SKIP_ESCAPE_URI", "SKIP_ESCAPE_URI"),
	OPTION_CONFIGURATION_CACHE(11, "OPTION_CONFIGURATION_CACHE", "CONFIGURATION_CACHE"),
	OPTION_USE_FILE_BUFFER(12, "OPTION_USE_FILE_BUFFER", "USE_FILE_BUFFER"),
	OPTION_LINE_WIDTH(13, "OPTION_LINE_WIDTH", "LINE_WIDTH"),
	OPTION_FLUSH_THRESHOLD(14, "OPTION_FLUSH_THRESHOLD", "FLUSH_THRESHOLD"),
	OPTION_ENCODING(15, "OPTION_ENCODING", "ENCODING"),
	OPTION_XML_VERSION(16, "OPTION_XML_VERSION", "XML_VERSION"),
	OPTION_PROCESS_DANGLING_HREF(17, "OPTION_PROCESS_DANGLING_HREF", "PROCESS_DANGLING_HREF");

	public static final int OPTION_KEEP_DEFAULT_CONTENT_VALUE = 1;
	public static final int OPTION_SAVE_TYPE_INFORMATION_VALUE = 2;
	public static final int OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE = 3;
	public static final int OPTION_DECLARE_XML_VALUE = 4;
	public static final int OPTION_FORMATTED_VALUE = 5;
	public static final int OPTION_SAVE_DOCTYPE_VALUE = 6;
	public static final int OPTION_SCHEMA_LOCATION_VALUE = 7;
	public static final int OPTION_SCHEMA_LOCATION_IMPLEMENTATION_VALUE = 8;
	public static final int OPTION_SKIP_ESCAPE_VALUE = 9;
	public static final int OPTION_SKIP_ESCAPE_URI_VALUE = 10;
	public static final int OPTION_CONFIGURATION_CACHE_VALUE = 11;
	public static final int OPTION_USE_FILE_BUFFER_VALUE = 12;
	public static final int OPTION_LINE_WIDTH_VALUE = 13;
	public static final int OPTION_FLUSH_THRESHOLD_VALUE = 14;
	public static final int OPTION_ENCODING_VALUE = 15;
	public static final int OPTION_XML_VERSION_VALUE = 16;
	public static final int OPTION_PROCESS_DANGLING_HREF_VALUE = 17;

	private static final SaveOptionKeyType[] VALUES_ARRAY = new SaveOptionKeyType[] { OPTION_KEEP_DEFAULT_CONTENT,
			OPTION_SAVE_TYPE_INFORMATION, OPTION_USE_ENCODED_ATTRIBUTE_STYLE, OPTION_DECLARE_XML, OPTION_FORMATTED,
			OPTION_SAVE_DOCTYPE, OPTION_SCHEMA_LOCATION, OPTION_SCHEMA_LOCATION_IMPLEMENTATION, OPTION_SKIP_ESCAPE,
			OPTION_SKIP_ESCAPE_URI, OPTION_CONFIGURATION_CACHE, OPTION_USE_FILE_BUFFER, OPTION_LINE_WIDTH,
			OPTION_FLUSH_THRESHOLD, OPTION_ENCODING, OPTION_XML_VERSION, OPTION_PROCESS_DANGLING_HREF };

	public static final List<SaveOptionKeyType> VALUES = Collections.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	public static SaveOptionKeyType get(String literal) {
		for (SaveOptionKeyType e : VALUES_ARRAY) {
			if (e.toString().equals(literal)) {
				return e;
			}
		}
		return null;
	}

	public static SaveOptionKeyType getByName(String name) {
		for (SaveOptionKeyType e : VALUES_ARRAY) {
			if (e.getName().equals(name)) {
				return e;
			}
		}
		return null;
	}

	public static SaveOptionKeyType get(int value) {
		for (SaveOptionKeyType e : VALUES_ARRAY) {
			if (e.getValue() == value) {
				return e;
			}
		}
		return null;
	}

	private final int value;
	private final String name;
	private final String literal;

	private SaveOptionKeyType(int value, String name, String literal) {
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
