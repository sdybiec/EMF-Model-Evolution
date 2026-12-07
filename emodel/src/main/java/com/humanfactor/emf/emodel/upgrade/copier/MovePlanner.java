package com.humanfactor.emf.emodel.upgrade.copier;

import org.eclipse.emf.ecore.EObject;

import com.humanfactor.emf.upgrade.ModelEvolutionException;

/**
 * A step that moves objects to new parents: an L2 step ({@link MigrationLocality.Locality#L2}) says, before
 * anything is copied, which objects move where, and the engine moves them after the step's copier has copied
 * them in place.
 * <ul>
 * <li>Migrating a whole model, the engine applies the moves to the copy in memory.</li>
 * <li>Migrating a partitioned model, the {@code PartitionedMigrationDriver} plans the moves one partition at a
 * time, copies each partition, then moves each object into its new partition through Tessera, which rewrites the
 * partitions that refer to it.</li>
 * </ul>
 * Both give the same model. The step's copier copies every object where it is, so the containment it is in must
 * still exist in the step's target version.
 *
 * @since 1.3.0
 */
public interface MovePlanner {

	/**
	 * Records in {@code plan} which objects under {@code root} move where. Called at the step's source version: once
	 * with the whole model's root, or once per partition with the partition's root. In a partition, objects in
	 * other partitions are proxies: read references with {@code eGet(feature, false)} and do not resolve them, as a
	 * partition is planned without loading any other. Name a parent you can only reach through such a proxy with
	 * {@link MovePlan#moveToContainerOf}.
	 *
	 * @param root the model's root, or a partition's
	 * @param plan where to record the moves
	 */
	void planMoves(EObject root, MovePlan plan) throws ModelEvolutionException;
}
