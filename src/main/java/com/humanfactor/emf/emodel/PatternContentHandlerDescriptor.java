/**
 */
package com.humanfactor.emf.emodel;

import java.util.regex.Pattern;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Pattern Content Handler Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link com.humanfactor.emf.emodel.PatternContentHandlerDescriptor#getNsURIPattern <em>Ns URI Pattern</em>}</li>
 * </ul>
 *
 * @see com.humanfactor.emf.emodel.EModelPackage#getPatternContentHandlerDescriptor()
 * @model
 * @generated
 */
public interface PatternContentHandlerDescriptor extends ContentHandlerDescriptor {
	/**
	 * Returns the value of the '<em><b>Ns URI Pattern</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @return the value of the '<em>Ns URI Pattern</em>' attribute.
	 * @see #setNsURIPattern(Pattern)
	 * @see com.humanfactor.emf.emodel.EModelPackage#getPatternContentHandlerDescriptor_NsURIPattern()
	 * @model dataType="com.humanfactor.emf.emodel.Pattern"
	 * @generated
	 */
	Pattern getNsURIPattern();

	/**
	 * Sets the value of the '{@link com.humanfactor.emf.emodel.PatternContentHandlerDescriptor#getNsURIPattern <em>Ns URI Pattern</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Ns URI Pattern</em>' attribute.
	 * @see #getNsURIPattern()
	 * @generated
	 */
	void setNsURIPattern(Pattern value);

} // PatternContentHandlerDescriptor
