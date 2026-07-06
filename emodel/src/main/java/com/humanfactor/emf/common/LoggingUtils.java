package com.humanfactor.emf.common;

import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Plugin;
import org.eclipse.core.runtime.Status;

/**
 * Small logging helper shared by the framework and the project-map utilities.
 * When an Eclipse {@link Plugin} is available it logs through the platform log;
 * standalone (a {@code null} plugin, outside OSGi) it falls back to the console.
 */
public final class LoggingUtils {

	private LoggingUtils() {
	}

	public static void logInfo(Plugin plugin, String message) {
		log(plugin, IStatus.INFO, message, null);
	}

	public static void logWarning(Plugin plugin, String message) {
		log(plugin, IStatus.WARNING, message, null);
	}

	public static void logError(Plugin plugin, String message) {
		log(plugin, IStatus.ERROR, message, null);
	}

	public static void logError(Plugin plugin, Throwable throwable) {
		log(plugin, IStatus.ERROR, throwable == null ? "" : String.valueOf(throwable.getMessage()), throwable);
	}

	public static void logError(Plugin plugin, String message, Throwable throwable) {
		log(plugin, IStatus.ERROR, message, throwable);
	}

	private static void log(Plugin plugin, int severity, String message, Throwable throwable) {
		if (plugin != null) {
			ILog log = plugin.getLog();
			String symbolicName = plugin.getBundle() != null ? plugin.getBundle().getSymbolicName()
					: "com.humanfactor.emf";
			log.log(new Status(severity, symbolicName, message, throwable));
		} else {
			java.io.PrintStream out = severity == IStatus.ERROR ? System.err : System.out;
			out.println("[" + severityLabel(severity) + "] " + message);
			if (throwable != null) {
				throwable.printStackTrace(out);
			}
		}
	}

	private static String severityLabel(int severity) {
		switch (severity) {
		case IStatus.ERROR:
			return "ERROR";
		case IStatus.WARNING:
			return "WARNING";
		default:
			return "INFO";
		}
	}
}
