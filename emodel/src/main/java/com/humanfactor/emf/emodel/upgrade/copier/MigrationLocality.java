package com.humanfactor.emf.emodel.upgrade.copier;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares how far a migration step reaches beyond the part of a model it is given, so that a partitioned model
 * can be migrated one partition at a time (the out-of-core path, in the {@code emodel-partitioning} module). Put
 * it on the step's migrator class, normally a {@link CopierMigrator} subclass:
 *
 * <pre>
 * &#64;MigrationLocality(Locality.L0)
 * public class LibraryMigratorV1_0_0 extends CopierMigrator { … }
 * </pre>
 *
 * A step without the annotation counts as {@link Locality#L3}, which the out-of-core path refuses, so an undeclared
 * step can never silently produce a wrong model there. The full-DOM path ignores the annotation.
 * <p>
 * Declare the <em>least</em> demanding class that is true of everything the step does, its copier's overrides and
 * its {@code finalize} hook included. A step whose copier only matches names and declared renames is
 * {@link Locality#L0}.
 *
 * @since 1.1.0
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface MigrationLocality {

	/** The step's locality class. */
	Locality value();

	/** How far a step reaches. A chain of steps is as demanding as its most demanding step. */
	enum Locality {
		/**
		 * Reads and writes only the partition it is given: a renamed class or feature, a changed attribute type, an
		 * added or removed feature, an enum mapping, a default value. Runs one partition at a time.
		 */
		L0,
		/**
		 * Writes only its own partition, but reads objects in others, through
		 * {@link VersionCopier#neighbour(org.eclipse.emf.ecore.EObject)}: a new attribute computed from a referenced
		 * object's values. Runs one partition at a time, reading other partitions through a bounded reader, and
		 * starts a new pass over the model.
		 */
		L1,
		/**
		 * Changes which partition an object belongs to: a fragmenting reference added or removed, an object moved
		 * under another parent. Not run out-of-core yet.
		 */
		L2,
		/**
		 * Global: creates, merges or splits objects across partitions, or derives values from the whole model. Runs
		 * only full-DOM.
		 */
		L3;

		/** The locality {@code migrator} declares, or {@link #L3} if its class declares none. */
		public static Locality of(Object migrator) {
			MigrationLocality declared = migrator.getClass().getAnnotation(MigrationLocality.class);
			return declared == null ? L3 : declared.value();
		}

		/** Whether {@code migrator}'s class carries a {@link MigrationLocality} annotation. */
		public static boolean isDeclared(Object migrator) {
			return migrator.getClass().isAnnotationPresent(MigrationLocality.class);
		}
	}
}
