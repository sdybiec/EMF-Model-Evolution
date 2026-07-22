package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.core.resources.IProject;
import org.eclipse.jdt.core.IJavaProject;
import org.eclipse.jdt.core.JavaCore;

/**
 * Preflights whether a generated class the launched actions load off the project's runtime classpath (the
 * {@code <Model>Upgrade} facade, the {@code <Model>BatchUpgradeConfigurer}) is present, so the handler can
 * catch a "not generated yet" case up front with a fixable dialog instead of launching a JVM that fails
 * with a console-only message.
 *
 * <p>Conservative: {@link #missing} returns {@code false} — <i>do not block</i> — for a non-Java project or
 * any JDT lookup error, so the launch still runs and {@code LaunchFeedback} surfaces whatever it finds.
 */
public final class JdtTypeCheck {

	private JdtTypeCheck() {
	}

	/** Whether {@code fqn} is definitely absent from {@code project} (a Java project JDT cannot resolve it in). */
	public static boolean missing(IProject project, String fqn) {
		try {
			if (project == null || fqn == null || fqn.trim().isEmpty() || !project.isAccessible()
					|| !project.hasNature(JavaCore.NATURE_ID)) {
				return false;
			}
			return JavaCore.create(project).findType(fqn.trim()) == null;
		} catch (Exception e) {
			return false;
		}
	}
}
