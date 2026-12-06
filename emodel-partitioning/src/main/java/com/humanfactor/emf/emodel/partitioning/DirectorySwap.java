package com.humanfactor.emf.emodel.partitioning;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Publishes a migrated model in Tessera's directory layout by swapping the staged {@code partitions/} directory in
 * for the live one: the live directory is renamed aside to {@code partitions.previous}, the staged one renamed into
 * its place, and the old partitions deleted. Readers see the old model or the new one, except in the moment
 * between the two renames, when {@code partitions/} is absent.
 * <p>
 * A process that dies part way leaves a state {@link #recover} recognises and repairs: between the renames it puts
 * the old model back, after them it finishes deleting the old partitions. {@link PartitionedMigrationDriver#migrate}
 * recovers before it does anything else.
 * <p>
 * Subclasses may override {@link #betweenRenames()} and {@link #afterSwap()}, which do nothing here, for example to
 * log, or to test a crash at either point.
 *
 * @since 1.1.0
 */
public class DirectorySwap implements PartitionedMigrationDriver.Publisher {

	/** Where the live partitions are moved while the staged ones replace them. */
	public static final String PREVIOUS = "partitions.previous";

	private final Path base;

	/** @param base the model's base directory, which holds {@code partitions/} */
	public DirectorySwap(Path base) {
		this.base = base;
	}

	@Override
	public void publish(Path stagedPartitions) throws IOException {
		Path live = base.resolve(PartitionedMigrationDriver.PARTITIONS);
		Path previous = base.resolve(PREVIOUS);
		PartitionedMigrationDriver.deleteRecursively(previous);
		Files.move(live, previous, StandardCopyOption.ATOMIC_MOVE);
		betweenRenames();
		Files.move(stagedPartitions, live, StandardCopyOption.ATOMIC_MOVE);
		afterSwap();
		PartitionedMigrationDriver.deleteRecursively(previous);
	}

	/** Runs after the live partitions are moved aside and before the staged ones take their place. */
	protected void betweenRenames() {
	}

	/** Runs after the staged partitions take the live ones' place and before the old ones are deleted. */
	protected void afterSwap() {
	}

	/**
	 * Finishes or undoes a swap that a dead process interrupted, so the model under {@code base} is whole: at its old
	 * version if the swap died between its renames (the staged work is kept, so a run with
	 * {@link PartitionedMigrationDriver.Options#resume} publishes it again), at its new one if it died after them.
	 * Safe to call at any time.
	 *
	 * @return what it found and did
	 */
	public static Recovery recover(Path base) throws IOException {
		Path live = base.resolve(PartitionedMigrationDriver.PARTITIONS);
		Path previous = base.resolve(PREVIOUS);
		if (!Files.exists(previous)) {
			return Recovery.NONE;
		}
		if (!Files.exists(live)) {
			// Died between the renames: the live directory was moved aside and nothing replaced it.
			Files.move(previous, live, StandardCopyOption.ATOMIC_MOVE);
			return Recovery.ROLLED_BACK;
		}
		// Died after the second rename, perhaps while deleting the old partitions: finish deleting them.
		PartitionedMigrationDriver.deleteRecursively(previous);
		return Recovery.COMPLETED;
	}

	/** What {@link #recover} found and did. */
	public enum Recovery {
		/** No swap was interrupted. */
		NONE,
		/** A swap died between its two renames; the original partitions were put back. */
		ROLLED_BACK,
		/** A swap died after its second rename; the leftover original partitions were deleted. */
		COMPLETED
	}
}
