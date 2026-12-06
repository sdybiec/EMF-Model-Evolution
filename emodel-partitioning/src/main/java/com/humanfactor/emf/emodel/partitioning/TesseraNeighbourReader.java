package com.humanfactor.emf.emodel.partitioning;

import java.nio.file.Path;
import java.util.Collection;

import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EPackage;
import org.eclipse.emf.ecore.InternalEObject;
import org.eclipse.emf.ecore.resource.Resource;

import com.humanfactor.emf.emodel.upgrade.copier.NeighbourReader;
import com.humanfactor.emf.partitioning.core.DefaultPartitionManager;
import com.humanfactor.emf.partitioning.eviction.DefaultEvictionManager;
import com.humanfactor.emf.partitioning.eviction.DirtyPolicy;

/**
 * Reads neighbouring partitions through a Tessera {@link DefaultPartitionManager} opened on the step's input,
 * with an LRU eviction manager holding at most {@code budget} partitions resident. Reads only: the eviction
 * manager refuses to evict a dirty partition rather than save it. The driver's default reader.
 * <p>
 * Its memory is bounded over a whole pass since Tessera 1.1.1; before that, an evicted partition stayed reachable
 * through the manager's registry. With an older Tessera, use {@link LruNeighbourReader}.
 *
 * @since 1.1.0
 */
public final class TesseraNeighbourReader implements NeighbourReader {

	private final DefaultPartitionManager manager;
	private long resolves;
	private int maxResident;

	/**
	 * @param base     the model's base directory, holding {@code partitions/}, at the step's source version
	 * @param packages the packages of the step's source version
	 * @param budget   how many partitions may be resident at once, at least 1
	 */
	public TesseraNeighbourReader(Path base, Collection<EPackage> packages, int budget) {
		if (budget < 1) {
			throw new IllegalArgumentException("budget must be at least 1: " + budget);
		}
		manager = new DefaultPartitionManager(URI.createFileURI(base.toAbsolutePath().toString()));
		for (EPackage ePackage : packages) {
			manager.resourceSet().getPackageRegistry().put(ePackage.getNsURI(), ePackage);
		}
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
		URI uri = ((InternalEObject) proxy).eProxyURI();
		EObject object;
		try {
			object = manager.resolve(uri);
		} catch (RuntimeException e) {
			throw new IllegalStateException("Could not read the partition " + uri.trimFragment().lastSegment() + ": "
					+ e.getMessage(), e);
		}
		maxResident = Math.max(maxResident, residentPartitions());
		if (object == null || object.eIsProxy()) {
			throw new IllegalStateException("Could not read " + uri);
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
