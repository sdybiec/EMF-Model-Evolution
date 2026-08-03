package com.humanfactor.emf.upgrade;

import java.io.IOException;

import org.eclipse.emf.common.util.Diagnostic;

/**
 * A structured record of one file's batch-upgrade failure — machine-readable, unlike a bare message. It
 * classifies <em>where</em> the upgrade failed ({@link Category}), the exception type and root-cause message,
 * and — for a validation failure — the {@link Diagnostic}, whose leaves say which feature of which object was
 * wrong. Produced by {@link BatchUpgrader} and carried in the {@link BatchUpgradeReport}; when a dead-letter
 * directory is configured, {@link #toDetail()} is written beside the copied-aside input.
 */
public final class BatchFailure {

	/** The stage a file failed at. */
	public enum Category {
		/** The source could not be read/parsed, or its version could not be detected. */
		LOAD,
		/** A migrator failed while transforming the model. */
		MIGRATION,
		/** The migrated model failed post-migration validation (see {@link #getDiagnostic()}). */
		VALIDATION,
		/** An I/O error writing the output. */
		IO,
		/** None of the above. */
		UNKNOWN
	}

	private final String file;
	private final Category category;
	private final String exceptionType;
	private final String message;
	private final transient Diagnostic diagnostic; // non-null only for VALIDATION

	BatchFailure(String file, Category category, String exceptionType, String message, Diagnostic diagnostic) {
		this.file = file;
		this.category = category;
		this.exceptionType = exceptionType;
		this.message = message;
		this.diagnostic = diagnostic;
	}

	public String getFile() {
		return file;
	}

	public Category getCategory() {
		return category;
	}

	public String getExceptionType() {
		return exceptionType;
	}

	public String getMessage() {
		return message;
	}

	/** The post-migration validation diagnostic, or {@code null} unless {@link #getCategory()} is VALIDATION. */
	public Diagnostic getDiagnostic() {
		return diagnostic;
	}

	/** A one-line summary: {@code CATEGORY: message}. */
	public String summary() {
		return category + ": " + message;
	}

	/** A multi-line detail suitable for a dead-letter sidecar, including per-object validation issues. */
	public String toDetail() {
		StringBuilder sb = new StringBuilder();
		sb.append("file:      ").append(file).append('\n');
		sb.append("category:  ").append(category).append('\n');
		sb.append("exception: ").append(exceptionType).append('\n');
		sb.append("message:   ").append(message).append('\n');
		if (diagnostic != null && diagnostic.getSeverity() >= Diagnostic.WARNING) {
			sb.append("issues:\n");
			appendDiagnostic(sb, diagnostic, "  ");
		}
		return sb.toString();
	}

	private static void appendDiagnostic(StringBuilder sb, Diagnostic d, String indent) {
		for (Diagnostic child : d.getChildren()) {
			if (child.getChildren().isEmpty()) {
				if (child.getSeverity() >= Diagnostic.WARNING) {
					sb.append(indent).append(severity(child.getSeverity())).append(' ').append(child.getMessage());
					if (!child.getData().isEmpty() && child.getData().get(0) != null) {
						sb.append(" [on ").append(describe(child.getData().get(0))).append(']');
					}
					sb.append('\n');
				}
			} else {
				appendDiagnostic(sb, child, indent);
			}
		}
	}

	private static String describe(Object data) {
		if (data instanceof org.eclipse.emf.ecore.EObject) {
			return ((org.eclipse.emf.ecore.EObject) data).eClass().getName();
		}
		return String.valueOf(data);
	}

	private static String severity(int s) {
		return s >= Diagnostic.ERROR ? "[ERROR]" : s == Diagnostic.WARNING ? "[WARN]" : "[INFO]";
	}

	/**
	 * Classifies a caught throwable into a {@link BatchFailure}, walking the cause chain: a validation failure
	 * (with its diagnostic) wins, then load/parse, then migration, then I/O, else unknown. The message is the
	 * deepest cause's.
	 */
	static BatchFailure classify(String file, Throwable t) {
		Category category = Category.UNKNOWN;
		Diagnostic diagnostic = null;
		for (Throwable cause = t; cause != null && cause != cause.getCause(); cause = cause.getCause()) {
			if (cause instanceof ModelValidationException) {
				category = Category.VALIDATION;
				diagnostic = ((ModelValidationException) cause).getDiagnostic();
				break;
			}
			if (cause instanceof ResourceLoadException) {
				category = Category.LOAD;
				break;
			}
			if (cause instanceof ModelEvolutionException) {
				category = Category.MIGRATION;
				break;
			}
			if (cause instanceof IOException) {
				// An IOException at the parse stage reads as LOAD; the message usually says so.
				category = Category.LOAD;
				break;
			}
		}
		Throwable root = t;
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		String message = root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
		return new BatchFailure(file, category, root.getClass().getSimpleName(), message, diagnostic);
	}
}
