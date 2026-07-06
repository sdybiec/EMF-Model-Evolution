/**
 */
package com.humanfactor.emf.emodel;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.common.util.Enumerator;

/**
 * <!-- begin-user-doc -->
 * A representation of the literals of the enumeration '<em><b>Save Option Key Type</b></em>',
 * and utility methods for working with them.
 * <!-- end-user-doc -->
 * @see com.humanfactor.emf.emodel.EModelPackage#getSaveOptionKeyType()
 * @model
 * @generated
 */
public enum SaveOptionKeyType implements Enumerator {
	/**
	 * The '<em><b>OPTION KEEP DEFAULT CONTENT</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_KEEP_DEFAULT_CONTENT_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_KEEP_DEFAULT_CONTENT(1, "OPTION_KEEP_DEFAULT_CONTENT", "KEEP_DEFAULT_CONTENT"),

	/**
	 * The '<em><b>OPTION SAVE TYPE INFORMATION</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SAVE_TYPE_INFORMATION_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_SAVE_TYPE_INFORMATION(2, "OPTION_SAVE_TYPE_INFORMATION", "SAVE_TYPE_INFORMATION"),

	/**
	 * The '<em><b>OPTION USE ENCODED ATTRIBUTE STYLE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_USE_ENCODED_ATTRIBUTE_STYLE(3, "OPTION_USE_ENCODED_ATTRIBUTE_STYLE", "USE_ENCODED_ATTRIBUTE_STYLE"),

	/**
	 * The '<em><b>OPTION DECLARE XML</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DECLARE_XML_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_DECLARE_XML(4, "OPTION_DECLARE_XML", "DECLARE_XML"),

	/**
	 * The '<em><b>OPTION FORMATTED</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_FORMATTED_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_FORMATTED(5, "OPTION_FORMATTED", "FORMATTED"),

	/**
	 * The '<em><b>OPTION SAVE DOCTYPE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SAVE_DOCTYPE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_SAVE_DOCTYPE(6, "OPTION_SAVE_DOCTYPE", "SAVE_DOCTYPE"),

	/**
	 * The '<em><b>OPTION SCHEMA LOCATION</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SCHEMA_LOCATION_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_SCHEMA_LOCATION(7, "OPTION_SCHEMA_LOCATION", "SCHEMA_LOCATION"),

	/**
	 * The '<em><b>OPTION SCHEMA LOCATION IMPLEMENTATION</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SCHEMA_LOCATION_IMPLEMENTATION_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_SCHEMA_LOCATION_IMPLEMENTATION(8, "OPTION_SCHEMA_LOCATION_IMPLEMENTATION", "SCHEMA_LOCATION_IMPLEMENTATION"),

	/**
	 * The '<em><b>OPTION SKIP ESCAPE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SKIP_ESCAPE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_SKIP_ESCAPE(9, "OPTION_SKIP_ESCAPE", "SKIP_ESCAPE"),

	/**
	 * The '<em><b>OPTION SKIP ESCAPE URI</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SKIP_ESCAPE_URI_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_SKIP_ESCAPE_URI(10, "OPTION_SKIP_ESCAPE_URI", "SKIP_ESCAPE_URI"),

	/**
	 * The '<em><b>OPTION CONFIGURATION CACHE</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_CONFIGURATION_CACHE_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_CONFIGURATION_CACHE(11, "OPTION_CONFIGURATION_CACHE", "CONFIGURATION_CACHE"),

	/**
	 * The '<em><b>OPTION USE FILE BUFFER</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_FILE_BUFFER_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_USE_FILE_BUFFER(12, "OPTION_USE_FILE_BUFFER", "USE_FILE_BUFFER"),

	/**
	 * The '<em><b>OPTION LINE WIDTH</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_LINE_WIDTH_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_LINE_WIDTH(13, "OPTION_LINE_WIDTH", "LINE_WIDTH"),

	/**
	 * The '<em><b>OPTION FLUSH THRESHOLD</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_FLUSH_THRESHOLD_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_FLUSH_THRESHOLD(14, "OPTION_FLUSH_THRESHOLD", "FLUSH_THRESHOLD"),

	/**
	 * The '<em><b>OPTION ENCODING</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_ENCODING_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_ENCODING(15, "OPTION_ENCODING", "ENCODING"),

	/**
	 * The '<em><b>OPTION XML VERSION</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_XML_VERSION_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_XML_VERSION(16, "OPTION_XML_VERSION", "XML_VERSION"),

	/**
	 * The '<em><b>OPTION PROCESS DANGLING HREF</b></em>' literal object.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_PROCESS_DANGLING_HREF_VALUE
	 * @generated
	 * @ordered
	 */
	OPTION_PROCESS_DANGLING_HREF(17, "OPTION_PROCESS_DANGLING_HREF", "PROCESS_DANGLING_HREF");

