/**
 * The end-to-end tests of out-of-core migration: the {@code emodel-partitioning} module, and the design in
 * docs/EModel-Out-of-Core-Migration-Design.md, whose §10 reports what they measured.
 * <p>
 * An ExtLibrary model (Tessera's workload metamodel, with Cambium-style nsURIs, versions 1.0.0, 1.1.0, 2.0.0 and
 * 2.1.0 under {@code outofcore/model/}) is generated and partitioned by Tessera, one partition per branch library,
 * then migrated 1.0.0 → 1.1.0 → 2.0.0 (→ 2.1.0, a second pass) one partition at a time by the module's
 * {@code PartitionedMigrationDriver}. The steps ({@code migrator}) are ordinary {@code CopierMigrator}s declaring
 * their {@code @MigrationLocality}, found by the usual classpath scan; their copiers extend
 * {@link com.humanfactor.emf.emodel.outofcore.ExtLibraryVersionCopier}, a {@code NameMatchingVersionCopier} with a
 * per-object hook.
 * <p>
 * {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreMigrationTest} checks the result against the stock full-DOM
 * engine on the same files; {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreHeapTest} checks memory in forked
 * JVMs; {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreDriverTest} checks what the driver refuses and its
 * options; the shape, metamorphic, verifier and failure tests, and
 * {@link com.humanfactor.emf.emodel.outofcore.OutOfCoreHeapSweep}, the scheduled heap search, are the design's
 * §10.2.
 */
package com.humanfactor.emf.emodel.outofcore;
