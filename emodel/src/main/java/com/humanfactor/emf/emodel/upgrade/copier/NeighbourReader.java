package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.ecore.EObject;

/**
 * Read access, for an {@link MigrationLocality.Locality#L1 L1} step migrating one partition, to objects in other
 * partitions. A {@link VersionCopier} in {@linkplain VersionCopier#enterPartitionScope partition scope} reaches it
 * through {@link VersionCopier#neighbour(EObject)}.
 * <p>
 * The objects it returns are at the step's <em>source</em> version and are read-only: the step may read their
 * values but must not keep or change them, because the reader may unload them at any time. Implementations, which
 * hold a bounded number of partitions, are in the {@code emodel-partitioning} module.
 *
 * @since 1.1.0
 */
public interface NeighbourReader {

	/**
	 * Loads, if it is not resident, the partition {@code proxy} points into, and returns the object it names.
	 *
	 * @throws IllegalStateException if the object cannot be read
	 */
	EObject resolve(EObject proxy);

	/** How many objects were read. */
	long getResolves();

	/** How many partition loads the reads needed. */
	long getLoads();

	/** The most partitions resident at once. */
	int getMaxResident();
}
