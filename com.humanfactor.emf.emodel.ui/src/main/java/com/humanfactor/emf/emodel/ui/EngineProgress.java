package com.humanfactor.emf.emodel.ui;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.core.commands.operations.IUndoContext;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspaceRunnable;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.operation.IRunnableContext;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.undo.WorkspaceUndoUtil;

import com.humanfactor.emf.tools.WorkspaceDelta;
import com.humanfactor.emf.tools.WorkspaceSnapshot;

/**
 * Runs a Cambium engine action off the UI thread with a progress dialog, batching resource changes
 * inside an {@link IWorkspaceRunnable} (so the workspace rule is held for the duration and change
 * notifications fire once at the end). Wizards pass their {@code IWizardContainer}; the Lineage view
 * passes the workbench progress service — both are {@link IRunnableContext}s.
 *
 * <p>Deliberately batches via {@link ResourcesPlugin#getWorkspace()}{@code .run(...)} rather than
 * {@code org.eclipse.ui.actions.WorkspaceModifyOperation}: that class sits in a package split between
 * {@code org.eclipse.ui.workbench} and {@code org.eclipse.ui.ide}, so an {@code Import-Package} wire
 * resolves to the wrong half and the class fails to load at runtime (NoClassDefFoundError on Finish).
 * {@code org.eclipse.core.resources} carries no such hazard.
 *
 * <p>Returns {@code null} on success, the {@link InterruptedException} when the user cancels, or the
 * failure cause otherwise, so a caller surfaces one clear message instead of freezing the workbench
 * while the (potentially slow — e.g. the EMF Compare matcher) generation runs.
 */
public final class EngineProgress {

	/** The unit of work; may consult {@code monitor.isCanceled()} between steps and bail by throwing. */
	@FunctionalInterface
	public interface Work {
		void run(IProgressMonitor monitor) throws Exception;
	}

	private EngineProgress() {
	}

	/**
	 * Like {@link #run}, but makes the change reversible: it snapshots the project before and after the
	 * work, and on success registers an {@link EModelUndoableOperation} in the workbench operation
	 * history so Edit &gt; Undo (Ctrl+Z) takes back exactly the files the command changed. Falls back to a
	 * plain run when the project is null or the tree is too large to snapshot; undo registration is
	 * best-effort and never turns a successful command into a failure.
	 */
	public static Throwable runUndoable(IRunnableContext context, IProject project, String taskName,
			String undoLabel, Work work) {
		final Path root = project == null ? null : new File(project.getLocation().toOSString()).toPath();
		final AtomicReference<Map<String, byte[]>> before = new AtomicReference<Map<String, byte[]>>();
		final AtomicReference<Map<String, byte[]>> after = new AtomicReference<Map<String, byte[]>>();
		Throwable t = run(context, taskName, monitor -> {
			if (root != null) {
				before.set(WorkspaceSnapshot.capture(root));
			}
			work.run(monitor);
			if (root != null && before.get() != null) {
				after.set(WorkspaceSnapshot.capture(root));
			}
		});
		if (t == null && root != null && before.get() != null && after.get() != null) {
			registerUndo(project, root, undoLabel, WorkspaceSnapshot.diff(before.get(), after.get()));
		}
		return t;
	}

	private static void registerUndo(IProject project, Path root, String label, WorkspaceDelta delta) {
		if (delta.isEmpty()) {
			return;
		}
		try {
			IWorkbench workbench = PlatformUI.getWorkbench();
			EModelUndoableOperation op = new EModelUndoableOperation(label, project, root, delta);
			op.addContext(WorkspaceUndoUtil.getWorkspaceUndoContext());
			IUndoContext workbenchContext = workbench.getOperationSupport().getUndoContext();
			if (workbenchContext != null) {
				op.addContext(workbenchContext);
			}
			workbench.getOperationSupport().getOperationHistory().add(op);
		} catch (Exception ignored) {
			// undo registration is best-effort; the command already succeeded
		}
	}

	public static Throwable run(IRunnableContext context, String taskName, Work work) {
		IRunnableWithProgress op = new IRunnableWithProgress() {
			@Override
			public void run(IProgressMonitor monitor) throws InvocationTargetException, InterruptedException {
				// Capture the work's outcome (a cancel or a failure) here rather than throwing it out of
				// the workspace runnable, so the batched change events still fire before we surface it.
				Throwable[] failure = { null };
				IWorkspaceRunnable body = m -> {
					monitor.beginTask(taskName, IProgressMonitor.UNKNOWN);
					try {
						work.run(monitor);
					} catch (Throwable t) {
						failure[0] = t;
					} finally {
						monitor.done();
					}
				};
				try {
					ResourcesPlugin.getWorkspace().run(body, monitor);
				} catch (CoreException e) {
					failure[0] = e;
				}
				if (failure[0] instanceof InterruptedException) {
					throw (InterruptedException) failure[0];
				}
				if (failure[0] != null) {
					throw new InvocationTargetException(failure[0]);
				}
			}
		};
		try {
			context.run(true, true, op);
			return null;
		} catch (InterruptedException e) {
			return e;
		} catch (InvocationTargetException e) {
			return e.getCause() != null ? e.getCause() : e;
		}
	}
}
