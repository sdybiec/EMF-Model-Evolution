package com.humanfactor.emf.upgrade;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.emf.common.notify.Adapter;
import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.common.notify.impl.AdapterImpl;
import org.eclipse.emf.ecore.resource.ResourceSet;

/**
 * An <b>opt-in runtime guard</b> against the most common migration memory leak: a long-lived
 * {@link ResourceSet} whose {@link ResourceSet#getResources() resources} grow without bound because
 * loaded/upgraded resources are never unloaded and removed (see
 * {@code docs/EModel-Migration-Memory.md}). It is an EMF {@link Adapter}: once installed it watches
 * additions to the resource set and logs a WARN each time the resource count crosses a multiple of
 * the threshold, telling the developer how to fix it — {@code unload()} + {@code remove()} after each
 * load, or a fresh resource set per instance.
 * <p>
 * It is deliberately opt-in and threshold-based (not on by default): a legitimately large resource
 * set is not a leak, so only the <em>owner</em> knows a sensible ceiling. It adds no cost until the
 * threshold is reached beyond the notification the resource set already emits.
 * <p>
 * Typical use, guarding a resource set that upgrades many instances:
 *
 * <pre>
 * ResourceSetLeakWatch.install(resourceSet, 500); // warn once the set exceeds 500 resources
 * </pre>
 */
public final class ResourceSetLeakWatch extends AdapterImpl {

	private static final Logger logger = LoggerFactory.getLogger(ResourceSetLeakWatch.class);

	private final int threshold;
	private int nextWarnAt;
	private int warningCount;

	private ResourceSetLeakWatch(int threshold) {
		this.threshold = threshold;
		this.nextWarnAt = threshold;
	}

	/**
	 * Installs a leak watch on {@code resourceSet} that warns whenever the resource count crosses a
	 * multiple of {@code warnThreshold}. Idempotent: if one is already installed it is returned
	 * unchanged (the threshold of the first install wins).
	 *
	 * @throws IllegalArgumentException if {@code warnThreshold} is not positive.
	 */
	public static ResourceSetLeakWatch install(ResourceSet resourceSet, int warnThreshold) {
		if (warnThreshold <= 0) {
			throw new IllegalArgumentException("warnThreshold must be positive: " + warnThreshold);
		}
		for (Adapter adapter : resourceSet.eAdapters()) {
			if (adapter instanceof ResourceSetLeakWatch) {
				return (ResourceSetLeakWatch) adapter;
			}
		}
		ResourceSetLeakWatch watch = new ResourceSetLeakWatch(warnThreshold);
		resourceSet.eAdapters().add(watch);
		return watch;
	}

	/** Removes any leak watch from {@code resourceSet}. */
	public static void uninstall(ResourceSet resourceSet) {
		resourceSet.eAdapters().removeIf(adapter -> adapter instanceof ResourceSetLeakWatch);
	}

	/** How many times this watch has warned (each threshold crossing warns once). */
	public int getWarningCount() {
		return warningCount;
	}

	@Override
	public void notifyChanged(Notification notification) {
		int eventType = notification.getEventType();
		if (eventType != Notification.ADD && eventType != Notification.ADD_MANY) {
			return;
		}
		// A ResourceSet only fires ADD notifications for its resources list, so any add on our target
		// is a resource being added — no need to depend on the feature-ID constant.
		if (notification.getNotifier() != getTarget() || !(getTarget() instanceof ResourceSet)) {
			return;
		}
		int count = ((ResourceSet) getTarget()).getResources().size();
		if (count >= nextWarnAt) {
			warn(count);
			// Re-arm at the next multiple of the threshold so growth keeps warning, but not per-add.
			nextWarnAt = ((count / threshold) + 1) * threshold;
		}
	}

	private void warn(int count) {
		warningCount++;
		logger.warn("ResourceSet now holds " + count + " resources (>= " + nextWarnAt + "). If you are loading or "
				+ "upgrading many instances on one ResourceSet, call unload() and getResources().remove(resource) "
				+ "after each, or use a fresh ResourceSet per instance, to avoid an unbounded heap. See "
				+ "docs/EModel-Migration-Memory.md.");
	}

	@Override
	public boolean isAdapterForType(Object type) {
		return type == ResourceSetLeakWatch.class;
	}
}
