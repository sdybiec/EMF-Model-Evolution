package com.humanfactor.emf.tools.identity;
import com.humanfactor.emf.tools.ScaffoldException;

/**
 * Shared validators for scaffold inputs — a Java identifier and a dotted Java package name. Previously
 * copy-pasted verbatim into {@code MigratorScaffold}, {@code FreezeAndBumpEngine}, and {@code VersionScaffold};
 * one home so the rules (and their messages) can't drift.
 */
public final class Identifiers {

	private static final String IDENTIFIER = "[A-Za-z_][A-Za-z0-9_]*";
	private static final String PACKAGE = IDENTIFIER + "(\\." + IDENTIFIER + ")*";

	private Identifiers() {
	}

	/** Requires {@code value} to be a non-blank single Java identifier, else throws with {@code field} named. */
	public static void requireIdentifier(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches(IDENTIFIER)) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid identifier");
		}
	}

	/** Requires {@code value} to be a non-blank dotted Java package name, else throws with {@code field} named. */
	public static void requirePackage(String field, String value) throws ScaffoldException {
		if (value == null || value.trim().isEmpty()) {
			throw new ScaffoldException(field + " is required");
		}
		if (!value.matches(PACKAGE)) {
			throw new ScaffoldException(field + " '" + value + "' is not a valid Java package name");
		}
	}
}
