package com.humanfactor.emf.emodel.util;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * Small helpers for rendering a {@link Throwable} as text for logging.
 */
public class ExceptionUtil {

	private ExceptionUtil() {
	}

	/**
	 * @return the full stack trace of {@code throwable} as a string.
	 */
	public static String getStackTrace(Throwable throwable) {
		if (throwable == null) {
			return "";
		}
		StringWriter stringWriter = new StringWriter();
		PrintWriter printWriter = new PrintWriter(stringWriter);
		throwable.printStackTrace(printWriter);
		printWriter.flush();
		return stringWriter.toString();
	}

	/**
	 * @return a one-line summary ({@code ClassName: message}) of {@code throwable},
	 *         walking to the root cause.
	 */
	public static String getExceptionSummary(Throwable throwable) {
		if (throwable == null) {
			return "";
		}
		Throwable root = throwable;
		while (root.getCause() != null && root.getCause() != root) {
			root = root.getCause();
		}
		String message = root.getMessage();
		return root.getClass().getName() + (message == null ? "" : ": " + message);
	}
}
