package com.humanfactor.emf.emodel.ui;

import java.nio.file.Path;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.emf.common.util.URI;

/**
 * Converts an on-disk {@link Path} to the EMF {@link URI} the codegen ({@code ModelCodeGenerator}) needs: a
 * {@code platform:/resource} URI when the path is a file inside the workspace (so JMerge and generated-code
 * output resolve against the workspace project), else a plain {@code file:} URI. One home for that rule, shared
 * by every action that feeds a genmodel to codegen (Generate Model Code, Freeze and Bump).
 */
public final class WorkspaceUri {

	private WorkspaceUri() {
	}

	public static URI of(Path path) {
		IFile file = ResourcesPlugin.getWorkspace().getRoot()
				.getFileForLocation(new org.eclipse.core.runtime.Path(path.toString()));
		if (file != null && file.exists()) {
			return URI.createPlatformResourceURI(file.getFullPath().toString(), true);
		}
		return URI.createFileURI(path.toString());
	}
}
