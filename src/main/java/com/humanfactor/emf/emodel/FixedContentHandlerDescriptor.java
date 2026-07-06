package com.humanfactor.emf.emodel;

/**
 * A content handler descriptor that matches a single, literal namespace URI.
 */
public interface FixedContentHandlerDescriptor extends ContentHandlerDescriptor {

	String getNsURI();

	void setNsURI(String value);
}