	/**
	 * The '<em><b>OPTION KEEP DEFAULT CONTENT</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_KEEP_DEFAULT_CONTENT
	 * @model literal="KEEP_DEFAULT_CONTENT"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_KEEP_DEFAULT_CONTENT_VALUE = 1;

	/**
	 * The '<em><b>OPTION SAVE TYPE INFORMATION</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SAVE_TYPE_INFORMATION
	 * @model literal="SAVE_TYPE_INFORMATION"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_SAVE_TYPE_INFORMATION_VALUE = 2;

	/**
	 * The '<em><b>OPTION USE ENCODED ATTRIBUTE STYLE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_ENCODED_ATTRIBUTE_STYLE
	 * @model literal="USE_ENCODED_ATTRIBUTE_STYLE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE = 3;

	/**
	 * The '<em><b>OPTION DECLARE XML</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_DECLARE_XML
	 * @model literal="DECLARE_XML"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_DECLARE_XML_VALUE = 4;

	/**
	 * The '<em><b>OPTION FORMATTED</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_FORMATTED
	 * @model literal="FORMATTED"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_FORMATTED_VALUE = 5;

	/**
	 * The '<em><b>OPTION SAVE DOCTYPE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SAVE_DOCTYPE
	 * @model literal="SAVE_DOCTYPE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_SAVE_DOCTYPE_VALUE = 6;

	/**
	 * The '<em><b>OPTION SCHEMA LOCATION</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SCHEMA_LOCATION
	 * @model literal="SCHEMA_LOCATION"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_SCHEMA_LOCATION_VALUE = 7;

	/**
	 * The '<em><b>OPTION SCHEMA LOCATION IMPLEMENTATION</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SCHEMA_LOCATION_IMPLEMENTATION
	 * @model literal="SCHEMA_LOCATION_IMPLEMENTATION"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_SCHEMA_LOCATION_IMPLEMENTATION_VALUE = 8;

	/**
	 * The '<em><b>OPTION SKIP ESCAPE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SKIP_ESCAPE
	 * @model literal="SKIP_ESCAPE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_SKIP_ESCAPE_VALUE = 9;

	/**
	 * The '<em><b>OPTION SKIP ESCAPE URI</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_SKIP_ESCAPE_URI
	 * @model literal="SKIP_ESCAPE_URI"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_SKIP_ESCAPE_URI_VALUE = 10;

	/**
	 * The '<em><b>OPTION CONFIGURATION CACHE</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_CONFIGURATION_CACHE
	 * @model literal="CONFIGURATION_CACHE"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_CONFIGURATION_CACHE_VALUE = 11;

	/**
	 * The '<em><b>OPTION USE FILE BUFFER</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_USE_FILE_BUFFER
	 * @model literal="USE_FILE_BUFFER"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_USE_FILE_BUFFER_VALUE = 12;

	/**
	 * The '<em><b>OPTION LINE WIDTH</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_LINE_WIDTH
	 * @model literal="LINE_WIDTH"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_LINE_WIDTH_VALUE = 13;

	/**
	 * The '<em><b>OPTION FLUSH THRESHOLD</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_FLUSH_THRESHOLD
	 * @model literal="FLUSH_THRESHOLD"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_FLUSH_THRESHOLD_VALUE = 14;

	/**
	 * The '<em><b>OPTION ENCODING</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_ENCODING
	 * @model literal="ENCODING"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_ENCODING_VALUE = 15;

	/**
	 * The '<em><b>OPTION XML VERSION</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_XML_VERSION
	 * @model literal="XML_VERSION"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_XML_VERSION_VALUE = 16;

	/**
	 * The '<em><b>OPTION PROCESS DANGLING HREF</b></em>' literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @see #OPTION_PROCESS_DANGLING_HREF
	 * @model literal="PROCESS_DANGLING_HREF"
	 * @generated
	 * @ordered
	 */
	public static final int OPTION_PROCESS_DANGLING_HREF_VALUE = 17;

