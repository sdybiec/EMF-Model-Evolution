package com.humanfactor.emf.emodel.ui;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.ui.statushandlers.StatusManager;

/**
 * Routes plug-in failures through the workbench {@link StatusManager} so every error leaves a durable
 * trace in the <b>Error Log</b> (with the stack trace) — not just a transient dialog string. {@link
 * #error} both shows the user a dialog and logs; {@link #log} logs only, for cases where the message is
 * already surfaced inline (e.g. a wizard page's error line) but the cause should still be recorded.
 */
public final class EModelStatus {

	/** The bundle symbolic name, used as the {@link IStatus} plug-in id. */
	public static final String PLUGIN_ID = "com.humanfactor.emf.emodel.ui";

	private EModelStatus() {
	}

	/** Show a dialog for {@code message} and log it (with {@code cause}'s stack trace) to the Error Log. */
	public static void error(String message, Throwable cause) {
		StatusManager.getManager().handle(new Status(IStatus.ERROR, PLUGIN_ID, message, cause),
				StatusManager.SHOW | StatusManager.LOG);
	}

	/** Log {@code message} (with {@code cause}'s stack trace) to the Error Log without showing a dialog. */
	public static void log(String message, Throwable cause) {
		StatusManager.getManager().handle(new Status(IStatus.ERROR, PLUGIN_ID, message, cause), StatusManager.LOG);
	}

	/**
	 * A readable one-line description of a failure for an inline error message. A {@link CoreException}
	 * often carries a generic summary (e.g. "Problems encountered while setting project description")
	 * whose real cause lives in its {@link IStatus} children; this flattens those in so the surfaced
	 * error line — and not just the (often empty) Eclipse error log — carries the actual detail.
	 */
	public static String describe(Throwable t) {
		String base = t.getMessage() != null ? t.getMessage() : t.toString();
		if (t instanceof CoreException) {
			StringBuilder sb = new StringBuilder(base);
			appendStatus(sb, ((CoreException) t).getStatus());
			return sb.toString();
		}
		return base;
	}

	private static void appendStatus(StringBuilder sb, IStatus status) {
		for (IStatus child : status.getChildren()) {
			String message = child.getMessage();
			if (message != null && !message.isEmpty() && sb.indexOf(message) < 0) {
				sb.append(" — ").append(message);
			}
			appendStatus(sb, child);
		}
	}
}
