package com.humanfactor.emf.emodel.partitioning;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

import com.humanfactor.emf.emodel.upgrade.copier.NeighbourReader;

/**
 * Reads neighbouring partitions through a plain {@link ResourceSet} holding at most {@code budget} of them, least
 * recently used first out. An evicted partition is unloaded <em>and removed</em> from the resource set, so nothing
 * of it stays reachable. It needs nothing of Tessera but its file layout, and in the measurements so far it needs
 * no more memory, and less time, than {@link TesseraNeighbourReader}; choose it with
 * {@link PartitionedMigrationDriver.Options#lruReader}.
 *
 * @since 1.1.0
 */
public final class LruNeighbourReader implements NeighbourReader {

	private final ResourceSet resourceSet;
	private final int budget;
	private final LinkedHashMap<URI, Resource> resident = new LinkedHashMap<URI, Resource>(16, 0.75f, true);
	private long resolves;
	private long loads;
	private int maxResident;

	/**
	 * @param resourceSet the resource set partitions are loaded into, able to load the step's source version
	 * @param budget      how many partitions may be resident at once, at least 1
	 */
	public LruNeighbourReader(ResourceSet resourceSet, int budget) {
		if (budget < 1) {
			throw new IllegalArgumentException("budget must be at least 1: " + budget);
		}
		this.resourceSet = resourceSet;
		this.budget = budget;
	}

	@Override
	public EObject resolve(EObject proxy) {
		resolves++;
		URI uri = ((InternalEObject) proxy).eProxyURI();
		URI partition = uri.trimFragment();
		Resource resource = resident.get(partition);
		if (resource == null) {
			try {
				resource = resourceSet.getResource(partition, true);
			} catch (RuntimeException e) {
				throw new IllegalStateException("Could not read the partition " + partition.lastSegment() + ": "
						+ e.getMessage(), e);
			}
			loads++;
			resident.put(partition, resource);
			for (Iterator<Map.Entry<URI, Resource>> it = resident.entrySet().iterator(); resident.size() > budget;) {
				Resource eldest = it.next().getValue();
				it.remove();
				eldest.unload();
				resourceSet.getResources().remove(eldest);
			}
		}
		maxResident = Math.max(maxResident, resident.size());
		EObject object = resource.getEObject(uri.fragment());
		if (object == null) {
			throw new IllegalStateException("Could not read " + uri);
		}
		return object;
	}

	@Override
	public long getResolves() {
		return resolves;
	}

	@Override
	public long getLoads() {
		return loads;
	}

	@Override
	public int getMaxResident() {
		return maxResident;
	}
}
