package com.humanfactor.emf.upgrade;

/**
 * How a model's content type relates to the versions an upgrader knows ({@link IModelUpgrader#classify}).
 *
 * @since 1.1.0
 */
public enum ContentTypeStatus {
	/** The most recent version the upgrader knows: no upgrade needed. */
	CURRENT,
	/** An older version the upgrader knows: it can upgrade it. */
	OLDER,
	/**
	 * A version newer than any the upgrader knows, of the same model: written by a newer release of the
	 * application. It cannot be upgraded, or read as the current version.
	 */
	NEWER,
	/** Not a version of a model the upgrader knows, or no content type at all. */
	UNKNOWN
}
