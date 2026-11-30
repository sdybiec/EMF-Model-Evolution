package com.humanfactor.emf.emodel.outofcore;

import java.nio.file.Path;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.resource.Resource;

import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.eviction.DefaultEvictionManager;
import com.humanfactor.emf.partitioning.eviction.DirtyPolicy;

/**
 * Reads neighbouring partitions through a Tessera {@link DefaultPartitionManager} opened on the step's input,
 * with an LRU eviction manager holding at most {@code budget} partitions resident: the design's §5.4 as written.
 * Reads only: the eviction manager refuses to evict a dirty partition rather than save it.
 * <p>
 * <b>Its memory is not bounded over a whole pass</b> (Tessera 1.1.0). Eviction unloads a partition, which turns its
 * objects into proxies but leaves their containment lists in place, and the manager's registry keeps a record of
 * every partition it has loaded, holding that partition's root. So every partition the reader has ever loaded stays
 * reachable as a tree of proxies, and a pass that reads into every partition ends up holding about the whole model.
 * {@link LruNeighbourReader} drops evicted partitions entirely, and is the driver's default.
 */
public final class TesseraNeighbourReader implements NeighbourReader {

	private final DefaultPartitionManager manager;
	private long resolves;
	private int maxResident;

	/**
	 * @param base     the model's base directory, holding {@code partitions/}, at the step's source version
	 * @param ePackage the step's source package
	 * @param budget   how many partitions may be resident at once
	 */
	public TesseraNeighbourReader(Path base, EPackage ePackage, int budget) {
		manager = new DefaultPartitionManager(URI.createFileURI(base.toAbsolutePath().toString()));
		manager.resourceSet().getPackageRegistry().put(ePackage.getNsURI(), ePackage);
		DefaultEvictionManager eviction = new DefaultEvictionManager();
		eviction.setResidentBudget(budget);
		eviction.setDirtyPolicy(DirtyPolicy.REFUSE_DIRTY);
		// A reader has no navigation hub to keep warm: the budget is the whole budget.
		eviction.setProtectRoots(false);
		manager.installEviction(eviction);
	}

	@Override
	public EObject resolve(EObject proxy) {
		resolves++;
		EObject object = manager.resolve(((InternalEObject) proxy).eProxyURI());
		maxResident = Math.max(maxResident, residentPartitions());
		if (object == null || object.eIsProxy()) {
			throw new IllegalStateException("Could not read " + ((InternalEObject) proxy).eProxyURI());
		}
		return object;
	}

	/** The partitions loaded now. */
	public int residentPartitions() {
		int loaded = 0;
		for (Resource resource : manager.resourceSet().getResources()) {
			if (resource.isLoaded()) {
				loaded++;
			}
		}
		return loaded;
	}

	@Override
	public long getResolves() {
		return resolves;
	}

	/** The most partitions resident at once, measured after each read. */
	@Override
	public int getMaxResident() {
		return maxResident;
	}

	/** Partition loads, from Tessera's own statistics. */
	@Override
	public long getLoads() {
		return manager.statistics().resolveMisses();
	}
}
