package com.humanfactor.emf.upgrade;

/**
 * Thrown when a model is at a version newer than any the upgrader knows ({@link ContentTypeStatus#NEWER}): written
 * by a newer release of the application, so it can neither be upgraded nor read as the current version. A
 * {@link ModelEvolutionException}, so code that catches that still catches this.
 *
 * @since 1.1.0
 */
public class NewerVersionException extends ModelEvolutionException {

	private static final long serialVersionUID = 1L;

	private final String contentType;
	private final String newestKnownContentType;

	public NewerVersionException(String contentType, String newestKnownContentType) {
		super("The model is at " + contentType + ", newer than the newest version this application knows, "
				+ newestKnownContentType + ": it was written by a newer release");
		this.contentType = contentType;
		this.newestKnownContentType = newestKnownContentType;
	}

	/** The model's content type. */
	public String getContentType() {
		return contentType;
	}

	/** The content type of the newest version the upgrader knows. */
	public String getNewestKnownContentType() {
		return newestKnownContentType;
	}
}
