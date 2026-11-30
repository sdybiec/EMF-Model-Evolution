package com.humanfactor.emf.emodel.outofcore;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;

/**
 * Reads neighbouring partitions through a plain {@link ResourceSet} holding at most {@code budget} of them, least
 * recently used first out. An evicted partition is unloaded <em>and removed</em> from the resource set, so nothing
 * of it stays reachable. The spike's workaround while Tessera's own manager kept evicted partitions reachable
 * (Tessera 1.1.0; see {@link TesseraNeighbourReader}); kept as a baseline that does not depend on Tessera's
 * eviction.
 */
public final class LruNeighbourReader implements NeighbourReader {

	private final ResourceSet resourceSet;
	private final int budget;
	private final LinkedHashMap<URI, Resource> resident = new LinkedHashMap<URI, Resource>(16, 0.75f, true);
	private long resolves;
	private long loads;
	private int maxResident;

	public LruNeighbourReader(ResourceSet resourceSet, int budget) {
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
