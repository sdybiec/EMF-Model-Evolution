package com.humanfactor.emf.upgrade;

import org.eclipse.emf.ecore.resource.Resource;

/**
 * Thrown when the upgrade pipeline cannot load the source model &mdash; for
 * example the bytes are not a valid resource of the declared content type, or
 * the loaded resource carries {@link Resource#getErrors() errors}. Carries the
 * offending resource diagnostics and, where known, the version that was being
 * loaded so callers can report a precise failure.
 */
public class ResourceLoadException extends Exception {

	private static final long serialVersionUID = 1L;

	private final Resource.Diagnostic[] diagnostics;

	private final VersionIdentifier versionId;

	public ResourceLoadException(String message) {
		this(message, null, new Resource.Diagnostic[0], null);
	}

	public ResourceLoadException(String message, Throwable cause) {
		this(message, cause, new Resource.Diagnostic[0], null);
	}

	public ResourceLoadException(String message, VersionIdentifier versionId, Resource.Diagnostic[] diagnostics) {
		this(message, null, diagnostics, versionId);
	}

	public ResourceLoadException(Resource.Diagnostic[] diagnostics, VersionIdentifier versionId) {
		this("Failed to load resource" + (versionId != null ? " for version " + versionId : "") + " (" +
				(diagnostics == null ? 0 : diagnostics.length) + " errors)", null, diagnostics, versionId);
	}

	public ResourceLoadException(String message, Throwable cause, Resource.Diagnostic[] diagnostics,
			VersionIdentifier versionId) {
		super(message, cause);
		this.diagnostics = diagnostics == null ? new Resource.Diagnostic[0] : diagnostics;
		this.versionId = versionId;
	}

	/**
	 * @return the resource diagnostics that caused the load to fail (never null,
	 *         possibly empty).
	 */
	public Resource.Diagnostic[] getDiagnostics() {
		return diagnostics;
	}

	/**
	 * @return the version being loaded when the failure occurred, or {@code null}
	 *         if it could not be determined.
	 */
	public VersionIdentifier getVersionId() {
		return versionId;
	}
}
