/**
 * The <b>per-step migration transform</b>: how one version's instance becomes the next version's.
 * <p>
 * A step is an {@link com.humanfactor.emf.emodel.registry.IMigrator}. The base
 * {@link com.humanfactor.emf.emodel.upgrade.copier.AbstractMigrator} fixes a four-phase template
 * (prepare → upgrade → finalize → cleanup); {@link com.humanfactor.emf.emodel.upgrade.copier.CopierMigrator}
 * implements it in terms of a {@link com.humanfactor.emf.emodel.upgrade.copier.VersionCopier} — an
 * {@code EcoreUtil.Copier} that copies a source instance into the <em>target version's</em> EPackages,
 * resolving each source type/feature to its counterpart in the new schema.
 * {@link com.humanfactor.emf.emodel.upgrade.copier.NameMatchingVersionCopier} is the common concrete
 * copier (match by name, with declared rename/move overrides); a subclass's {@code finalize} handles
 * fix-ups a structural copy can't express.
 * <p>
 * Steps are discovered from a migrator package by {@code ClasspathMigratorScanner} and scaffolded by
 * the {@code new-migrator} tooling — a migrator joins the lineage simply by existing there.
 * <p>
 * For a partitioned model migrated one partition at a time (the {@code emodel-partitioning} module), a step
 * declares how far it reaches with {@link com.humanfactor.emf.emodel.upgrade.copier.MigrationLocality}; the
 * copier's partition-scoped mode and the {@link com.humanfactor.emf.emodel.upgrade.copier.NeighbourReader} it
 * reads other partitions through are here, so the core has no dependency on the partitioning framework.
 */
package com.humanfactor.emf.emodel.upgrade.copier;
