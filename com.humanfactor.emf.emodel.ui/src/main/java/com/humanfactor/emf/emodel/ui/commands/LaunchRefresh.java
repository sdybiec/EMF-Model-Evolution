package com.humanfactor.emf.emodel.ui.commands;

import java.io.File;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.Path;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.core.RefreshUtil;

/**
 * Wires a launch's built-in <b>refresh scope</b> so the debug platform refreshes the workspace when the
 * launch terminates. Cambium's Write Evolution / Batch Upgrade launches run an external JVM that writes
 * straight to disk, so without this the produced files stay invisible until the developer runs Refresh (F5)
 * by hand. No-op when the output path is outside the workspace (nothing the workspace can refresh).
 */
final class LaunchRefresh {

	private LaunchRefresh() {
	}

	/**
	 * Refresh {@code resource} (its subtree too when {@code recursive}) on launch termination. A no-op when
	 * {@code resource} is {@code null} (output outside the workspace).
	 */
	static void onTerminate(ILaunchConfigurationWorkingCopy wc, IResource resource, boolean recursive) {
		if (resource == null) {
			return;
		}
		wc.setAttribute(RefreshUtil.ATTR_REFRESH_SCOPE, RefreshUtil.toMemento(new IResource[] { resource }));
		wc.setAttribute(RefreshUtil.ATTR_REFRESH_RECURSIVE, recursive);
	}

	/** The workspace container holding {@code file}'s parent folder, or {@code null} when it is outside the workspace. */
	static IContainer containerOfFileParent(File file) {
		File parent = file.getParentFile();
		if (parent == null) {
			return null;
		}
		IContainer[] containers = ResourcesPlugin.getWorkspace().getRoot().findContainersForLocationURI(parent.toURI());
		return containers.length > 0 ? containers[0] : null;
	}

	/**
	 * The workspace container for {@code dir}. For a path inside {@code project} the handle is built from the
	 * project so a not-yet-created output folder still resolves; otherwise the workspace location map is
	 * consulted. {@code null} when {@code dir} is outside the workspace.
	 */
	static IContainer containerForDirectory(IProject project, File dir) {
		IPath projectLocation = project.getLocation();
		IPath dirLocation = Path.fromOSString(dir.getAbsolutePath());
		if (projectLocation != null && projectLocation.isPrefixOf(dirLocation)) {
			IPath relative = dirLocation.makeRelativeTo(projectLocation);
			return relative.segmentCount() == 0 ? project : project.getFolder(relative);
		}
		IContainer[] containers = ResourcesPlugin.getWorkspace().getRoot().findContainersForLocationURI(dir.toURI());
		return containers.length > 0 ? containers[0] : null;
	}
}
