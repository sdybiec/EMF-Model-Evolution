package com.humanfactor.emf.emodel.ui;

import java.nio.file.Path;

import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.commands.operations.AbstractOperation;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;

import com.humanfactor.emf.tools.WorkspaceDelta;

/**
 * Makes a Cambium command reversible through Eclipse's operation history, so Edit &gt; Undo (Ctrl+Z)
 * takes back exactly the files the command changed — a penalty-free way to try a feature and see its
 * effect. The command has already run when this operation is added to the history (via
 * {@code IOperationHistory.add}); {@link #execute} is therefore a no-op, while {@link #undo}/{@link #redo}
 * restore the captured before/after content of just the changed files.
 */
public final class EModelUndoableOperation extends AbstractOperation {

	private final IProject project;
	private final Path root;
	private WorkspaceDelta delta;

	public EModelUndoableOperation(String label, IProject project, Path root, WorkspaceDelta delta) {
		super(label);
		this.project = project;
		this.root = root;
		this.delta = delta;
	}

	@Override
	public IStatus execute(IProgressMonitor monitor, IAdaptable info) throws ExecutionException {
		// The command already ran before this operation was added to the history — nothing to do here.
		return Status.OK_STATUS;
	}

	@Override
	public IStatus undo(IProgressMonitor monitor, IAdaptable info) throws ExecutionException {
		return apply(false);
	}

	@Override
	public IStatus redo(IProgressMonitor monitor, IAdaptable info) throws ExecutionException {
		return apply(true);
	}

	private IStatus apply(boolean redo) throws ExecutionException {
		if (delta == null) {
			return Status.OK_STATUS;
		}
		try {
			if (redo) {
				delta.restoreAfter(root);
			} else {
				delta.restoreBefore(root);
			}
			if (project != null && project.exists()) {
				project.refreshLocal(IResource.DEPTH_INFINITE, null);
			}
			return Status.OK_STATUS;
		} catch (Exception e) {
			throw new ExecutionException((redo ? "Redo" : "Undo") + " of " + getLabel() + " failed", e);
		}
	}

	@Override
	public void dispose() {
		delta = null;
	}
}