	/**
	 * An array of all the '<em><b>Save Option Key Type</b></em>' enumerators.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	private static final SaveOptionKeyType[] VALUES_ARRAY =
		new SaveOptionKeyType[] {
			OPTION_KEEP_DEFAULT_CONTENT,
			OPTION_SAVE_TYPE_INFORMATION,
			OPTION_USE_ENCODED_ATTRIBUTE_STYLE,
			OPTION_DECLARE_XML,
			OPTION_FORMATTED,
			OPTION_SAVE_DOCTYPE,
			OPTION_SCHEMA_LOCATION,
			OPTION_SCHEMA_LOCATION_IMPLEMENTATION,
			OPTION_SKIP_ESCAPE,
			OPTION_SKIP_ESCAPE_URI,
			OPTION_CONFIGURATION_CACHE,
			OPTION_USE_FILE_BUFFER,
			OPTION_LINE_WIDTH,
			OPTION_FLUSH_THRESHOLD,
			OPTION_ENCODING,
			OPTION_XML_VERSION,
			OPTION_PROCESS_DANGLING_HREF,
		};

	/**
	 * A public read-only list of all the '<em><b>Save Option Key Type</b></em>' enumerators.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @generated
	 */
	public static final List<SaveOptionKeyType> VALUES = Collections.unmodifiableList(Arrays.asList(VALUES_ARRAY));

	/**
	 * Returns the '<em><b>Save Option Key Type</b></em>' literal with the specified literal value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param literal the literal.
	 * @return the matching enumerator or <code>null</code>.
	 * @generated
	 */
	public static SaveOptionKeyType get(String literal) {
		for (int i = 0; i < VALUES_ARRAY.length; ++i) {
			SaveOptionKeyType result = VALUES_ARRAY[i];
			if (result.toString().equals(literal)) {
				return result;
			}
		}
		return null;
	}

	/**
	 * Returns the '<em><b>Save Option Key Type</b></em>' literal with the specified name.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param name the name.
	 * @return the matching enumerator or <code>null</code>.
	 * @generated
	 */
	public static SaveOptionKeyType getByName(String name) {
		for (int i = 0; i < VALUES_ARRAY.length; ++i) {
			SaveOptionKeyType result = VALUES_ARRAY[i];
			if (result.getName().equals(name)) {
				return result;
			}
		}
		return null;
	}

	/**
	 * Returns the '<em><b>Save Option Key Type</b></em>' literal with the specified integer value.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the integer value.
	 * @return the matching enumerator or <code>null</code>.
	 * @generated
	 */
	public static SaveOptionKeyType get(int value) {
		switch (value) {
			case OPTION_KEEP_DEFAULT_CONTENT_VALUE: return OPTION_KEEP_DEFAULT_CONTENT;
			case OPTION_SAVE_TYPE_INFORMATION_VALUE: return OPTION_SAVE_TYPE_INFORMATION;
			case OPTION_USE_ENCODED_ATTRIBUTE_STYLE_VALUE: return OPTION_USE_ENCODED_ATTRIBUTE_STYLE;
			case OPTION_DECLARE_XML_VALUE: return OPTION_DECLARE_XML;
			case OPTION_FORMATTED_VALUE: return OPTION_FORMATTED;
			case OPTION_SAVE_DOCTYPE_VALUE: return OPTION_SAVE_DOCTYPE;
			case OPTION_SCHEMA_LOCATION_VALUE: return OPTION_SCHEMA_LOCATION;
			case OPTION_SCHEMA_LOCATION_IMPLEMENTATION_VALUE: return OPTION_SCHEMA_LOCATION_IMPLEMENTATION;
			case OPTION_SKIP_ESCAPE_VALUE: return OPTION_SKIP_ESCAPE;
			case OPTION_SKIP_ESCAPE_URI_VALUE: return OPTION_SKIP_ESCAPE_URI;
			case OPTION_CONFIGURATION_CACHE_VALUE: return OPTION_CONFIGURATION_CACHE;
			case OPTION_USE_FILE_BUFFER_VALUE: return OPTION_USE_FILE_BUFFER;
			case OPTION_LINE_WIDTH_VALUE: return OPTION_LINE_WIDTH;
			case OPTION_FLUSH_THRESHOLD_VALUE: return OPTION_FLUSH_THRESHOLD;
			case OPTION_ENCODING_VALUE: return OPTION_ENCODING;
			case OPTION_XML_VERSION_VALUE: return OPTION_XML_VERSION;
			case OPTION_PROCESS_DANGLING_HREF_VALUE: return OPTION_PROCESS_DANGLING_HREF;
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
	private SaveOptionKeyType(int value, String name, String literal) {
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
	
} //SaveOptionKeyType
