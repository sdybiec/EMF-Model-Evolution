package com.humanfactor.emf.emodel.outofcore;

import org.eclipse.emf.ecore.EObject;

/**
 * Read access, for an L1 step, to objects in partitions other than the one being migrated. The objects it returns
 * are at the step's <em>source</em> version and are read-only: the step may read their values but must not keep
 * them or change them, because the reader may unload them at any time.
 */
public interface NeighbourReader {

	/** Loads, if it is not resident, the partition {@code proxy} points into, and returns the object it names. */
	EObject resolve(EObject proxy);

	/** How many objects were read. */
	long getResolves();

	/** How many partition loads the reads needed. */
	long getLoads();

	/** The most partitions resident at once. */
	int getMaxResident();
}
