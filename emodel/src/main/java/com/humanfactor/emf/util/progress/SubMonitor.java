package com.humanfactor.emf.util.progress;

import org.eclipse.emf.common.util.BasicMonitor;
import org.eclipse.emf.common.util.Diagnostic;
import org.eclipse.emf.common.util.Monitor;

/**
 * A lightweight {@link Monitor} that represents a slice of work in a parent
 * monitor. Each unit of work reported to this sub-monitor advances the parent
 * by a proportional amount, so a chain walk can report smooth overall progress
 * while each migration step still calls {@code beginTask}/{@code worked} against
 * its own local work budget.
 *
 * <p>
 * Modelled on {@code org.eclipse.core.runtime.SubMonitor} but depends only on
 * EMF common so it works unchanged in standalone Java SE.
 * </p>
 */
public class SubMonitor implements Monitor {

	private final Monitor parent;

	/** How much of the parent this sub-monitor consumes in total. */
	private final int parentTicks;

	/** Local work budget declared by the child's {@code beginTask}. */
	private int totalWork = UNKNOWN;

	/** Local work consumed so far (as a double to avoid rounding drift). */
	private double consumed;

	/** Parent ticks already reported. */
	private double reportedToParent;

	public SubMonitor(Monitor parent, int parentTicks) {
		this.parent = parent == null ? new BasicMonitor() : parent;
		this.parentTicks = parentTicks;
	}

	@Override
	public void beginTask(String name, int totalWork) {
		this.totalWork = totalWork;
		if (name != null && name.length() > 0) {
			parent.subTask(name);
		}
	}

	@Override
	public void setTaskName(String name) {
		parent.subTask(name);
	}

	@Override
	public void subTask(String name) {
		parent.subTask(name);
	}

	@Override
	public void worked(int work) {
		internalWorked(work);
	}

	@Override
	public void internalWorked(double work) {
		if (totalWork <= 0) {
			return;
		}
		consumed = Math.min(totalWork, consumed + work);
		double target = (consumed / totalWork) * parentTicks;
		double delta = target - reportedToParent;
		if (delta > 0) {
			parent.internalWorked(delta);
			reportedToParent = target;
		}
	}

	@Override
	public void done() {
		double delta = parentTicks - reportedToParent;
		if (delta > 0) {
			parent.internalWorked(delta);
			reportedToParent = parentTicks;
		}
	}

	@Override
	public boolean isCanceled() {
		return parent.isCanceled();
	}

	@Override
	public void setCanceled(boolean value) {
		parent.setCanceled(value);
	}

	@Override
	public void setBlocked(Diagnostic reason) {
		parent.setBlocked(reason);
	}

	@Override
	public void clearBlocked() {
		parent.clearBlocked();
	}
}
