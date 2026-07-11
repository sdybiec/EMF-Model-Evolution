package com.humanfactor.emf.upgrade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceImpl;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.junit.jupiter.api.Test;

/**
 * {@link ResourceSetLeakWatch} warns on resource accumulation at threshold multiples, is idempotent,
 * and can be removed — verified deterministically via {@link ResourceSetLeakWatch#getWarningCount()},
 * without scraping logs.
 */
public class ResourceSetLeakWatchTest {

	private static ResourceSet addResources(ResourceSet resourceSet, int count) {
		for (int i = 0; i < count; i++) {
			resourceSet.getResources().add(new ResourceImpl(URI.createURI("mem:/r" + i)));
		}
		return resourceSet;
	}

	@Test
	public void warnsOncePerThresholdCrossing() {
		ResourceSet resourceSet = new ResourceSetImpl();
		ResourceSetLeakWatch watch = ResourceSetLeakWatch.install(resourceSet, 3);
		addResources(resourceSet, 7); // crosses 3 and 6
		assertEquals(2, watch.getWarningCount(), "warns at count 3 and 6, not per add");
	}

	@Test
	public void doesNotWarnBelowThreshold() {
		ResourceSet resourceSet = new ResourceSetImpl();
		ResourceSetLeakWatch watch = ResourceSetLeakWatch.install(resourceSet, 10);
		addResources(resourceSet, 9);
		assertEquals(0, watch.getWarningCount());
	}

	@Test
	public void installIsIdempotent() {
		ResourceSet resourceSet = new ResourceSetImpl();
		ResourceSetLeakWatch first = ResourceSetLeakWatch.install(resourceSet, 5);
		ResourceSetLeakWatch second = ResourceSetLeakWatch.install(resourceSet, 999);
		assertSame(first, second, "second install returns the existing watch (first threshold wins)");
	}

	@Test
	public void uninstallStopsWarning() {
		ResourceSet resourceSet = new ResourceSetImpl();
		ResourceSetLeakWatch watch = ResourceSetLeakWatch.install(resourceSet, 2);
		addResources(resourceSet, 2); // crosses 2 -> one warning
		assertEquals(1, watch.getWarningCount());
		ResourceSetLeakWatch.uninstall(resourceSet);
		addResources(resourceSet, 10); // no watch installed anymore
		assertEquals(1, watch.getWarningCount(), "no further warnings after uninstall");
	}

	@Test
	public void rejectsNonPositiveThreshold() {
		ResourceSet resourceSet = new ResourceSetImpl();
		assertThrows(IllegalArgumentException.class, () -> ResourceSetLeakWatch.install(resourceSet, 0));
	}

	@Test
	public void installedWatchIsDiscoverable() {
		ResourceSet resourceSet = new ResourceSetImpl();
		ResourceSetLeakWatch watch = ResourceSetLeakWatch.install(resourceSet, 4);
		assertNotNull(watch);
		assertTrue(resourceSet.eAdapters().contains(watch),
				"the watch is registered as a resource-set adapter");
	}
}
