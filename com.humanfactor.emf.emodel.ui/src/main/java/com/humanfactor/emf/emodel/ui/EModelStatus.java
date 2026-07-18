package com.humanfactor.emf.emodel.ui;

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
}
