package com.humanfactor.emf.emodel.ui;

import java.lang.reflect.InvocationTargetException;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.operation.IRunnableContext;
import org.eclipse.ui.actions.WorkspaceModifyOperation;

/**
 * Runs a Cambium engine action off the UI thread with a progress dialog, inside a
 * {@link WorkspaceModifyOperation} (so resource-change events are batched and the workspace rule is
 * held for the duration). Wizards pass their {@code IWizardContainer}; the Lineage view passes the
 * workbench progress service — both are {@link IRunnableContext}s.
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

	public static Throwable run(IRunnableContext context, String taskName, Work work) {
		WorkspaceModifyOperation op = new WorkspaceModifyOperation() {
			@Override
			protected void execute(IProgressMonitor monitor)
					throws CoreException, InvocationTargetException, InterruptedException {
				monitor.beginTask(taskName, IProgressMonitor.UNKNOWN);
				try {
					work.run(monitor);
				} catch (InterruptedException e) {
					throw e;
				} catch (CoreException e) {
					throw e;
				} catch (Exception e) {
					throw new InvocationTargetException(e);
				} finally {
					monitor.done();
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
