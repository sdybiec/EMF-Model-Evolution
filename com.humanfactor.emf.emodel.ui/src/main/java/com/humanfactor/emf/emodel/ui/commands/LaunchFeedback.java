package com.humanfactor.emf.emodel.ui.commands;

import org.eclipse.debug.core.DebugEvent;
import org.eclipse.debug.core.DebugException;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.IDebugEventSetListener;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.model.IProcess;
import org.eclipse.debug.core.model.IStreamMonitor;
import org.eclipse.debug.core.model.IStreamsProxy;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;

/**
 * Surfaces the outcome of a launched Cambium CLI (Write Evolution, Batch Upgrade) so a failure is not
 * missed on a hidden Console. It captures the process output and, when the process exits non-zero, shows
 * an error dialog with the captured message. The launched CLIs write their errors to standard error, so
 * Eclipse also auto-activates the Console view (its default behaviour on stderr output) — this dialog is
 * the belt-and-suspenders that reaches the developer even if that preference is off.
 *
 * <p>debug.core only (no debug.ui / console dependency): a {@link IDebugEventSetListener} watches the
 * launch's process for termination and stream listeners accumulate its output.
 */
final class LaunchFeedback {

	private LaunchFeedback() {
	}

	/** Installs the outcome watcher on {@code launch}; {@code title} names the action in the dialog. */
	static void install(final ILaunch launch, final String title) {
		if (launch == null) {
			return;
		}
		final StringBuilder captured = new StringBuilder();
		for (IProcess process : launch.getProcesses()) {
			hook(process, captured);
		}
		DebugPlugin.getDefault().addDebugEventListener(new IDebugEventSetListener() {
			@Override
			public void handleDebugEvents(DebugEvent[] events) {
				for (DebugEvent event : events) {
					if (!(event.getSource() instanceof IProcess)) {
						continue;
					}
					IProcess process = (IProcess) event.getSource();
					if (process.getLaunch() != launch) {
						continue;
					}
					if (event.getKind() == DebugEvent.CREATE) {
						hook(process, captured); // a late-registered process — capture from its start
					} else if (event.getKind() == DebugEvent.TERMINATE) {
						DebugPlugin.getDefault().removeDebugEventListener(this);
						report(process, title, captured);
					}
				}
			}
		});
	}

	private static void hook(IProcess process, StringBuilder captured) {
		IStreamsProxy proxy = process.getStreamsProxy();
		if (proxy == null) {
			return;
		}
		hookMonitor(proxy.getOutputStreamMonitor(), captured);
		hookMonitor(proxy.getErrorStreamMonitor(), captured);
	}

	private static void hookMonitor(IStreamMonitor monitor, final StringBuilder captured) {
		if (monitor == null) {
			return;
		}
		synchronized (captured) {
			captured.append(monitor.getContents()); // whatever was buffered before we attached
		}
		monitor.addListener((text, m) -> {
			synchronized (captured) {
				captured.append(text);
			}
		});
	}

	private static void report(IProcess process, final String title, StringBuilder captured) {
		final int code;
		try {
			code = process.getExitValue();
		} catch (DebugException notReady) {
			return; // can't tell — do not raise a false alarm
		}
		final String output;
		synchronized (captured) {
			output = captured.toString().trim();
		}
		final Display display = display();
		if (display == null || display.isDisposed()) {
			return;
		}
		display.asyncExec(() -> {
			if (display.isDisposed()) {
				return;
			}
			if (code == 0) {
				// Success: a non-modal, non-focus-stealing confirmation on the status line (the console already
				// carries any detail); a modal dialog would be overkill for the common, happy path.
				statusLine(title + " completed.");
			} else {
				String detail = output.isEmpty() ? "(no output — see the Console for details)" : tail(output, 2000);
				MessageDialog.openError(activeShell(display), title,
						title + " failed (exit code " + code + "):\n\n" + detail);
			}
		});
	}

	/** Best-effort status-line message on the active view/editor; a no-op if there is no suitable part. */
	private static void statusLine(String message) {
		try {
			if (!PlatformUI.isWorkbenchRunning()) {
				return;
			}
			IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
			org.eclipse.ui.IWorkbenchPage page = window == null ? null : window.getActivePage();
			org.eclipse.ui.IWorkbenchPart part = page == null ? null : page.getActivePart();
			org.eclipse.ui.IWorkbenchPartSite site = part == null ? null : part.getSite();
			org.eclipse.ui.IActionBars bars = null;
			if (site instanceof org.eclipse.ui.IViewSite) {
				bars = ((org.eclipse.ui.IViewSite) site).getActionBars();
			} else if (site instanceof org.eclipse.ui.IEditorSite) {
				bars = ((org.eclipse.ui.IEditorSite) site).getActionBars();
			}
			if (bars != null && bars.getStatusLineManager() != null) {
				bars.getStatusLineManager().setMessage(message);
			}
		} catch (Exception ignored) {
			// status-line feedback is a nicety; never let it matter
		}
	}

	/** The last {@code max} characters of {@code text}, prefixed with an ellipsis when truncated. */
	private static String tail(String text, int max) {
		return text.length() <= max ? text : "…" + text.substring(text.length() - max);
	}

	private static Display display() {
		IWorkbench workbench = PlatformUI.isWorkbenchRunning() ? PlatformUI.getWorkbench() : null;
		return workbench != null ? workbench.getDisplay() : Display.getDefault();
	}

	private static Shell activeShell(Display display) {
		Shell shell = display.getActiveShell();
		if (shell == null && PlatformUI.isWorkbenchRunning()) {
			IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
			if (window != null) {
				shell = window.getShell();
			}
		}
		return shell;
	}
}
