package com.humanfactor.emf.emodel.outofcore;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares how far a migration step reaches beyond the partition it is given (the design's locality classes,
 * docs/EModel-Out-of-Core-Migration-Design.md §4). The out-of-core driver reads it from the step's
 * {@code CopierMigrator} class. A step without it counts as {@link Locality#L3}, which the driver refuses, so an
 * undeclared step can never silently produce a wrong model.
 * <p>
 * Spike code: in a real implementation this is an API decision (an annotation like this one, or a method on
 * {@code IMigrator}).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface MigrationLocality {

	Locality value();

	enum Locality {
		/** Reads and writes only the partition it is given. */
		L0,
		/** Writes only its own partition, but reads objects in others. */
		L1,
		/** Changes which partition an object belongs to. Not implemented by the spike. */
		L2,
		/** Global: creates, merges or splits objects across partitions. Never out-of-core. */
		L3
	}
}
