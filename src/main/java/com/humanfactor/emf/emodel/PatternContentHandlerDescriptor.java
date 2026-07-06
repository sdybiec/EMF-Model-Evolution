package com.humanfactor.emf.emodel;

import java.util.regex.Pattern;

/**
 * A content handler descriptor that matches namespace URIs against a regular
 * expression, capturing the version-stamped family of URIs at once.
 */
public interface PatternContentHandlerDescriptor extends ContentHandlerDescriptor {

	Pattern getNsURIPattern();

	void setNsURIPattern(Pattern value);
}
